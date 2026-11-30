package com.naufraghi.raft;

import com.naufraghi.entity.Debris;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.entity.Raft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps the sea around the players stocked with debris: every few seconds, if there is not much
 * around, something new appears far away upstream and drifts towards them.
 */
public final class DebrisSpawner {
    private DebrisSpawner() {
    }

    public static final int MAX_AROUND = 14;

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % 60 != 0) {
            return;
        }
        Sea sea = Sea.get(level);
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || level.getEntitiesOfClass(Debris.class, p.getBoundingBox().inflate(64.0, 32.0, 64.0)).size() >= MAX_AROUND) {
                continue;
            }
            // near the sea only: in the water, on a raft, or on a beach
            if (!nearSea(level, p)) {
                continue;
            }
            float base = sea.currentAngle() + Mth.PI; // upstream
            for (int tries = 0; tries < 6; tries++) {
                float a = base + (level.getRandom().nextFloat() - 0.5F) * 2.2F;
                double dist = 22 + level.getRandom().nextDouble() * 30;
                double x = p.getX() + Mth.cos(a) * dist;
                double z = p.getZ() + Mth.sin(a) * dist;
                BlockPos col = BlockPos.containing(x, level.getSeaLevel() - 1, z);
                if (!level.isLoaded(col) || !level.getFluidState(col).is(FluidTags.WATER) || !level.getBlockState(col.above()).isAir()
                        || !level.getFluidState(col.below()).is(FluidTags.WATER)) {
                    continue;
                }
                double surface = Raft.surface(level, x, level.getSeaLevel(), z);
                Debris d = new Debris(ModEntities.DEBRIS, level);
                d.setKind(Debris.Kind.random(level.getRandom()));
                d.setPos(x, surface - 0.12, z);
                d.setYRot(level.getRandom().nextFloat() * 360.0F);
                level.addFreshEntity(d);
                break;
            }
        }
    }

    private static boolean nearSea(ServerLevel level, ServerPlayer p) {
        if (p.isInWater() || RaftAim.standingOn(p) != null) {
            return true;
        }
        BlockPos b = p.blockPosition();
        for (int[] d : new int[][]{{12, 0}, {-12, 0}, {0, 12}, {0, -12}, {8, 8}, {-8, -8}, {8, -8}, {-8, 8}}) {
            if (level.getFluidState(new BlockPos(b.getX() + d[0], level.getSeaLevel() - 1, b.getZ() + d[1])).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    static Vec3 unused() {
        return Vec3.ZERO;
    }
}
