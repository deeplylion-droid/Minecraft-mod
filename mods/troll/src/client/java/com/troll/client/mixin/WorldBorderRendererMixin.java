package com.troll.client.mixin;

import com.troll.client.arena.ArenaClient;
import net.minecraft.client.renderer.WorldBorderRenderer;
import net.minecraft.client.renderer.state.level.WorldBorderRenderState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In the arena the mod draws the walls: Minecraft's own stripes stay out of the picture. */
@Mixin(WorldBorderRenderer.class)
public abstract class WorldBorderRendererMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void troll$ownWalls(WorldBorder border, float partial, Vec3 camera, double distance, WorldBorderRenderState state, CallbackInfo ci) {
        if (ArenaClient.here() != null) {
            state.alpha = 0.0;
        }
    }
}
