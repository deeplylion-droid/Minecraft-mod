package com.vincoli.rule;

import com.vincoli.ModSounds;
import com.vincoli.data.ModData;
import com.vincoli.game.MatchData;
import com.vincoli.game.Member;
import com.vincoli.net.Fx;
import com.vincoli.vincolo.Action;
import com.vincoli.vincolo.Vincolo;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.BlockTransformer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.Cushion;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import net.minecraft.world.item.ArmorStandItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.BottleItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.CushionItem;
import net.minecraft.world.item.EndCrystalItem;
import net.minecraft.world.item.EnderEyeItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.FoodOnAStickItem;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.LeadItem;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.NameTagItem;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.CartographyTableBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Everything one does with his hands goes through here, on both sides: what kind of {@link Action} it is, and whether he
 * may. The client stops its own player at once (nothing flickers) and lets the server know, which counts it.
 */
public final class Gates {
    private Gates() {
    }

    /** Added to a {@link Vincolo} to say "because of this one" where an {@link Action} is expected. */
    public static final int OTHER = 100;

    /** What the client does when its own player cannot (the box on the screen). */
    public static @Nullable IntConsumer onClient;

    private static final Map<UUID, Long> TOLD = new HashMap<>();
    /** One use = one piece of work, even if both hands are asked. */
    private static final Map<UUID, Long> WORKED = new HashMap<>();

