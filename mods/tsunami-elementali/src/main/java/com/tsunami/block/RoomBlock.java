package com.tsunami.block;

import com.tsunami.bunker.Rooms;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Furniture that looks the same from every side (the radar table). */
public class RoomBlock extends Block {
    private final VoxelShape shape;

    public RoomBlock(BlockBehaviour.Properties properties, double height) {
        super(properties);
        this.shape = Block.box(0.0, 0.0, 0.0, 16.0, height, 16.0);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shape;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            Rooms.use(sp, pos, state);
        }
        return InteractionResult.SUCCESS;
    }
}
