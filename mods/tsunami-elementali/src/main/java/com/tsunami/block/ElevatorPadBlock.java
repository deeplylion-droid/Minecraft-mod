package com.tsunami.block;

import com.tsunami.data.ModData;
import com.tsunami.data.Trip;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The floor of the elevator shaft at every floor of the bunker. A player riding the light beam passes
 * through all of them (same rule on the server and on the client, so nothing snaps back).
 */
public class ElevatorPadBlock extends Block {
    public static final BooleanProperty CENTER = BooleanProperty.create("center");

    public ElevatorPadBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(CENTER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CENTER);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext ec) {
            Entity e = ec.getEntity();
            if (e instanceof Player p && riding(p)) {
                return Shapes.empty();
            }
        }
        return Shapes.block();
    }

    public static boolean riding(Player p) {
        Trip trip = p.getAttached(ModData.TRIP);
        return trip != null && trip.active(p.level().getGameTime());
    }
}
