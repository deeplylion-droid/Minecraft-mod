package com.naufraghi.block;

import com.naufraghi.ModSounds;
import com.naufraghi.escape.Temple;
import com.naufraghi.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** A round hollow ringed with gold on the temple's façade: a pearl fits in it. Three of them open the seal. */
public class PearlSocketBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");

    public PearlSocketBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FILLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILLED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        if (state.getValue(FILLED) || !stack.is(ModItems.PEARL)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel server) {
            level.setBlock(pos, state.setValue(FILLED, true), Block.UPDATE_ALL);
            stack.consume(1, player);
            Vec3 c = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(state.getValue(FACING).getUnitVec3i()).scale(0.55));
            server.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 14, 0.15, 0.15, 0.15, 0.03);
            level.playSound(null, pos, ModSounds.SOCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            Temple.socketFilled(server, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(FILLED) && level.isClientSide()) {
            player.sendOverlayMessage(Component.translatable("naufraghi.temple.socket"));
        }
        return state.getValue(FILLED) ? InteractionResult.PASS : InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(FILLED) && random.nextInt(4) == 0) {
            Vec3 c = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(state.getValue(FACING).getUnitVec3i()).scale(0.56));
            level.addParticle(ParticleTypes.GLOW, c.x + (random.nextDouble() - 0.5) * 0.3, c.y + (random.nextDouble() - 0.5) * 0.3,
                    c.z + (random.nextDouble() - 0.5) * 0.3, 0.0, 0.01, 0.0);
        }
    }
}
