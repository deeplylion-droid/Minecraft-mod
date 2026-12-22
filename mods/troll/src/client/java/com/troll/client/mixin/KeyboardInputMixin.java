package com.troll.client.mixin;

import com.troll.client.ClientState;
import com.troll.data.Status;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inverted controls: forward is back, left is right, jump crouches and crouch jumps. Lag: nothing answers. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
    @Inject(method = "tick", at = @At("TAIL"))
    private void troll$input(CallbackInfo ci) {
        if (ClientState.me() == null) {
            return;
        }
        Status s = ClientState.status();
        long now = ClientState.now();
        if (s.lagging(now)) {
            this.moveVector = Vec2.ZERO;
            this.keyPresses = Input.EMPTY;
            return;
        }
        if (s.inverted(now)) {
            Input k = this.keyPresses;
            this.keyPresses = new Input(k.backward(), k.forward(), k.right(), k.left(), k.shift(), k.jump(), k.sprint());
            this.moveVector = new Vec2(-this.moveVector.x, -this.moveVector.y);
        }
    }
}
