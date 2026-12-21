package com.claudetto.body;

import com.claudetto.sense.Look;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * One thing done to one block, like a player with the mouse: break it, place a block there, right-click it (with
 * something in the hand or not), or open a container and look, take or put. He walks within reach first; what is
 * between him and the block is his problem (the answer says what is in the way, so the brain can deal with it).
 * These small actions are the brain's own tools: with them it works out by itself how to do things nobody wrote
 * a task for.
 */
public final class BlockTask implements Task {
    public enum Mode { BREAK, PLACE, USE, CONTAINER }

    public enum Box { LOOK, TAKE, PUT }

    private static final double REACH = 4.3;
    private static final int TIME_LIMIT = 20 * 90;

    private final Mode mode;
    private final BlockPos pos;
    private final @Nullable Predicate<ItemStack> item;
    private final String itemName;
    private final @Nullable Direction face;
    private final @Nullable Direction facing;
    private final Box box;
    private final int count;
    private final boolean asFuel;
    private final boolean collect;
    private boolean sneak;
    /** The mods were asked (Fabric's AttackBlockCallback, as when a player starts to dig) before the first crack. */
    private boolean askedToDig;

    private int ticks, onBlock, walkFails, placeTries, after, sightTries;
    private @Nullable BlockPos sightSpot;
    private float progress;
    private boolean acted, opened, collecting, cracking;
    private final Drops drops = new Drops();
    private @Nullable BlockState before;
    private @Nullable String outcome;

    private BlockTask(Mode mode, BlockPos pos, @Nullable Predicate<ItemStack> item, String itemName, @Nullable Direction face,
                      @Nullable Direction facing, Box box, int count, boolean asFuel, boolean collect) {
        this.mode = mode;
        this.pos = pos.immutable();
        this.item = item;
        this.itemName = itemName;
        this.face = face;
        this.facing = facing;
        this.box = box;
        this.count = count;
        this.asFuel = asFuel;
        this.collect = collect;
    }

    public static BlockTask breakBlock(BlockPos pos, boolean collect) {
        return new BlockTask(Mode.BREAK, pos, null, "", null, null, Box.LOOK, 0, false, collect);
    }

    public static BlockTask place(BlockPos pos, Predicate<ItemStack> item, String itemName, @Nullable Direction against, @Nullable Direction facing) {
        return new BlockTask(Mode.PLACE, pos, item, itemName, against, facing, Box.LOOK, 1, false, false);
    }

    public static BlockTask use(BlockPos pos, @Nullable Predicate<ItemStack> item, String itemName, @Nullable Direction face, boolean sneak) {
        BlockTask t = new BlockTask(Mode.USE, pos, item, itemName, face, null, Box.LOOK, 1, false, false);
        t.sneak = sneak;
        return t;
    }

    public static BlockTask container(BlockPos pos, Box box, @Nullable Predicate<ItemStack> item, String itemName, int count, boolean asFuel) {
        return new BlockTask(Mode.CONTAINER, pos, item, itemName, null, null, box, Math.max(1, count), asFuel, false);
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (++ticks > TIME_LIMIT) return fail(level, p, "Ci sto mettendo troppo: mi fermo.");
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return fail(level, p, "Quel punto è troppo lontano (non è caricato).");
        if (collecting) {
            if (drops.tick(b, p) && ticks < TIME_LIMIT - 20) return Status.RUNNING;
            return Status.DONE;
        }
        if (after > 0) {
            // A moment after the action: the lid closes, the block settles, then the answer
            if (--after > 0) return Status.RUNNING;
            return finish(level, p);
        }
        BlockState state = level.getBlockState(pos);
        String problem = check(level, p, state);
        if (problem != null) return problem.isEmpty() ? Status.DONE : fail(level, p, problem);
        // Within reach
        Vec3 aim = aim(level, p, state);
        if (aim == null) return fail(level, p, "Non c'è niente a cui appoggiarlo a " + at() + ": prima metti un blocco sotto o accanto.");
        if (mode == Mode.PLACE && p.getBoundingBox().intersects(new AABB(pos)) && solid(p, level)) {
            // He stands where the block goes: one step aside
            BlockPos out = pos.relative(p.getDirection().getOpposite(), 2);
            b.walker.walk(b, p, out, 0);
            return Status.RUNNING;
        }
        if (p.getEyePosition().distanceTo(aim) > REACH) {
            Status s = b.walker.walk(b, p, pos, 2);
            if (s == Status.FAILED) {
                b.walker.clear();
                if (++walkFails > 3) return fail(level, p, "Non riesco ad arrivare vicino a " + at() + ".");
            }
            return Status.RUNNING;
        }
        if (mode != Mode.PLACE && !sees(level, p, aim)) {
            // Something in the way: first a step around, to a spot next to the block from where it is seen (like a player)
            if (sightSpot == null && sightTries < 3) sightSpot = sightSpot(level, p);
            if (sightSpot != null && !p.blockPosition().equals(sightSpot) && sightTries < 3) {
                Status s = b.walker.walk(b, p, sightSpot, 0);
                if (s == Status.FAILED) {
                    b.walker.clear();
                    sightTries++;
                    sightSpot = null;
                }
                return Status.RUNNING;
            }
            b.walker.clear();
            BlockPos in = between(level, p, aim);
            BlockState s = in == null ? null : level.getBlockState(in);
            return fail(level, p, "Tra te e " + at() + " c'è " + (s == null ? "qualcosa" : s.getBlock().getName().getString() + " a "
                    + in.getX() + " " + in.getY() + " " + in.getZ()) + ": prima toglilo o mettiti da un'altra parte.");
        }
        return switch (mode) {
            case BREAK -> mine(b, p, level, state, aim);
            case PLACE -> place(b, p, level, aim);
            case USE -> use(b, p, level, state, aim);
            case CONTAINER -> container(b, p, level, state, aim);
        };
    }