    public static void init() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> gate(player, Action.ROMPERE));
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> gate(player, Action.ROMPERE) == InteractionResult.PASS);
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> work(player, Action.ROMPERE, 1));
        UseBlockCallback.EVENT.register(Gates::useBlock);
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.isEmpty()) {
                return InteractionResult.PASS;
            }
            if (Rules.has(player, Vincolo.MANI_LEGATE)) {
                return gate(player, Action.USARE);
            }
            Equippable worn = stack.get(DataComponents.EQUIPPABLE);
            if (worn != null && worn.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR && Rules.has(player, Vincolo.IN_MUTANDE)) {
                cannot(player, OTHER + Vincolo.IN_MUTANDE.ordinal());
                return InteractionResult.FAIL;
            }
            Action a = inTheAir(stack);
            InteractionResult r = gate(player, a);
            if (r == InteractionResult.PASS && a == Action.USARE) {
                once(player, a);
            }
            return r;
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (Feeding.fed(player, level, hand, entity)) {
                return InteractionResult.SUCCESS;
            }
            ItemStack stack = player.getItemInHand(hand);
            if (Rules.has(player, Vincolo.MANI_LEGATE)) {
                // he can sit in a boat, and that is all
                boolean sits = entity instanceof VehicleEntity && !player.isSecondaryUseActive() && hand == InteractionHand.MAIN_HAND;
                return sits || entity instanceof Player && stack.isEmpty() ? InteractionResult.PASS : gate(player, Action.USARE);
            }
            Action a = onEntity(player, entity, stack);
            InteractionResult r = gate(player, a);
            if (r == InteractionResult.PASS && (a == Action.USARE || a == Action.APRIRE)) {
                once(player, a);
            }
            return r;
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> gate(player, hitting(entity)));
        // whatever way a blow finds (a spear, a sweep, another mod): who may not fight does no harm
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(source.getEntity() instanceof ServerPlayer p) || source.getDirectEntity() != p
                || entity == p || source.is(DamageTypes.THORNS) || entity instanceof ArmorStand || gate(p, Action.COMBATTERE) == InteractionResult.PASS);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Mob && source.getEntity() instanceof ServerPlayer p) {
                work(p, Action.COMBATTERE, 1);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            TOLD.clear();
            WORKED.clear();
        });
    }

    /** PASS if he may do this (or if it is nothing special), FAIL and "you cannot" if he may not. */
    public static InteractionResult gate(Player p, @Nullable Action a) {
        if (a == null || Rules.can(p, a)) {
            return InteractionResult.PASS;
        }
        cannot(p, a.ordinal());
        return InteractionResult.FAIL;
    }

    // ------------------------------------------------------------------ what is what

    private static InteractionResult useBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (player.isSpectator()) {
            return InteractionResult.PASS;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        ItemStack stack = player.getItemInHand(hand);
        boolean asks = !player.isSecondaryUseActive() || player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();
        if (Rules.has(player, Vincolo.MANI_LEGATE)) {
            if (asks && hand == InteractionHand.MAIN_HAND && shoulder(state)) {
                return InteractionResult.PASS;
            }
            return stack.isEmpty() && onBlock(state, level, pos, stack) == null ? InteractionResult.PASS : gate(player, Action.USARE);
        }
        if (asks) {
            Action a = onBlock(state, level, pos, stack);
            if (a != null) {
                InteractionResult r = gate(player, a);
                if (r == InteractionResult.PASS && a != Action.FABBRICARE) {
                    once(player, a);
                }
                return r;
            }
        }
        Action a = withItem(stack, state, player, hand, hit);
        InteractionResult r = gate(player, a);
        if (r == InteractionResult.PASS && a == Action.USARE) {
            once(player, a);
        }
        return r;
    }

    /** What still works with the hands tied: the shoulder, the elbow, the bed. */
    public static boolean shoulder(BlockState state) {
        return state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.FENCE_GATES) || state.is(BlockTags.WOODEN_TRAPDOORS)
                || state.is(BlockTags.BUTTONS) || state.getBlock() instanceof AbstractBedBlock || state.is(Blocks.LEVER);
    }

    /** A right click on this block (before what is in the hand): crafting, opening, using, or nobody's business (null). */
    private static @Nullable Action onBlock(BlockState state, Level level, BlockPos pos, ItemStack held) {
        Block b = state.getBlock();
        if (b instanceof CraftingTableBlock || b instanceof AbstractFurnaceBlock || b instanceof CartographyTableBlock
                || b instanceof LoomBlock || b instanceof StonecutterBlock || b instanceof GrindstoneBlock || b instanceof AnvilBlock
                || b instanceof EnchantingTableBlock || b instanceof BrewingStandBlock || b instanceof CrafterBlock) {
            return Action.FABBRICARE;
        }
        if (b == Blocks.IRON_DOOR || b == Blocks.IRON_TRAPDOOR || b instanceof AbstractBedBlock || b instanceof BellBlock || b instanceof CakeBlock
                || b instanceof CandleCakeBlock) {
            return null;
        }
        if (b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock || b instanceof ButtonBlock || b instanceof LeverBlock
                || b instanceof AbstractChestBlock || b instanceof ShelfBlock || b instanceof ChiseledBookShelfBlock) {
            return Action.APRIRE;
        }
        if (b instanceof NoteBlock || b instanceof RepeaterBlock || b instanceof ComparatorBlock || b instanceof DaylightDetectorBlock || b instanceof JukeboxBlock
                || !held.isEmpty() && (b instanceof ComposterBlock || b instanceof RespawnAnchorBlock || b instanceof CampfireBlock && held.has(DataComponents.FOOD)
                || b instanceof BeehiveBlock && (held.getItem() instanceof ShearsItem || held.getItem() instanceof BottleItem) || state.is(BlockTags.CAULDRONS))) {
            return Action.USARE;
        }
        // barrels, shulkers, hoppers, dispensers, beacons, lecterns, and whatever other mods open with a click
        return state.getMenuProvider(level, pos) != null ? Action.APRIRE : null;
    }

    /** What is in the hand, on that block. */
    private static @Nullable Action withItem(ItemStack stack, BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        Item i = stack.getItem();
        if (stack.isEmpty() || i instanceof SpawnEggItem) {
            return null;
        }
        if (i instanceof BlockItem block) {
            if (stack.has(DataComponents.CONSUMABLE)) {
                // a carrot: planted it is a block, anywhere else it is lunch
                BlockPlaceContext at = new BlockPlaceContext(player, hand, stack, hit);
                BlockState planted = block.getBlock().getStateForPlacement(at);
                return planted != null && at.canPlace() && planted.canSurvive(player.level(), at.getClickedPos()) ? Action.PIAZZARE : null;
            }
            return Action.PIAZZARE;
        }
        if (i instanceof HangingEntityItem || i instanceof ArmorStandItem || i instanceof CushionItem) {
            return Action.PIAZZARE;
        }
        if (i instanceof MinecartItem) {
            return state.is(BlockTags.RAILS) ? Action.PIAZZARE : null;
        }
        if (i instanceof EndCrystalItem) {
            return state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK) ? Action.PIAZZARE : null;
        }
        if (i instanceof EnderEyeItem) {
            return state.is(Blocks.END_PORTAL_FRAME) && !state.getValue(EndPortalFrameBlock.HAS_EYE) ? Action.USARE : null;
        }
        if (i instanceof FlintAndSteelItem || i instanceof FireChargeItem || i instanceof BoneMealItem || i instanceof FireworkRocketItem || i instanceof BrushItem) {
            return Action.USARE;
        }
        if (i instanceof HoneycombItem) {
            return HoneycombItem.WAXABLES.get().containsKey(state.getBlock()) ? Action.USARE : null;
        }
        if (i instanceof LeadItem) {
            return state.is(BlockTags.FENCES) ? Action.USARE : null;
        }
        if (i instanceof PotionItem) {
            return null;
        }
        // hoes, axes and shovels, only where they would really do something
        Holder<BlockTransformer> tool = stack.get(DataComponents.BLOCK_TRANSFORMER);
        if (tool != null) {
            Direction face = hit.getDirection();
            for (BlockTransformer.BlockTransformData t : tool.value().transforms()) {
                if (!t.disallowedFaces().contains(face) && t.blockStateProvider().value().getOptionalState(player.level(), player.getRandom(), hit.getBlockPos()) != null) {
                    return Action.USARE;
                }
            }
        }
        return null;
    }

    /** What is in the hand, clicked in the air. */
    private static @Nullable Action inTheAir(ItemStack stack) {
        Item i = stack.getItem();
        if (i instanceof BowItem || i instanceof CrossbowItem || i instanceof TridentItem || stack.has(DataComponents.KINETIC_WEAPON)) {
            return Action.COMBATTERE;
        }
        if (i instanceof BoatItem || i instanceof PlaceOnWaterBlockItem) {
            return Action.PIAZZARE;
        }
        if (i instanceof BlockItem || i instanceof FireworkRocketItem) {
            return null;
        }
        return i instanceof BucketItem || i instanceof MobBucketItem || i instanceof BottleItem || i instanceof FishingRodItem || i instanceof FoodOnAStickItem
                || i instanceof ProjectileItem ? Action.USARE : null;
    }

    private static @Nullable Action onEntity(Player player, Entity e, ItemStack stack) {
        if (e instanceof AbstractVillager v) {
            return v.isBaby() ? null : Action.APRIRE;
        }
        if (e instanceof ItemFrame frame) {
            return frame.getItem().isEmpty() && stack.isEmpty() ? null : Action.PIAZZARE;
        }
        if (e instanceof ArmorStand) {
            return Action.PIAZZARE;
        }
        if (e instanceof ContainerEntity) {
            return !(e instanceof AbstractBoat) || player.isSecondaryUseActive() ? Action.APRIRE : null;
        }
        if (e instanceof MinecartFurnace) {
            return stack.isEmpty() ? null : Action.USARE;
        }
        if (!(e instanceof Mob mob)) {
            return null;
        }
        if (stack.isEmpty()) {
            return mob instanceof AbstractHorse && player.isSecondaryUseActive() ? Action.APRIRE : null;
        }
        Item i = stack.getItem();
        Equippable worn = stack.get(DataComponents.EQUIPPABLE);
        boolean dress = worn != null && worn.equipOnInteract() && worn.slot().getType() != EquipmentSlot.Type.HUMANOID_ARMOR;
        return i instanceof BucketItem || i instanceof ShearsItem || i instanceof NameTagItem || i instanceof LeadItem || i instanceof BrushItem
                || stack.has(DataComponents.DYE) || dress || mob instanceof Animal animal && animal.isFood(stack) ? Action.USARE : null;
    }

    /** A blow on this: a fight, or something to break. */
    private static @Nullable Action hitting(Entity e) {
        if (e instanceof ArmorStand || e instanceof VehicleEntity || e instanceof BlockAttachedEntity || e instanceof Cushion) {
            return Action.ROMPERE;
        }
        return e instanceof LivingEntity || e instanceof EndCrystal || e instanceof EnderDragonPart || e instanceof Projectile ? Action.COMBATTERE : null;
    }

    // ------------------------------------------------------------------ you cannot

    /** He tried what is not his (an {@link Action}, or {@link #OTHER} + a {@link Vincolo}). */
    public static void cannot(Player player, int what) {
        if (player.level().isClientSide()) {
            if (onClient != null) {
                onClient.accept(what);
            }
        } else if (player instanceof ServerPlayer p) {
            tried(p, what, true);
        }
    }

    /** On the server: counted, seen over his head and heard by who is near, at most once a second. */
    public static void tried(ServerPlayer p, int what, boolean tell) {
        long now = p.level().getGameTime();
        Long last = TOLD.get(p.getUUID());
        if (last != null && now >= last && now - last < 20) {
            return;
        }
        TOLD.put(p.getUUID(), now);
        p.setAttached(ModData.NOPE, now);
        MatchData d = MatchData.get(p.level().getServer());
        Member m = d.member(p.getUUID());
        if (m != null) {
            m.denied++;
            d.changed();
        }
        p.level().playSound(null, p.getX(), p.getY() + 0.9, p.getZ(), ModSounds.CANNOT, SoundSource.PLAYERS, 0.8F, 0.92F + p.getRandom().nextFloat() * 0.16F);
        if (tell) {
            Fx.to(p, Fx.CANNOT, what, 0, "");
        }
    }

    // ------------------------------------------------------------------ what he did

    public static void work(@Nullable Player player, Action a, int n) {
        if (player instanceof ServerPlayer p) {
            MatchData d = MatchData.get(p.level().getServer());
            Member m = d.phase == MatchData.Phase.RUNNING && !d.paused ? d.member(p.getUUID()) : null;
            if (m != null) {
                m.work[a.ordinal()] += n;
                d.changed();
            }
        }
    }

    private static void once(Player player, Action a) {
        if (player instanceof ServerPlayer p) {
            long now = p.level().getGameTime();
            Long last = WORKED.put(p.getUUID(), now);
            if (last == null || now - last > 5 || now < last) {
                work(p, a, 1);
            }
        }
    }
}
