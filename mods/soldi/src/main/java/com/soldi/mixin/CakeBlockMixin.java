package com.soldi.mixin;

import com.soldi.economy.Expenses;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A slice of cake is food too. */
@Mixin(CakeBlock.class)
abstract class CakeBlockMixin {
    @Inject(method = "eat", at = @At("RETURN"))
    private static void soldi$slice(LevelAccessor level, BlockPos pos, BlockState state, Player player, CallbackInfoReturnable<InteractionResult> cir) {
        if (player instanceof ServerPlayer p && cir.getReturnValue().consumesAction()) {
            Expenses.ate(p, new ItemStack(Items.CAKE));
        }
    }
}
