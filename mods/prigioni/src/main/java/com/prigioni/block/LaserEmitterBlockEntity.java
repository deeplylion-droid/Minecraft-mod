package com.prigioni.block;

import com.prigioni.defense.Lasers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Finds its partner post (towards +x or +z only, so each beam belongs to one post) every second. */
public class LaserEmitterBlockEntity extends BlockEntity {
    public static final int RANGE = 12;
    private @Nullable BlockPos partner;
    private int check;

    public LaserEmitterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.LASER_ENTITY, pos, state);
    }

    /** The other end of this post's beam (null = no beam from this post). */
    public @Nullable BlockPos partner() {
        return this.partner;
    }

    private void look(Level level) {
        this.partner = null;
        for (Direction d : new Direction[]{Direction.EAST, Direction.SOUTH}) {
            BlockPos.MutableBlockPos m = this.worldPosition.mutable();
            for (int i = 1; i <= RANGE; i++) {
                m.move(d);
                BlockState s = level.getBlockState(m);
                if (s.is(ModBlocks.LASER_EMITTER)) {
                    if (i > 1) {
                        this.partner = m.immutable();
                    }
                    return;
                }
                if (!s.getCollisionShape(level, m).isEmpty() && !s.is(net.minecraft.world.level.block.Blocks.IRON_BARS)) {
                    break;
                }
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LaserEmitterBlockEntity be) {
        if (be.check-- <= 0) {
            be.check = 20;
            be.look(level);
        }
        if (be.partner != null) {
            Lasers.tickBeam(level, pos, be.partner);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, LaserEmitterBlockEntity be) {
        if (be.check-- <= 0) {
            be.check = 20;
            be.look(level);
        }
    }
}
