package com.dolci.shop;

import com.dolci.money.BanknoteItem;
import com.dolci.money.Money;
import com.dolci.npc.Seal;
import com.dolci.registry.ModBlockEntities;
import com.dolci.registry.ModSounds;
import com.dolci.sweet.SweetItem;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The cash register. Its front (FACING) looks at the customers: the seller stands behind it. A click with
 * banknotes puts them in (sneaking: all the banknotes you carry), a click with an empty hand opens the drawer
 * and says the total, sneaking takes all the money out. A click with a sweet sells it to the customer in front
 * of the register ({@link Sales#buyerAt}). The total stays in the item when it is broken.
 */
public class CashRegisterBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 11, 15);

    public CashRegisterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CashRegisterBlockEntity(pos, state);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide) {
            Shop.add(level, pos);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            Shop.remove(level, pos);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof SweetItem) {
            // the seller behind the counter clicks the register: the sweet goes to the customer in front of it
            LivingEntity buyer = Sales.buyerAt(level, pos, state.getValue(FACING));
            if (buyer == null) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide && Seal.sealed(level, pos)) {
                player.displayClientMessage(Component.translatable("dolci.sealed").withStyle(ChatFormatting.RED), true);
                level.playSound(null, pos, ModSounds.STAMP.get(), SoundSource.BLOCKS, 0.4F, 1.4F);
                return InteractionResult.CONSUME;
            }
            return Sales.trySell(player, buyer, stack) ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
        }
        boolean money = stack.getItem() instanceof BanknoteItem;
        if (!money && (!stack.isEmpty() || hand != InteractionHand.MAIN_HAND)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (Seal.sealed(level, pos)) {
            player.displayClientMessage(Component.translatable("dolci.sealed").withStyle(ChatFormatting.RED), true);
            level.playSound(null, pos, ModSounds.STAMP.get(), SoundSource.BLOCKS, 0.4F, 1.4F);
            return InteractionResult.CONSUME;
        }
        if (!(level.getBlockEntity(pos) instanceof CashRegisterBlockEntity register)) {
            return InteractionResult.PASS;
        }
        if (money) {
            long added = 0;
            if (player.isShiftKeyDown()) {
                Inventory inv = player.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack s = inv.getItem(i);
                    if (s.getItem() instanceof BanknoteItem) {
                        added += Money.valueOf(s);
                        inv.setItem(i, ItemStack.EMPTY);
                    }
                }
            } else {
                added = Money.valueOf(stack);
                player.setItemInHand(hand, ItemStack.EMPTY);
            }
            register.add(added);
            level.playSound(null, pos, ModSounds.REGISTER_CHING.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.displayClientMessage(Component.translatable("dolci.register.added", Money.format(added), Money.format(register.total()))
                    .withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.CONSUME;
        }
        if (player.isShiftKeyDown()) {
            long total = register.total();
            if (total <= 0) {
                player.displayClientMessage(Component.translatable("dolci.register.empty").withStyle(ChatFormatting.GRAY), true);
                register.open();
                level.playSound(null, pos, ModSounds.REGISTER_DRAWER.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                return InteractionResult.CONSUME;
            }
            register.take();
            for (ItemStack note : Money.split(total)) {
                if (!player.getInventory().add(note)) {
                    player.drop(note, false);
                }
            }
            level.playSound(null, pos, ModSounds.REGISTER_DRAWER.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            level.playSound(null, pos, ModSounds.BANKNOTES.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.displayClientMessage(Component.translatable("dolci.register.taken", Money.format(total)).withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.CONSUME;
        }
        register.open();
        level.playSound(null, pos, ModSounds.REGISTER_DRAWER.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        player.displayClientMessage(Component.translatable("dolci.register.total", Money.format(register.total())).withStyle(ChatFormatting.GOLD),
                true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> lines, TooltipFlag flag) {
        CompoundTag tag = BlockItemTag.get(stack);
        if (tag != null && tag.getLong("Total") > 0) {
            lines.add(Component.translatable("dolci.register.inside", Money.format(tag.getLong("Total"))).withStyle(ChatFormatting.GOLD));
        }
        lines.add(Component.translatable("block.dolci.cash_register.desc").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Reads the BlockEntityTag of an item. */
    public static final class BlockItemTag {
        public static @Nullable CompoundTag get(ItemStack stack) {
            CompoundTag tag = stack.getTag();
            return tag != null && tag.contains("BlockEntityTag") ? tag.getCompound("BlockEntityTag") : null;
        }
    }
}
