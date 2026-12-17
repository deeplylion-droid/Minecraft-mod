package com.prigioni.event;

import com.prigioni.ModSounds;
import com.prigioni.data.Side;
import com.prigioni.prison.Census;
import com.prigioni.prison.Prisons;
import com.prigioni.util.Fx;
import com.prigioni.vehicle.Transfers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Fires in the prisons (lit by the rival, by a bandit's TNT...): the directors are told, the fire brigade comes
 * when called by phone, the extinguisher puts out what it hits.
 */
public final class Fires {
    private Fires() {
    }

    private static final boolean[] BURNING = new boolean[2];
    /**
     * The fires of an event keep burning until someone puts them out (fire on the yard's ground would die by itself
     * in a few seconds, before the firemen arrive), and they spread a little.
     */
    private static final java.util.List<java.util.Set<BlockPos>> LIT = java.util.List.of(new java.util.HashSet<>(), new java.util.HashSet<>());
    /** Until when (game time) the fires of each prison keep burning on their own. */
    private static final long[] UNTIL = new long[2];
    /** How long a fire burns if nobody puts it out (ticks). */
    public static final int BURN_TICKS = 20 * 180;
    /** At most this many fires in a prison; a new one every SPREAD_TICKS beside one that burns. */
    public static final int MOST = 14;
    public static final int SPREAD_TICKS = 20 * 9;

    public static void tick(MinecraftServer server) {
        if (server.overworld().getGameTime() % 20 != 5) {
            return;
        }
        keepBurning(server.overworld());
        for (Side side : Side.ALL) {
            boolean now = Census.fires(side) > 0;
            if (now && !BURNING[side.ordinal()]) {
                for (ServerPlayer d : Prisons.directors(server, side)) {
                    Fx.bannerTo(d, "prigioni.banner.fire", 0xFF7020, 70, Fx.SOUND_FIRE, side.prisonKey());
                }
            }
            BURNING[side.ordinal()] = now;
        }
    }

    private static void keepBurning(ServerLevel level) {
        long now = level.getGameTime();
        for (Side side : Side.ALL) {
            java.util.Set<BlockPos> lit = LIT.get(side.ordinal());
            if (lit.isEmpty()) {
                continue;
            }
            if (now > UNTIL[side.ordinal()]) {
                lit.clear();
                continue;
            }
            for (BlockPos f : lit) {
                if (level.getBlockState(f).isAir() && level.getBlockState(f.below()).isFaceSturdy(level, f.below(), net.minecraft.core.Direction.UP)) {
                    level.setBlock(f, Blocks.FIRE.defaultBlockState(), 3);
                }
            }
            if (lit.size() < MOST && now % SPREAD_TICKS < 20) {
                net.minecraft.util.RandomSource r = level.getRandom();
                BlockPos from = lit.stream().skip(r.nextInt(lit.size())).findFirst().orElse(null);
                if (from != null) {
                    BlockPos to = lightNear(level, from.offset(r.nextInt(5) - 2, 0, r.nextInt(5) - 2));
                    if (to != null) {
                        lit.add(to);
                    }
                }
            }
        }
    }

    /** Lights a fire at {@code base} or a little above or below it, where it can stand; null if there is no place. */
    private static @org.jspecify.annotations.Nullable BlockPos lightNear(ServerLevel level, BlockPos base) {
        for (int dy = -2; dy <= 3; dy++) {
            BlockPos f = base.above(dy);
            if (level.getBlockState(f).isAir() && level.getBlockState(f.below()).isFaceSturdy(level, f.below(), net.minecraft.core.Direction.UP)) {
                level.setBlock(f, Blocks.FIRE.defaultBlockState(), 3);
                return f;
            }
        }
        return null;
    }

    /** Puts out the fire around a point. */
    public static int putOut(ServerLevel level, Vec3 at, double radius) {
        for (java.util.Set<BlockPos> lit : LIT) {
            lit.removeIf(f -> Vec3.atCenterOf(f).distanceToSqr(at) <= (radius + 0.5) * (radius + 0.5));
        }
        int n = 0;
        BlockPos c = BlockPos.containing(at);
        int r = (int) Math.ceil(radius);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + y * y + z * z > radius * radius) {
                        continue;
                    }
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    if (level.getBlockState(m).is(BlockTags.FIRE)) {
                        level.setBlock(m, Blocks.AIR.defaultBlockState(), 3);
                        level.sendParticles(ParticleTypes.CLOUD, m.getX() + 0.5, m.getY() + 0.3, m.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0.02);
                        n++;
                    }
                }
            }
        }
        if (n > 0) {
            level.playSound(null, c, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.2F);
        }
        return n;
    }

    /** The extinguisher, held: a jet of foam where the player looks (6 blocks). */
    public static void spray(ServerLevel level, ServerPlayer sp, int ticks) {
        if (ticks % 2 != 0) {
            return;
        }
        Vec3 eye = sp.getEyePosition();
        Vec3 end = eye.add(sp.getViewVector(1.0F).scale(6.0));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, sp));
        Vec3 at = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        putOut(level, at, 1.8);
        if (ticks % 4 == 0) {
            Fx.send(level, Fx.FOAM, sp, null, at, 1.0F, 48.0);
        }
        if (ticks % 10 == 0) {
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.EXTINGUISHER, SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    /** A fire in the prison (the command, for the video): flames on a few spots of the yard and of the buildings. */
    public static int start(MinecraftServer server, Side side) {
        ServerLevel level = server.overworld();
        net.minecraft.util.RandomSource r = level.getRandom();
        int lit = 0;
        for (int tries = 0; tries < 40 && lit < 6; tries++) {
            Vec3 at = com.prigioni.prison.Places.yardSpot(server, side, r);
            if (at == null) {
                break;
            }
            BlockPos base = BlockPos.containing(at).offset(r.nextInt(9) - 4, 0, r.nextInt(9) - 4);
            BlockPos f = lightNear(level, base);
            if (f != null) {
                LIT.get(side.ordinal()).add(f);
                lit++;
            }
        }
        if (lit > 0) {
            UNTIL[side.ordinal()] = level.getGameTime() + BURN_TICKS;
            Census.refresh(server);
        }
        return lit;
    }

    /** The fire brigade called by phone. */
    public static boolean callBrigade(ServerPlayer sp, Side side) {
        MinecraftServer server = sp.level().getServer();
        if (Census.fires(side) == 0) {
            Prisons.denied(sp, "prigioni.fire.none");
            return false;
        }
        return Transfers.fireTruck(server, side, sp);
    }
}
