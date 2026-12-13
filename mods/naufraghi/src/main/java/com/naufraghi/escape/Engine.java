package com.naufraghi.escape;

import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.item.ModItems;
import com.naufraghi.wreck.Wreck;
import com.naufraghi.wreck.WreckData;
import com.naufraghi.wreck.WreckLayout;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;

/**
 * What the wreck needs to sail, in its engine room and at its stern: the missing blade of the propeller
 * (from the steamer in the ship graveyard), coal for the boiler (64, shovelled in at the fire doors), the
 * boiler lit with a flint (three minutes to raise steam), then at night, with the lighthouse burning and
 * everybody aboard, the telegraph lever on the bridge: full ahead.
 */
public final class Engine {
    private Engine() {
    }

    public static final int COAL_NEEDED = 64;
    /** Ticks to raise steam once the boiler is lit. */
    public static final int PRESSURE_TICKS = 3600;
    /** The boiler's fire doors (template space): blast furnaces at the bottom of the boiler, facing the stokehold (x 32). */
    public static final int[][] FIRE_DOORS = {{31, 2, WreckLayout.CENTRE_Z - 2}, {31, 2, WreckLayout.CENTRE_Z}, {31, 2, WreckLayout.CENTRE_Z + 2}};
    /** Where the 2.0 template had them, facing the engine block and walled in: moved forward by {@link #fixFireDoors}. */
    private static final int OLD_DOOR_X = 29;
    /** Where the missing propeller blade goes, and the cells of the propeller one can click to fit it. */
    public static final int[] BLADE = {3, 2, WreckLayout.CENTRE_Z + 1};
    /** The telegraph lever on the bridge (template space). */
    public static final int[] TELEGRAPH = {33, 15, WreckLayout.CENTRE_Z + 2};