    /** Why it cannot be done (or "" when there is nothing to do); null when it can. */
    private @Nullable String check(ServerLevel level, ServerPlayer p, BlockState state) {
        switch (mode) {
            case BREAK -> {
                if (state.isAir()) {
                    outcome = "A " + at() + " non c'è niente da rompere (è aria).";
                    return acted ? null : "";
                }
                if (state.getBlock() instanceof LiquidBlock) return "A " + at() + " c'è " + state.getBlock().getName().getString() + ": non si rompe (si prende con un secchio).";
                if (state.getDestroySpeed(level, pos) < 0) return state.getBlock().getName().getString() + " non si può rompere.";
            }
            case PLACE -> {
                if (!acted && !state.canBeReplaced()) return "A " + at() + " c'è già " + state.getBlock().getName().getString() + ": prima va tolto.";
                if (!acted && item != null && Body.count(p, item) == 0) return "Non ho " + itemName + ".";
            }
            case USE -> {
                if (!acted && item != null && Body.count(p, item) == 0) return "Non ho " + itemName + ".";
            }
            case CONTAINER -> {
                if (Look.container(level, pos, state) == null) return "A " + at() + " non c'è un contenitore (c'è " + state.getBlock().getName().getString() + ").";
            }
        }
        return null;
    }

    // ---- break

    private Status mine(Body b, ServerPlayer p, ServerLevel level, BlockState state, Vec3 aim) {
        if (state.isAir()) {
            outcome = "Ho rotto il blocco a " + at() + ".";
            return afterBreak(p);
        }
        Body.holdBest(p, st -> st.isEmpty() ? 0 : (st.isCorrectToolForDrops(state) ? 100 : 0) + st.getDestroySpeed(state) - 1);
        b.look(p, aim, 30f);
        if (Body.angleTo(p, aim) > 30) return Status.RUNNING;
        if (!askedToDig) {
            // Like a player's first click on the block: a mod may say no (a protected area, tied hands...)
            askedToDig = true;
            Direction side = Direction.getApproximateNearest(p.getEyePosition().subtract(Vec3.atCenterOf(pos)));
            InteractionResult r = net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.invoker().interact(p, level, InteractionHand.MAIN_HAND, pos, side);
            if (r != InteractionResult.PASS) {
                return fail(level, p, "Non posso rompere " + state.getBlock().getName().getString() + " a " + at() + ": qui non si può (me lo impedisce il gioco).");
            }
        }
        float speed = state.getDestroyProgress(p, level, pos);
        if (speed <= 0) return fail(level, p, "Non riesco a rompere " + state.getBlock().getName().getString() + ".");
        progress += speed;
        cracking = true;
        if (++onBlock % 4 == 0) Body.swing(p);
        if (onBlock > 20 * 45) return fail(level, p, "Ci metto troppo a rompere " + state.getBlock().getName().getString() + " (mi serve un attrezzo migliore).");
        level.destroyBlockProgress(p.getId(), pos, Math.min(9, (int) (progress * 10f)));
        if (progress >= 1f) {
            level.destroyBlockProgress(p.getId(), pos, -1);
            cracking = false;
            String name = state.getBlock().getName().getString();
            boolean drops = !state.requiresCorrectToolForDrops() || p.getMainHandItem().isCorrectToolForDrops(state);
            if (!p.gameMode.destroyBlock(pos)) return fail(level, p, "Non sono riuscito a rompere " + name + " (forse è protetto).");
            acted = true;
            outcome = "Ho rotto " + name + " a " + at() + (drops ? "." : ", ma senza l'attrezzo giusto non ha lasciato niente.");
            return afterBreak(p);
        }
        return Status.RUNNING;
    }

