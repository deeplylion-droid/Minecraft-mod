package com.troll.client.mixin;

import com.troll.client.ClientState;
import com.troll.data.Status;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inverted controls turn the mouse round too (if the character file says so); in a lag it does nothing. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Shadow
    private double accumulatedDX;
    @Shadow
    private double accumulatedDY;

    @Inject(method = "turnPlayer", at = @At("HEAD"))
    private void troll$turn(double mousea, CallbackInfo ci) {
        if (ClientState.me() == null) {
            return;
        }
        Status s = ClientState.status();
        long now = ClientState.now();
        if (s.lagging(now)) {
            this.accumulatedDX = 0.0;
            this.accumulatedDY = 0.0;
        } else if (s.inverted(now) && ClientState.config.invertMouse()) {
            this.accumulatedDX = -this.accumulatedDX;
            this.accumulatedDY = -this.accumulatedDY;
        }
    }
}