    public static void init() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || level.isClientSide() || !(player instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            Wreck.View v = Wreck.view(level);
            if (!v.placed()) {
                return InteractionResult.PASS;
            }
            BlockPos t = v.template(hit.getBlockPos());
            ServerLevel sl = (ServerLevel) level;
            if (isFireDoor(t)) {
                fixFireDoors(sl, v);
                boiler(sl, sp, player.getItemInHand(hand));
                return InteractionResult.SUCCESS;
            }
            if (isPropeller(t) && player.getItemInHand(hand).is(ModItems.PROPELLER_BLADE)) {
                fitBlade(sl, sp, player.getItemInHand(hand));
                return InteractionResult.SUCCESS;
            }
            if (t.getX() == TELEGRAPH[0] && (t.getY() == TELEGRAPH[1] || t.getY() == TELEGRAPH[1] - 1) && t.getZ() == TELEGRAPH[2]) {
                telegraph(sl, sp);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    /** A fire door, or the boiler's front around them (the whole face onto the stokehold answers). */
    private static boolean isFireDoor(BlockPos t) {
        return t.getX() == FIRE_DOORS[0][0] && t.getY() >= 2 && t.getY() <= 4 && Math.abs(t.getZ() - WreckLayout.CENTRE_Z) <= 3;
    }

    /**
     * A wreck placed with the 2.0 template has its fire doors on the far side of the boiler, against the engine:
     * nobody can reach them. Once its chunk is there, they move to the front (the same blocks the template has now).
     */
    private static void fixFireDoors(ServerLevel level, Wreck.View v) {
        BlockPos probe = v.world(FIRE_DOORS[1]);
        if (level.getChunkSource().getChunkNow(probe.getX() >> 4, probe.getZ() >> 4) == null
                || level.getBlockState(probe).is(Blocks.BLAST_FURNACE)) {
            return;
        }
        Direction front = com.naufraghi.wreck.WreckMask.toWorld(v.rotation(), Direction.EAST);
        int moved = 0;
        for (int[] d : FIRE_DOORS) {
            BlockPos old = v.world(new int[]{OLD_DOOR_X, d[1], d[2]});
            BlockState was = level.getBlockState(old);
            boolean lit = was.is(Blocks.BLAST_FURNACE) && was.getValue(AbstractFurnaceBlock.LIT);
            if (was.is(Blocks.BLAST_FURNACE)) {
                // the boiler's own stone, as gen_ship.py lays it ((y + z) % 3 == 0: blackstone)
                level.setBlock(old, ((d[1] + d[2]) % 3 != 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.BLACKSTONE).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(v.world(d), Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, front)
                    .setValue(AbstractFurnaceBlock.LIT, lit), Block.UPDATE_CLIENTS);
            moved++;
        }
        Naufraghi.LOGGER.info("Moved the wreck's {} fire doors to the front of the boiler", moved);
    }

    /** The top rungs of the two ladders up to the forecastle and the poop deck (template space, facing), as gen_ship.py lays them. */
    private static final int[][] TOP_RUNGS = {{46, 12, 11}, {10, 12, 3}};
    private static final Direction[] RUNG_FACING = {Direction.WEST, Direction.EAST};

    /**
     * A wreck placed with the 2.0 template lost its telegraph lever as it came down (the lever stood on a wall post,
     * which cannot hold one) and the top rungs of two ladders (against holes in the decks' edges): once its chunk is
     * there, the pedestal becomes a full block and the lever, the deck edges and the rungs go back.
     */
    private static void fixTelegraph(ServerLevel level, Wreck.View v) {
        BlockPos lever = v.world(TELEGRAPH);
        if (level.getChunkSource().getChunkNow(lever.getX() >> 4, lever.getZ() >> 4) == null || level.getBlockState(lever).is(Blocks.LEVER)
                || !level.getBlockState(lever).isAir()) {
            return;
        }
        BlockPos post = lever.below();
        if (!level.getBlockState(post).isFaceSturdy(level, post, Direction.UP)) {
            level.setBlock(post, Blocks.POLISHED_ANDESITE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(lever, Blocks.LEVER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.ATTACH_FACE,
                        net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,
                        com.naufraghi.wreck.WreckMask.toWorld(v.rotation(), Direction.EAST))
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED, true), Block.UPDATE_CLIENTS);
        for (int i = 0; i < TOP_RUNGS.length; i++) {
            int[] r = TOP_RUNGS[i];
            Direction face = com.naufraghi.wreck.WreckMask.toWorld(v.rotation(), RUNG_FACING[i]);
            BlockPos rung = v.world(r);
            BlockPos edge = rung.relative(face.getOpposite());
            if (level.getBlockState(edge).isAir()) {
                level.setBlock(edge, Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            if (level.getBlockState(rung).isAir()) {
                level.setBlock(rung, Blocks.LADDER.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, face), Block.UPDATE_CLIENTS);
            }
        }
        Naufraghi.LOGGER.info("Put back the wreck's telegraph lever (and the top rungs of its ladders)");
    }

    private static boolean isPropeller(BlockPos t) {
        return t.getX() >= 2 && t.getX() <= 5 && t.getY() >= 0 && t.getY() <= 4 && Math.abs(t.getZ() - WreckLayout.CENTRE_Z) <= 2;
    }

    // ------------------------------------------------------------------ the boiler

    private static void boiler(ServerLevel level, ServerPlayer player, ItemStack stack) {
        EscapeData data = EscapeData.get(level.getServer());
        Wreck.View v = Wreck.view(level);
        Vec3 door = v.centre(FIRE_DOORS[1]);
        if (stack.is(ItemTags.COALS) || stack.is(Items.COAL_BLOCK)) {
            if (data.coal >= COAL_NEEDED) {
                player.sendOverlayMessage(Component.translatable("naufraghi.engine.coal_full"));
                return;
            }
            int each = stack.is(Items.COAL_BLOCK) ? 9 : 1;
            int want = (COAL_NEEDED - data.coal + each - 1) / each;
            int used = Math.min(want, stack.getCount());
            data.coal = Math.min(COAL_NEEDED, data.coal + used * each);
            data.setDirty();
            if (!player.hasInfiniteMaterials()) {
                stack.shrink(used);
            }
            level.playSound(null, door.x, door.y, door.z, ModSounds.COAL_LOAD, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, door.x, door.y + 0.4, door.z, 6, 0.3, 0.2, 0.3, 0.01);
            player.sendOverlayMessage(Component.translatable("naufraghi.engine.coal", data.coal, COAL_NEEDED).withStyle(ChatFormatting.GRAY));
            Naufraghi.LOGGER.info("{} loaded coal into the boiler: {}/{}", player.getName().getString(), data.coal, COAL_NEEDED);
            return;
        }
        if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
            if (data.steam || data.steamAt != EscapeData.NONE) {
                status(level, player, data);
                return;
            }
            if (data.coal < COAL_NEEDED) {
                player.sendOverlayMessage(Component.translatable("naufraghi.engine.need_coal", data.coal, COAL_NEEDED));
                level.playSound(null, door.x, door.y, door.z, net.minecraft.sounds.SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                return;
            }
            if (stack.is(Items.FLINT_AND_STEEL)) {
                stack.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            } else if (!player.hasInfiniteMaterials()) {
                stack.shrink(1);
            }
            light(level, data);
            Naufraghi.LOGGER.info("{} lit the boiler", player.getName().getString());
            return;
        }
        status(level, player, data);
    }

    /** Lights the boiler: the fire doors glow, the pressure starts to rise. */
    public static void light(ServerLevel level, EscapeData data) {
        data.steamAt = level.getGameTime();
        data.setDirty();
        Wreck.View v = Wreck.view(level);
        for (int[] d : FIRE_DOORS) {
            BlockPos p = v.world(d);
            BlockState s = level.getBlockState(p);
            if (s.hasProperty(AbstractFurnaceBlock.LIT)) {
                level.setBlock(p, s.setValue(AbstractFurnaceBlock.LIT, true), Block.UPDATE_ALL);
            }
        }
        Vec3 door = v.centre(FIRE_DOORS[1]);
        level.playSound(null, door.x, door.y, door.z, ModSounds.BOILER_LIGHT, SoundSource.BLOCKS, 2.0F, 1.0F);
        level.sendParticles(ParticleTypes.FLAME, door.x, door.y + 0.3, door.z, 30, 0.6, 0.3, 0.6, 0.05);
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceTo(door) < 32) {
                p.sendOverlayMessage(Component.translatable("naufraghi.engine.lit").withStyle(ChatFormatting.GOLD));
            }
        }
    }

    private static void status(ServerLevel level, ServerPlayer player, EscapeData data) {
        if (data.steam) {
            player.sendOverlayMessage(Component.translatable("naufraghi.engine.ready").withStyle(ChatFormatting.GOLD));
        } else if (data.steamAt != EscapeData.NONE) {
            player.sendOverlayMessage(Component.translatable("naufraghi.engine.pressure", pressure(level, data)).withStyle(ChatFormatting.GOLD));
        } else {
            player.sendOverlayMessage(Component.translatable(data.coal >= COAL_NEEDED ? "naufraghi.engine.cold_full" : "naufraghi.engine.cold",
                    data.coal, COAL_NEEDED));
        }
    }

    /** The pressure in percent. */
    public static int pressure(ServerLevel level, EscapeData data) {
        if (data.steam) {
            return 100;
        }
        if (data.steamAt == EscapeData.NONE) {
            return 0;
        }
        return (int) Math.min(100, (level.getGameTime() - data.steamAt) * 100 / PRESSURE_TICKS);
    }

    /** Every tick: the boiler burning, the pressure rising, the funnel smoking. */
    public static void tick(ServerLevel level, EscapeData data) {
        if (level.getGameTime() % 100 == 37) {
            Wreck.View w = Wreck.view(level);
            if (w.placed()) {
                fixFireDoors(level, w);
                fixTelegraph(level, w);
            }
        }
        if (data.steamAt == EscapeData.NONE && !data.steam) {
            return;
        }
        Wreck.View v = Wreck.view(level);
        if (!v.placed()) {
            return;
        }
        long now = level.getGameTime();
        int pressure = pressure(level, data);
        Vec3 funnel = v.centre(WreckLayout.FUNNEL[0]).add(0, 0.6, 0);
        if (!level.isLoaded(BlockPos.containing(funnel))) {
            if (!data.steam && pressure >= 100) {
                data.steam = true;
                data.setDirty();
            }
            return;
        }
        if (now % 3 == 0) {
            int puffs = 1 + pressure / 34;
            level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, funnel.x, funnel.y, funnel.z, puffs, 0.35, 0.2, 0.35, 0.02);
        }
        Vec3 door = v.centre(FIRE_DOORS[1]);
        if (now % 60 == 0) {
            level.playSound(null, door.x, door.y, door.z, ModSounds.BOILER_ROAR, SoundSource.BLOCKS, 1.4F, 0.8F + pressure / 250.0F);
        }
        if (!data.steam && now % 100 == 0) {
            // valves hissing as the pressure rises
            level.playSound(null, door.x, door.y + 2, door.z, ModSounds.STEAM_HISS, SoundSource.BLOCKS, 0.4F + pressure / 120.0F, 1.0F);
            level.sendParticles(ParticleTypes.CLOUD, door.x + 1.5, door.y + 2.5, door.z, 3 + pressure / 20, 0.3, 0.2, 0.3, 0.02);
        }
        if (now % 20 == 0 && !data.steam) {
            for (ServerPlayer p : level.players()) {
                if (Wreck.aboard(p) && p.position().distanceTo(door) < 14) {
                    p.sendOverlayMessage(Component.translatable("naufraghi.engine.pressure", pressure).withStyle(ChatFormatting.GOLD));
                }
            }
        }
        if (!data.steam && pressure >= 100) {
            data.steam = true;
            data.setDirty();
            level.playSound(null, funnel.x, funnel.y, funnel.z, ModSounds.SHIP_HORN, SoundSource.BLOCKS, 8.0F, 1.0F);
            level.sendParticles(ParticleTypes.CLOUD, funnel.x, funnel.y + 1, funnel.z, 40, 0.5, 1.0, 0.5, 0.15);
            for (ServerPlayer p : level.players()) {
                if (p.position().distanceTo(funnel) < 160) {
                    p.sendOverlayMessage(Component.translatable("naufraghi.engine.ready").withStyle(ChatFormatting.GOLD));
                }
            }
            Naufraghi.LOGGER.info("The wreck has steam up");
            Escape.tobiaSays(level, com.naufraghi.tobia.Pictos.steamUp(), com.naufraghi.entity.Tobia.POINT);
        }
    }

    // ------------------------------------------------------------------ the propeller

    private static void fitBlade(ServerLevel level, ServerPlayer player, ItemStack stack) {
        EscapeData data = EscapeData.get(level.getServer());
        if (data.blade) {
            player.sendOverlayMessage(Component.translatable("naufraghi.engine.blade_done"));
            return;
        }
        Wreck.View v = Wreck.view(level);
        BlockPos at = v.world(BLADE);
        BlockState blade = Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.SOUTH).setValue(TrapDoorBlock.HALF, Half.BOTTOM)
                .setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.WATERLOGGED, level.getFluidState(at).isSource()).rotate(v.rotation());
        level.setBlock(at, blade, Block.UPDATE_ALL);
        if (!player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        data.blade = true;
        data.setDirty();
        Vec3 c = Vec3.atCenterOf(at);
        level.playSound(null, c.x, c.y, c.z, ModSounds.BLADE_FIT, SoundSource.BLOCKS, 1.5F, 0.9F);
        level.sendParticles(ParticleTypes.BUBBLE, c.x, c.y, c.z, 30, 0.5, 0.5, 0.5, 0.1);
        level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 12, 0.4, 0.4, 0.4, 0.1);
        player.sendOverlayMessage(Component.translatable("naufraghi.engine.blade").withStyle(ChatFormatting.GOLD));
        Naufraghi.LOGGER.info("{} fitted the propeller blade at {}", player.getName().getString(), at.toShortString());
        Escape.tobiaSays(level, com.naufraghi.tobia.Pictos.bladeFitted(), com.naufraghi.entity.Tobia.NOD);
    }

    // ------------------------------------------------------------------ full ahead

    private static void telegraph(ServerLevel level, ServerPlayer player) {
        EscapeData data = EscapeData.get(level.getServer());
        String missing = missing(level, data);
        Wreck.View v = Wreck.view(level);
        Vec3 c = v.centre(TELEGRAPH);
        if (missing != null) {
            level.playSound(null, c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6F, 0.6F);
            player.sendOverlayMessage(Component.translatable("naufraghi.engine.not_yet." + missing));
            return;
        }
        Escape.depart(level, data);
    }

    /** What is still missing to sail (a key of naufraghi.engine.not_yet.*), or null. */
    public static @org.jspecify.annotations.Nullable String missing(ServerLevel level, EscapeData data) {
        if (data.departed) {
            return "gone";
        }
        if (!data.reef) {
            return "reef";
        }
        if (!data.blade) {
            return "blade";
        }
        if (!data.steam) {
            return data.steamAt == EscapeData.NONE ? "cold" : "pressure";
        }
        if (!Lighthouse.night(level)) {
            return "day";
        }
        if (!Lighthouse.burning(level)) {
            return "dark";
        }
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (!p.isSpectator() && !Wreck.aboard(p)) {
                return "aboard";
            }
        }
        return null;
    }

    public static boolean isWreck(Level level, BlockPos pos) {
        Wreck.View v = Wreck.view(level);
        return v.placed() && Wreck.inBox(v.template(pos));
    }

    /** The wreck's data for the server's overworld. */
    public static WreckData wreck(ServerLevel level) {
        return WreckData.get(level.getServer());
    }

    /** For the tests. */
    public static void fill(ServerLevel level, EscapeData data) {
        data.coal = COAL_NEEDED;
        data.setDirty();
    }
}
