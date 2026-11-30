package com.naufraghi.raft;

import com.naufraghi.entity.ModEntities;
import com.naufraghi.entity.Shark;
import com.naufraghi.server.ModRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * There is always a shark: one for every player out at sea or on the shore, coming from the open
 * water 40-56 blocks away. Killed, the next one comes after a few minutes.
 */
public final class SharkSpawner {
    private SharkSpawner() {
    }

    /** Ticks before a new shark after one dies near a player. */
    public static final int RESPAWN = 20 * 60 * 3;
    private static final Map<UUID, Long> LAST_DEATH = new HashMap<>();

    public static void tick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD || level.getGameTime() % 100 != 37 || !level.getGameRules().get(ModRules.SHARKS)
                || level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            return;
        }
        RandomSource r = level.getRandom();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) {
                continue;
            }
            Long died = LAST_DEATH.get(p.getUUID());
            // (a death "in the future" was in another world: in single player this map outlives the world)
            if (died != null && level.getGameTime() - died < RESPAWN && died <= level.getGameTime()) {
                continue;
            }
            if (!Shark.near(level, p.position(), 96.0).isEmpty()) {
                continue;
            }
            Vec3 at = spot(level, p.position(), r);
            if (at != null) {
                spawn(level, at, (float) Math.toDegrees(Math.atan2(p.getZ() - at.z, p.getX() - at.x)) - 90.0F);
            }
        }
    }

    /** Open, deep water 40-56 blocks from the player. */
    private static @Nullable Vec3 spot(ServerLevel level, Vec3 from, RandomSource r) {
        int sea = level.getSeaLevel();
        for (int i = 0; i < 10; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = 40 + r.nextDouble() * 16;
            int x = Mth.floor(from.x + Math.cos(a) * d);
            int z = Mth.floor(from.z + Math.sin(a) * d);
            if (!level.isLoaded(new BlockPos(x, sea, z))) {
                continue;
            }
            boolean deep = true;
            for (int y = sea - 1; y >= sea - 6 && deep; y--) {
                deep = level.getFluidState(new BlockPos(x, y, z)).is(FluidTags.WATER);
            }
            if (deep) {
                return new Vec3(x + 0.5, sea - 1.5, z + 0.5);
            }
        }
        return null;
    }

    public static @Nullable Shark spawn(ServerLevel level, Vec3 at, float yaw) {
        Shark s = ModEntities.SHARK.create(level, EntitySpawnReason.EVENT);
        if (s == null) {
            return null;
        }
        s.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        s.setYBodyRot(yaw);
        s.setYHeadRot(yaw);
        level.addFreshEntity(s);
        return s;
    }

    /** A shark died: the players around get a few minutes of peace. */
    public static void died(ServerLevel level, Shark shark) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(shark) < 128 * 128) {
                LAST_DEATH.put(p.getUUID(), level.getGameTime());
            }
        }
    }
}
