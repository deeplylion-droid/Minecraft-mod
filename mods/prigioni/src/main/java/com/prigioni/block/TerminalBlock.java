package com.prigioni.block;

import com.prigioni.prison.Prisons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The prison's terminal: upgrade, repair, the safe. Only the directors of its prison may use it. */
public class TerminalBlock extends FacingBlock {
    public TerminalBlock(BlockBehaviour.Properties properties) {
        super(properties, 3, 0, 3, 13, 1, 13, 5.5, 1, 6, 10.5, 9.5, 11, 1, 9.5, 1.5, 15, 13.75, 14.5);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            Prisons.openTerminal(sp, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && stack.getItem() instanceof com.prigioni.item.BanknoteItem) {
            com.prigioni.item.BanknoteItem.deposit(sp, stack);
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }
}
