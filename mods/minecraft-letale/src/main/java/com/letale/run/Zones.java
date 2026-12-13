package com.letale.run;

import com.letale.world.FastWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The zones of the world: every attempt starts in a new one, on a spiral round the first spawn
 * (6000 blocks apart, so nothing of the old attempt is near: in the Nether they are 750 apart).
 */
public final class Zones {
    private Zones() {
    }

    public static final double SPACING = 6000.0;
    private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));

    /** The middle of zone {@code k} (zone 0 is the origin itself). */
    public static BlockPos center(long originX, long originZ, int k) {
        if (k <= 0) {
            return new BlockPos((int) originX, 64, (int) originZ);
        }
        double r = SPACING * Math.sqrt(k);
        double a = k * GOLDEN_ANGLE;
        return new BlockPos((int) Math.round(originX + Math.cos(a) * r), 64, (int) Math.round(originZ + Math.sin(a) * r));
    }

    /** Land near {@code c} (from the terrain noise, nothing is generated), or null if it is all sea for a kilometre. */
    public static BlockPos land(ServerLevel over, BlockPos c) {
        if (FastWorld.landFromNoise(over, c.getX(), c.getZ())) {
            return c;
        }
        for (int r = 48; r <= 1200; r += 48) {
            int steps = Math.max(8, (int) (r * Mth.TWO_PI / 48));
            for (int i = 0; i < steps; i++) {
                double a = i * Mth.TWO_PI / steps;
                int x = c.getX() + (int) Math.round(Math.cos(a) * r);
                int z = c.getZ() + (int) Math.round(Math.sin(a) * r);
                if (FastWorld.landFromNoise(over, x, z)) {
                    return new BlockPos(x, 64, z);
                }
            }
        }
        return null;
    }

    /**
     * Where player {@code i} of {@code n} lies down round {@code home}: on solid ground (not water,
     * not leaves, not a roof), with room above, close to the home's height.
     */
    public static BlockPos bed(ServerLevel over, BlockPos home, int i, int n) {
        if (n <= 1) {
            BlockPos at = check(over, home.getX(), home.getZ(), home.getY());
            if (at != null) {
                return at;
            }
        }
        double base = n <= 1 ? 0.0 : i * Mth.TWO_PI / n;
        for (int r = n <= 1 ? 1 : 2; r <= 9; r++) {
            for (int k = 0; k < 12; k++) {
                double a = base + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * 0.35;
                int x = home.getX() + (int) Math.round(Math.cos(a) * r);
                int z = home.getZ() + (int) Math.round(Math.sin(a) * r);
                BlockPos at = check(over, x, z, home.getY());
                if (at != null) {
                    return at;
                }
            }
        }
        return home;
    }

    private static BlockPos check(ServerLevel over, int x, int z, int homeY) {
        BlockPos feet = FastWorld.ground(over, x, z);
        if (Math.abs(feet.getY() - homeY) > 3) {
            return null;
        }
        BlockState floor = over.getBlockState(feet.below());
        if (!floor.getFluidState().isEmpty() || floor.is(BlockTags.LEAVES) || !floor.isFaceSturdy(over, feet.below(), Direction.UP)) {
            return null;
        }
        for (int h = 0; h < 2; h++) {
            BlockState s = over.getBlockState(feet.above(h));
            if (!s.getCollisionShape(over, feet.above(h)).isEmpty() || !s.getFluidState().isEmpty()) {
                return null;
            }
        }
        return feet;
    }
}
