package com.ascensore.lift;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The opening of the lift: nothing to see (the two halves of the door are drawn by the client), but it stops whoever walks into the halves of the door,
 * wherever they are now.
 */
public class DoorBlock extends Block {
    private static final ConcurrentMap<Integer, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    public DoorBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter getter, BlockPos pos, CollisionContext context) {
        if (!(getter instanceof Level level)) {
            return Shapes.empty();
        }
        // in sixteenths: how far each half is from the middle
        int gap = (int) Math.round(Lift.of(level).gap(level.getGameTime(), 0.0F) * 16.0);
        boolean in = pos.getZ() < 0;
        int key = (pos.getX() + 8) << 8 | gap << 1 | (in ? 1 : 0);
        return SHAPES.computeIfAbsent(key, k -> shape(pos.getX(), gap, in));
    }

    /** The part of the two halves in the column of blocks x. */
    private static VoxelShape shape(int x, int gap, boolean in) {
        double half = Layout.DOOR_THICK / 2.0;
        double z0 = in ? 1.0 - half : 0.0;
        double z1 = in ? 1.0 : half;
        double g = gap / 16.0;
        double right = Math.min(x + 1.0, Layout.MID - g);      // the half on the -x side covers everything up to here
        double left = Math.max(x, Layout.MID + g);             // the other one from here on
        VoxelShape out = Shapes.empty();
        if (right > x + 0.001) {
            out = Shapes.or(out, Shapes.box(0.0, 0.0, z0, right - x, 1.0, z1));
        }
        if (left < x + 0.999) {
            out = Shapes.or(out, Shapes.box(left - x, 0.0, z0, 1.0, 1.0, z1));
        }
        return out;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
