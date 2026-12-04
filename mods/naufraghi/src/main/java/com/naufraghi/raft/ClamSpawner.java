package com.naufraghi.raft;

import com.naufraghi.block.ModBlocks;
import com.naufraghi.block.SeaUrchinBlock;
import com.naufraghi.entity.GiantClam;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.shell.Tide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The things that live on the sea bed: giant clams (never more than two within 72 blocks of a
 * player, on flat ground under 4-14 blocks of water, away from one another; they stay where they
 * are for good) and sea urchins in the shallows (a few new ones every dawn, never close together).
 */
public final class ClamSpawner {
    private ClamSpawner() {
    }

    public static void tick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD || level.getGameTime() % 400 != 213) {
            return;
        }
        RandomSource r = level.getRandom();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) {
                continue;
            }
            if (level.getEntitiesOfClass(GiantClam.class, p.getBoundingBox().inflate(72.0, 48.0, 72.0)).size() >= 2) {
                continue;
            }
            for (int i = 0; i < 12; i++) {
                Tide.Spot s = Tide.spot(level, p.blockPosition(), r, 22, 64);
                if (s == null || s.depth() < 4 || s.depth() > 14 || !flat(level, s.pos())) {
                    continue;
                }
                BlockPos at = s.pos();
                if (level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 14.0, false) != null
                        || !level.getEntitiesOfClass(GiantClam.class, new AABB(at).inflate(28.0, 16.0, 28.0)).isEmpty()) {
                    continue;
                }
                spawn(level, Vec3.atBottomCenterOf(at), r.nextFloat() * 360.0F);
                break;
            }
        }
    }

    /** Level ground under open water all round (it is a block and a half wide). */
    private static boolean flat(ServerLevel level, BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos q = pos.offset(dx, 0, dz);
                if (!level.getFluidState(q).is(FluidTags.WATER) || !level.getBlockState(q).getCollisionShape(level, q).isEmpty()
                        || !level.getFluidState(q.above()).is(FluidTags.WATER) || !level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static @Nullable GiantClam spawn(ServerLevel level, Vec3 at, float yaw) {
        GiantClam c = ModEntities.GIANT_CLAM.create(level, EntitySpawnReason.EVENT);
        if (c == null) {
            return null;
        }
        c.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        level.addFreshEntity(c);
        return c;
    }

    /** At dawn: up to {@code tries} new urchins in the shallows around a player. Returns how many. */
    public static int urchins(ServerLevel level, ServerPlayer p, int tries) {
        RandomSource r = level.getRandom();
        int left = 0;
        for (int i = 0; i < tries * 10 && left < tries; i++) {
            Tide.Spot s = Tide.spot(level, p.blockPosition(), r, 8, 44);
            if (s == null || s.depth() < 1 || s.depth() > 3 || !level.getBlockState(s.pos()).is(net.minecraft.world.level.block.Blocks.WATER)) {
                continue;
            }
            if (near(level, s.pos())) {
                continue;
            }
            level.setBlock(s.pos(), ModBlocks.SEA_URCHIN.defaultBlockState().setValue(SeaUrchinBlock.WATERLOGGED, true), 3);
            left++;
        }
        return left;
    }

    /** Another urchin within seven blocks? */
    private static boolean near(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    m.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (level.getBlockState(m).is(ModBlocks.SEA_URCHIN)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
