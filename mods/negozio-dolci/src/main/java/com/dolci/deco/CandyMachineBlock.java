package com.dolci.deco;

import com.dolci.registry.ModItems;
import com.dolci.registry.ModSounds;
import com.dolci.sweet.Sweet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The cotton candy machine. Sugar starts it: the bowl spins and the pink cloud grows on the stick; when it is
 * done, a click with an empty hand (or a stick) takes the cotton candy. Sneaking with an empty hand turns it on
 * and off just for show.
 */
public class CandyMachineBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 15, 15);

    public CandyMachineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RUNNING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CandyMachineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return state.getValue(RUNNING) ? (l, p, s, be) -> {
            if (be instanceof CandyMachineBlockEntity machine) {
                machine.tick(l, p, s);
            }
        } : null;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CandyMachineBlockEntity machine)) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        boolean running = state.getValue(RUNNING);
        if (com.dolci.npc.Seal.sealed(level, pos)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("dolci.sealed").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(Items.SUGAR)) {
            if (running) {
                if (!level.isClientSide) {
                    player.displayClientMessage(Component.translatable("dolci.machine.busy"), true);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (!level.isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                start(level, pos, state, machine);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        boolean stick = stack.is(Items.STICK);
        if (!stack.isEmpty() && !stick || hand != InteractionHand.MAIN_HAND && !stick) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (running && machine.ready(level)) {
            if (stick && !player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            ItemStack candy = new ItemStack(ModItems.sweet(Sweet.BALLOON));
            if (!player.getInventory().add(candy)) {
                player.drop(candy, false);
            }
            level.playSound(null, pos, ModSounds.CANDY_POP.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            level.setBlock(pos, state.setValue(RUNNING, false), 3);
            machine.stop();
            return InteractionResult.CONSUME;
        }
        if (player.isShiftKeyDown() && stack.isEmpty()) {
            if (running) {
                level.setBlock(pos, state.setValue(RUNNING, false), 3);
                machine.stop();
            } else {
                start(level, pos, state, machine);
            }
            return InteractionResult.CONSUME;
        }
        player.displayClientMessage(Component.translatable(running ? "dolci.machine.wait" : "dolci.machine.sugar"), true);
        return InteractionResult.CONSUME;
    }

    private static void start(Level level, BlockPos pos, BlockState state, CandyMachineBlockEntity machine) {
        level.setBlock(pos, state.setValue(RUNNING, true), 3);
        machine.start();
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8F, 1.2F);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("block.dolci.cotton_candy_machine.desc").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
