package com.naufraghi.raft;

import com.naufraghi.entity.Crab;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.entity.Seagull;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** Crabs on the beaches near the players, seagulls over the beaches and the sea, jellyfish in the sea at night. */
public final class CritterSpawner {
    private CritterSpawner() {
    }

    public static void tick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD || level.getGameTime() % 200 != 91) {
            return;
        }
        RandomSource r = level.getRandom();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) {
                continue;
            }
            if (level.getEntitiesOfClass(Crab.class, p.getBoundingBox().inflate(32.0, 16.0, 32.0)).size() < 3) {
                for (int i = 0; i < 6; i++) {
                    int x = Mth.floor(p.getX() + (r.nextDouble() - 0.5) * 56);
                    int z = Mth.floor(p.getZ() + (r.nextDouble() - 0.5) * 56);
                    if (Math.abs(x - p.getX()) < 12 && Math.abs(z - p.getZ()) < 12 || !level.isLoaded(new BlockPos(x, 64, z))) {
                        continue;
                    }
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    BlockPos below = new BlockPos(x, y - 1, z);
                    if (y > level.getSeaLevel() + 3 || !level.getBlockState(below).is(BlockTags.SAND) || !nearWater(level, below)) {
                        continue;
                    }
                    spawn(level, ModEntities.CRAB, x + 0.5, y, z + 0.5, r);
                    break;
                }
            }
            // at night the jellyfish come up, glowing
            if (!level.isBrightOutside() && level.getGameRules().get(com.naufraghi.server.ModRules.JELLYFISH)
                    && level.getEntitiesOfClass(com.naufraghi.entity.Jellyfish.class, p.getBoundingBox().inflate(48.0, 24.0, 48.0)).size() < 10) {
                for (int i = 0; i < 4; i++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    double d = 10 + r.nextDouble() * 30;
                    int x = Mth.floor(p.getX() + Math.cos(a) * d);
                    int z = Mth.floor(p.getZ() + Math.sin(a) * d);
                    int sea = level.getSeaLevel();
                    if (!level.isLoaded(new BlockPos(x, sea, z)) || !level.getFluidState(new BlockPos(x, sea - 1, z)).is(net.minecraft.tags.FluidTags.WATER)
                            || !level.getFluidState(new BlockPos(x, sea - 3, z)).is(net.minecraft.tags.FluidTags.WATER)) {
                        continue;
                    }
                    var j = ModEntities.JELLYFISH.create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
                    if (j != null) {
                        j.snapTo(x + 0.5, sea - 1.5 - r.nextDouble() * 1.5, z + 0.5, r.nextFloat() * 360.0F, 0.0F);
                        j.setColour(r.nextInt(3));
                        level.addFreshEntity(j);
                    }
                }
            }
            // monkeys live where the palms are: two at a time, never a crowd
            if (level.isBrightOutside() && level.getGameRules().get(com.naufraghi.server.ModRules.MONKEYS)
                    && level.getEntitiesOfClass(com.naufraghi.entity.Monkey.class, p.getBoundingBox().inflate(64.0, 32.0, 64.0)).size() < 3) {
                for (int i = 0; i < 8; i++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    double d = 20 + r.nextDouble() * 16;
                    int x = Mth.floor(p.getX() + Math.cos(a) * d);
                    int z = Mth.floor(p.getZ() + Math.sin(a) * d);
                    if (!level.isLoaded(new BlockPos(x, 64, z))) {
                        continue;
                    }
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos below = new BlockPos(x, y - 1, z);
                    if (y <= level.getSeaLevel() || !level.getFluidState(below).isEmpty() || !level.getBlockState(below).isSolidRender()
                            || !nearPalm(level, below.above())) {
                        continue;
                    }
                    spawn(level, ModEntities.MONKEY, x + 0.5, y, z + 0.5, r);
                    spawn(level, ModEntities.MONKEY, x + 0.5 + (r.nextDouble() - 0.5) * 3, y, z + 0.5 + (r.nextDouble() - 0.5) * 3, r);
                    break;
                }
            }
            if (level.getEntitiesOfClass(Seagull.class, p.getBoundingBox().inflate(48.0, 32.0, 48.0)).size() < 2 && level.isBrightOutside()) {
                double a = r.nextDouble() * Math.PI * 2;
                double x = p.getX() + Math.cos(a) * 30;
                double z = p.getZ() + Math.sin(a) * 30;
                if (level.isLoaded(BlockPos.containing(x, 64, z))) {
                    int ground = Math.max(level.getSeaLevel(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)));
                    if (ground <= level.getSeaLevel() + 6) {
                        spawn(level, ModEntities.SEAGULL, x, ground + 12, z, r);
                    }
                }
            }
        }
    }

    private static boolean nearWater(ServerLevel level, BlockPos p) {
        for (int dx = -4; dx <= 4; dx += 2) {
            for (int dz = -4; dz <= 4; dz += 2) {
                if (level.getFluidState(p.offset(dx, 0, dz)).is(FluidTags.WATER)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A palm trunk within a few blocks: where a monkey can run to. */
    private static boolean nearPalm(ServerLevel level, BlockPos p) {
        for (int dx = -6; dx <= 6; dx += 2) {
            for (int dz = -6; dz <= 6; dz += 2) {
                for (int dy = 0; dy <= 3; dy++) {
                    if (level.getBlockState(p.offset(dx, dy, dz)).is(com.naufraghi.block.ModBlocks.PALM_LOG)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void spawn(ServerLevel level, EntityType<? extends Mob> type, double x, double y, double z, RandomSource r) {
        Mob m = type.create(level, EntitySpawnReason.NATURAL);
        if (m == null) {
            return;
        }
        m.snapTo(x, y, z, r.nextFloat() * 360.0F, 0.0F);
        if (level.noCollision(m)) {
            level.addFreshEntity(m);
        }
    }
}
