package com.naufraghi.raft;

import com.naufraghi.entity.Anaconda;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.server.ModRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Anacondas live in the shallows along the shores: one lies in wait somewhere 24-40 blocks from each
 * player who is near land, never two close together. Killed, the next comes after five minutes.
 */
public final class AnacondaSpawner {
    private AnacondaSpawner() {
    }

    public static final int RESPAWN = 20 * 60 * 5;
    private static long lastDeath = -RESPAWN;

    public static void died(ServerLevel level) {
        lastDeath = level.getGameTime();
    }

    public static void tick(ServerLevel level) {
        if (lastDeath > level.getGameTime()) {
            // that death was in another world (in single player this outlives the world)
            lastDeath = -RESPAWN;
        }
        if (level.dimension() != Level.OVERWORLD || level.getGameTime() % 200 != 91 || !level.getGameRules().get(ModRules.ANACONDAS)
                || level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL || level.getGameTime() - lastDeath < RESPAWN) {
            return;
        }
        RandomSource r = level.getRandom();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative()) {
                continue;
            }
            boolean near = false;
            for (Anaconda a : Anaconda.SERVER) {
                if (a.level() == level && a.distanceToSqr(p) < 96 * 96) {
                    near = true;
                    break;
                }
            }
            if (near) {
                continue;
            }
            Vec3 at = spot(level, p.position(), r);
            if (at != null && level.getNearestPlayer(at.x, at.y, at.z, 16.0, false) == null) {
                spawn(level, at, r.nextFloat() * 360.0F);
            }
        }
    }

    /** Shallow water by the shore, 24-40 blocks from the player. */
    private static @Nullable Vec3 spot(ServerLevel level, Vec3 from, RandomSource r) {
        for (int i = 0; i < 16; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = 24 + r.nextDouble() * 16;
            int x = Mth.floor(from.x + Math.cos(a) * d);
            int z = Mth.floor(from.z + Math.sin(a) * d);
            if (!level.isLoaded(new BlockPos(x, 64, z))) {
                continue;
            }
            BlockPos top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, new BlockPos(x, 0, z)).below();
            if (Anaconda.shore(level, top)) {
                return Vec3.atBottomCenterOf(top).add(0, 0.55, 0);
            }
        }
        return null;
    }

    public static @Nullable Anaconda spawn(ServerLevel level, Vec3 at, float yaw) {
        Anaconda a = ModEntities.ANACONDA.create(level, EntitySpawnReason.EVENT);
        if (a == null) {
            return null;
        }
        a.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        a.trail.resetCoiled(a.position(), yaw);
        level.addFreshEntity(a);
        return a;
    }
}
