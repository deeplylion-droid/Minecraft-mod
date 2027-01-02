package com.ascensore.client.mixin;

import com.ascensore.client.fx.Scare;
import com.ascensore.client.lift.ClientLift;
import com.ascensore.world.Theme;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The far end of every corridor is black: whoever comes from there comes out of nothing. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void ascensore$dark(Camera camera, int renderDistance, DeltaTracker delta, float darken, ClientLevel level, CallbackInfoReturnable<FogData> cir) {
        if (!ClientLift.here()) {
            return;
        }
        boolean clear = Scare.away() || Theme.of(ClientLift.state().theme()) == Theme.HALL;
        float start = clear ? 90.0F : 15.0F;
        float end = clear ? 140.0F : 48.0F;
        FogData fog = cir.getReturnValue();
        fog.environmentalStart = start;
        fog.environmentalEnd = end;
        fog.renderDistanceStart = start;
        fog.renderDistanceEnd = end;
        fog.skyEnd = end;
        fog.cloudEnd = end;
        fog.color.set(0.0F, 0.0F, 0.0F, 1.0F);
    }
}