    private Status afterBreak(ServerPlayer p) {
        if (!collect) return Status.DONE;
        drops.mark(Vec3.atCenterOf(pos));
        collecting = true;
        return Status.RUNNING;
    }

    // ---- place

    private Status place(Body b, ServerPlayer p, ServerLevel level, Vec3 aim) {
        BlockHitResult hit = support(level, pos, face);
        if (hit == null) return fail(level, p, "Non c'è niente a cui appoggiarlo a " + at() + ".");
        if (!Body.hold(p, s -> item == null || item.test(s))) return fail(level, p, "Non ho " + itemName + ".");
        b.look(p, hit.getLocation(), 40f);
        if (Body.angleTo(p, hit.getLocation()) > 35) return Status.RUNNING;
        if (facing != null) {
            // Stairs, doors, beds, chests... face the way he looks: he turns that way to put it down
            p.setYRot(facing.toYRot());
            p.setYHeadRot(facing.toYRot());
        }
        before = level.getBlockState(pos);
        // Like a player, crouched: against a chest, a door or a crafting table the block is placed, they do not open
        p.setShiftKeyDown(true);
        InteractionResult r = p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        p.setShiftKeyDown(false);
        if (r.consumesAction()) Body.swing(p);
        if (!level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos).equals(before)) {
            acted = true;
            after = 3;
            return Status.RUNNING;
        }
        if (++placeTries > 6) {
            boolean someone = !level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(pos), e -> e.isAlive() && e.blocksBuilding).isEmpty();
            return fail(level, p, someone ? "C'è qualcuno in mezzo a " + at() + ": non riesco a metterlo." : "Non riesco a mettere " + itemName + " a " + at() + " (forse lì non ci sta).");
        }
        return Status.RUNNING;
    }

    // ---- use

    private Status use(Body b, ServerPlayer p, ServerLevel level, BlockState state, Vec3 aim) {
        if (item != null) {
            if (!Body.hold(p, item)) return fail(level, p, "Non ho " + itemName + ".");
        } else if (p.getMainHandItem().getItem() instanceof BlockItem && !Body.hold(p, ItemStack::isEmpty)) {
            // Right-click with a block in the hand would place it: hold something else if possible
            Body.hold(p, s -> !(s.getItem() instanceof BlockItem));
        }
        if (sneak) b.sneak = true;
        b.look(p, aim, 40f);
        if (Body.angleTo(p, aim) > 25) return Status.RUNNING;
        Direction side = face != null ? face : Direction.getApproximateNearest(p.getEyePosition().subtract(Vec3.atCenterOf(pos)));
        BlockHitResult hit = new BlockHitResult(aim, side, pos, false);
        before = state;
        ItemStack hand = p.getMainHandItem();
        if (sneak) p.setShiftKeyDown(true);
        InteractionResult r = p.gameMode.useItemOn(p, level, hand, InteractionHand.MAIN_HAND, hit);
        if (!r.consumesAction() && !hand.isEmpty()) r = p.gameMode.useItem(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND);
        Body.swing(p);
        acted = true;
        outcome = r.consumesAction() ? null : "Ho usato " + at() + (item != null ? " con " + itemName : "") + ", ma non è successo niente.";
        after = 4;
        return Status.RUNNING;
    }

    // ---- containers

    private Status container(Body b, ServerPlayer p, ServerLevel level, BlockState state, Vec3 aim) {
        b.look(p, aim, 40f);
        if (Body.angleTo(p, aim) > 30) return Status.RUNNING;
        BlockEntity be = level.getBlockEntity(pos);
        if (!opened) {
            opened = true;
            if (be instanceof RandomizableContainer rc) rc.unpackLootTable(p);
            lid(level, true);
            Body.swing(p);
            onBlock = 0;
            return Status.RUNNING;
        }
        if (++onBlock < 8) return Status.RUNNING;
        Container c = Look.container(level, pos, level.getBlockState(pos));
        if (c == null) return fail(level, p, "Il contenitore non c'è più.");
        String what = switch (box) {
            case LOOK -> "Dentro " + name(level) + " a " + at() + ": " + Look.contents(c, level, pos, level.getBlockState(pos)) + ".";
            case TAKE -> take(p, c);
            case PUT -> put(p, level, c);
        };
        c.setChanged();
        acted = true;
        outcome = what;
        after = 10;
        return Status.RUNNING;
    }

    private String take(ServerPlayer p, Container c) {
        int moved = 0;
        int want = item == null ? Integer.MAX_VALUE : count;
        // A furnace gives what is ready first
        int[] order = order(c, true);
        java.util.Map<String, Integer> names = new java.util.LinkedHashMap<>();
        boolean full = false;
        for (int slot : order) {
            if (moved >= want) break;
            ItemStack st = c.getItem(slot);
            if (st.isEmpty() || item != null && !item.test(st)) continue;
            int n = Math.min(st.getCount(), want - moved);
            ItemStack part = st.split(n);
            String name = part.getHoverName().getString() + " [" + Things.id(part) + "]";
            p.getInventory().add(part);
            int got = n - part.getCount();
            if (!part.isEmpty()) st.grow(part.getCount());   // what did not fit goes back
            if (st.isEmpty()) c.setItem(slot, ItemStack.EMPTY);
            moved += got;
            if (got > 0) names.merge(name, got, Integer::sum);
            if (got < n) {
                full = true;
                break;
            }
        }
        if (moved == 0) {
            if (full) return "Non ho più posto nell'inventario.";
            return item == null ? "Non c'era niente da prendere." : "Lì dentro non c'è " + itemName + ".";
        }
        return "Ho preso " + list(names) + (full ? " (poi l'inventario era pieno)" : "") + ". Dentro restano: "
                + Look.contents(c, (ServerLevel) p.level(), pos, p.level().getBlockState(pos)) + ".";
    }

    private String put(ServerPlayer p, ServerLevel level, Container c) {
        int moved = 0;
        int want = item == null ? Integer.MAX_VALUE : count;
        var inv = p.getInventory();
        java.util.Map<String, Integer> names = new java.util.LinkedHashMap<>();
        for (int i = 0; i < 36 && moved < want; i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty()) continue;
            if (item != null ? !item.test(st) : keep(st)) continue;
            int n = Math.min(st.getCount(), want - moved);
            ItemStack part = st.copyWithCount(n);
            String name = part.getHoverName().getString() + " [" + Things.id(part) + "]";
            ItemStack rest = c instanceof AbstractFurnaceBlockEntity furnace ? intoFurnace(level, furnace, part) : HopperBlockEntity.addItem(null, c, part, null);
            int put = n - rest.getCount();
            if (put <= 0) continue;
            st.shrink(put);
            moved += put;
            names.merge(name, put, Integer::sum);
        }
        if (moved == 0) {
            if (item != null && Body.count(p, item) == 0) return "Non ho " + itemName + ".";
            return "Non ci sta (pieno, o lì non si può mettere).";
        }
        return "Ho messo " + list(names) + ". Dentro adesso: " + Look.contents(c, level, pos, level.getBlockState(pos)) + ".";
    }

    /** "3 Bread [bread], 2 Apple [apple]" */
    private static String list(java.util.Map<String, Integer> names) {
        StringBuilder sb = new StringBuilder();
        for (var e : names.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getValue()).append(' ').append(e.getKey());
        }
        return sb.toString();
    }

    /** What stays with him when he puts "everything" away: tools, weapons, armour and food. */
    private static boolean keep(ItemStack st) {
        if (st.has(DataComponents.TOOL) || st.has(DataComponents.EQUIPPABLE) || st.has(DataComponents.FOOD) || st.isDamageableItem()) return true;
        double[] dmg = {0};
        st.forEachModifier(EquipmentSlot.MAINHAND, (a, m) -> {
            if (a.is(Attributes.ATTACK_DAMAGE)) dmg[0] += m.amount();
        });
        return dmg[0] > 0;
    }

    /** Into a furnace: what can be cooked goes on top, fuel underneath (or as fuel if asked). */
    private ItemStack intoFurnace(ServerLevel level, AbstractFurnaceBlockEntity furnace, ItemStack part) {
        RecipeType<?> type = furnace instanceof BlastFurnaceBlockEntity ? RecipeType.BLASTING
                : furnace instanceof SmokerBlockEntity ? RecipeType.SMOKING : RecipeType.SMELTING;
        boolean cookable = cookable(level, type, part);
        boolean fuel = part.has(DataComponents.COOKING_FUEL);
        int slot = asFuel && fuel ? 1 : cookable ? 0 : fuel ? 1 : -1;
        if (slot < 0) return part;
        ItemStack there = furnace.getItem(slot);
        if (there.isEmpty()) {
            furnace.setItem(slot, part.copy());
            return ItemStack.EMPTY;
        }
        if (!ItemStack.isSameItemSameComponents(there, part)) return part;
        int room = Math.min(there.getMaxStackSize(), furnace.getMaxStackSize()) - there.getCount();
        int n = Math.min(room, part.getCount());
        there.grow(n);
        part.shrink(n);
        return part;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean cookable(ServerLevel level, RecipeType<?> type, ItemStack st) {
        return level.getServer().getRecipeManager().getRecipeFor((RecipeType) type, new SingleRecipeInput(st), level).isPresent();
    }

    private static int[] order(Container c, @SuppressWarnings("unused") boolean take) {
        int n = c.getContainerSize();
        int[] out = new int[n];
        if (c instanceof AbstractFurnaceBlockEntity && n == 3) return new int[]{2, 0, 1};
        for (int i = 0; i < n; i++) out[i] = i;
        return out;
    }

    // ---- the end

    private Status finish(ServerLevel level, ServerPlayer p) {
        if (mode == Mode.CONTAINER) {
            lid(level, false);
            return Status.DONE;
        }
        // A right-click on a crafting table, a chest or a furnace opens its screen for him: nobody sees it, close it
        if (p.containerMenu != p.inventoryMenu) p.closeContainer();
        BlockState now = level.getBlockState(pos);
        if (mode == Mode.PLACE) {
            outcome = now.canBeReplaced() ? "Non sono riuscito a mettere " + itemName + " a " + at() + "."
                    : "Ho messo " + now.getBlock().getName().getString() + " a " + at() + describeState(now) + ".";
            return now.canBeReplaced() ? Status.FAILED : Status.DONE;
        }
        if (mode == Mode.USE && outcome == null) {
            outcome = before != null && !before.equals(now)
                    ? "Fatto: a " + at() + " adesso c'è " + now.getBlock().getName().getString() + describeState(now) + "."
                    : "Fatto (" + at() + " è come prima: " + now.getBlock().getName().getString() + describeState(now) + ").";
        }
        return Status.DONE;
    }

    private static String describeState(BlockState s) {
        String props = s.getValues().map(Object::toString).reduce((a, b) -> a + ", " + b).orElse("");
        return props.isEmpty() ? "" : " (" + props + ")";
    }

    private Status fail(ServerLevel level, ServerPlayer p, String why) {
        if (cracking) level.destroyBlockProgress(p.getId(), pos, -1);
        if (opened) lid(level, false);
        if (p.containerMenu != p.inventoryMenu) p.closeContainer();
        outcome = why;
        return Status.FAILED;
    }

    /**
     * The lid of a chest goes up and down and the sound plays, so the others see him open it. Only the block event of
     * vanilla's own signal (lid open while the count is above 0), never the openers counter: a counter that goes below
     * zero (the recheck of vanilla resets it, he has no screen open) would break the chest for the real players.
     */
    private void lid(ServerLevel level, boolean open) {
        BlockState s = level.getBlockState(pos);
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ChestBlockEntity && s.getBlock() instanceof net.minecraft.world.level.block.ChestBlock chest) {
            if (ChestBlockEntity.getOpenCount(level, pos) > 0) return;
            level.blockEvent(pos, s.getBlock(), 1, open ? 1 : 0);
            level.playSound(null, pos, open ? chest.getOpenChestSound() : chest.getCloseChestSound(), net.minecraft.sounds.SoundSource.BLOCKS, 0.5f, 0.95f);
        } else if (be instanceof BarrelBlockEntity) {
            level.playSound(null, pos, open ? net.minecraft.sounds.SoundEvents.BARREL_OPEN : net.minecraft.sounds.SoundEvents.BARREL_CLOSE,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.5f, 0.95f);
        }
    }

    @Override
    public void stop(Body b) {
        // nothing left open: the cracks fade by themselves
    }

    // ---- geometry

    /** Where he looks to do it: the middle of the face towards him (for placing: the face of the block it leans on). */
    private @Nullable Vec3 aim(ServerLevel level, ServerPlayer p, BlockState state) {
        if (mode == Mode.PLACE) {
            BlockHitResult hit = support(level, pos, face);
            return hit == null ? null : hit.getLocation();
        }
        Vec3 c = Vec3.atCenterOf(pos);
        Direction side = face != null ? face : Direction.getApproximateNearest(p.getEyePosition().subtract(c));
        return c.add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(0.49));
    }

    private boolean sees(ServerLevel level, ServerPlayer p, Vec3 aim) {
        HitResult hit = level.clip(new ClipContext(p.getEyePosition(), aim, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS || hit instanceof BlockHitResult bh && bh.getBlockPos().equals(pos);
    }

    /**
     * Where to stand to see the block: a free cell next to it (feet and head free, something solid below), at its
     * level or one lower, from which a line to the middle of that face is clear; the nearest to him.
     */
    private @Nullable BlockPos sightSpot(ServerLevel level, ServerPlayer p) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int dy = 0; dy >= -1; dy--) {
                BlockPos feet = pos.relative(d).above(dy);
                if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) continue;
                if (!level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) continue;
                if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) continue;
                Vec3 eye = new Vec3(feet.getX() + 0.5, feet.getY() + p.getEyeHeight(), feet.getZ() + 0.5);
                Vec3 face = Vec3.atCenterOf(pos).add(d.getStepX() * 0.49, d.getStepY() * 0.49, d.getStepZ() * 0.49);
                HitResult hit = level.clip(new ClipContext(eye, face, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
                if (hit.getType() != HitResult.Type.MISS && !(hit instanceof BlockHitResult bh && bh.getBlockPos().equals(pos))) continue;
                double dist = feet.distSqr(p.blockPosition());
                if (dist < bestDist) {
                    bestDist = dist;
                    best = feet;
                }
            }
        }
        return best;
    }

    private @Nullable BlockPos between(ServerLevel level, ServerPlayer p, Vec3 aim) {
        HitResult hit = level.clip(new ClipContext(p.getEyePosition(), aim, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit instanceof BlockHitResult bh && hit.getType() != HitResult.Type.MISS ? bh.getBlockPos() : null;
    }

    /** A face of a neighbouring block to click, so that the new block appears at {@code at}; {@code against} picks the side. */
    static @Nullable BlockHitResult support(ServerLevel level, BlockPos at, @Nullable Direction against) {
        Direction[] order = against != null ? new Direction[]{against}
                : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP};
        for (Direction d : order) {
            BlockPos n = at.relative(d);
            BlockState s = level.getBlockState(n);
            if (s.isAir() || s.canBeReplaced() || s.getBlock() instanceof LiquidBlock) continue;
            Vec3 hit = Vec3.atCenterOf(n).add(Vec3.atLowerCornerOf(d.getOpposite().getUnitVec3i()).scale(0.5));
            return new BlockHitResult(hit, d.getOpposite(), n, false);
        }
        return null;
    }

    /** Whether the block he is going to place is one you cannot stand in (a torch or a flower you can). */
    private boolean solid(ServerPlayer p, ServerLevel level) {
        var inv = p.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && (item == null || item.test(st)) && st.getItem() instanceof BlockItem bi) {
                return !bi.getBlock().defaultBlockState().getCollisionShape(level, pos).isEmpty();
            }
        }
        return false;
    }

    private String at() {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private String name(ServerLevel level) {
        return level.getBlockState(pos).getBlock().getName().getString();
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return switch (mode) {
            case BREAK -> "sto rompendo il blocco a " + at();
            case PLACE -> "sto mettendo " + itemName + " a " + at();
            case USE -> "sto usando il blocco a " + at() + (item != null ? " con " + itemName : "");
            case CONTAINER -> switch (box) {
                case LOOK -> "guardo dentro il contenitore a " + at();
                case TAKE -> "prendo " + (item == null ? "tutto" : itemName) + " dal contenitore a " + at();
                case PUT -> "metto " + (item == null ? "le mie cose" : itemName) + " nel contenitore a " + at();
            };
        };
    }
}
