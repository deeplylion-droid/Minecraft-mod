package com.ondate.mixin;

import com.ondate.abyss.Abyss;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In the abyss the water does not flow by itself: what comes into the house, and how fast, is decided by {@code Hull}. */
@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
    @Inject(method = "tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V",
            at = @At("HEAD"), cancellable = true)
    private void ondate$stillInTheAbyss(ServerLevel level, BlockPos pos, BlockState block, FluidState fluid, CallbackInfo ci) {
        if (level.dimension() == Abyss.DIMENSION) {
            ci.cancel();
        }
    }
}
