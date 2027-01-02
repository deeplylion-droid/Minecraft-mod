package com.ascensore.client.mixin;

import com.ascensore.client.fx.Scare;
import com.ascensore.client.lift.ClientLift;
import com.ascensore.lift.LiftState;
import com.ascensore.world.Theme;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The light of the tower: a little less than usual, the same for everybody whatever the brightness option says, and it fails when it has to. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void ascensore$light(LightmapRenderState state, float partial, CallbackInfo ci) {
        if (!state.needsUpdate || !ClientLift.here()) {
            return;
        }
        Theme theme = Theme.of(ClientLift.state().theme());
        boolean hall = theme == Theme.HALL;
        float k = Scare.showing() ? Scare.light() : ClientLift.light(partial);
        float ambient = theme.ambient * k;
        if (ClientLift.state().dark() == LiftState.OUT && !Scare.showing()) {
            // the emergency light: red, and little of it
            state.ambientColor = new Vector3f(0.20F, 0.026F, 0.018F);
        } else {
            state.ambientColor = new Vector3f(ambient, ambient, ambient * 1.12F);
        }
        state.skyFactor = 0.0F;
        state.blockFactor *= k * (hall ? 1.1F : 1.0F);
        state.brightness = Math.min(0.55F, Math.max(0.25F, state.brightness));
    }
}
