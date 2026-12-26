package com.ondate.client.mixin;

import com.ondate.client.abyss.AbyssClient;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRendering;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same as FluidRendererMixin for Sodium, which draws every fluid through here. */
@Mixin(value = FluidRendering.class, remap = false)
public abstract class FluidRenderingMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private static void ondate$clear(FluidRenderer renderer, FluidRenderHandler handler, BlockAndTintGetter level, BlockPos pos, FluidRenderer.Output output, BlockState blockState,
                                     FluidState fluidState, FluidRendering.DefaultRenderer defaultRenderer, CallbackInfo ci) {
        if (AbyssClient.hidden(level, pos, fluidState)) {
            ci.cancel();
        }
    }
}
