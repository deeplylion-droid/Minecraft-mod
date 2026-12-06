package com.limiti.client.mixin;

import com.limiti.client.Fx;
import com.limiti.client.Me;
import com.limiti.client.Pings;
import com.limiti.limit.Limit;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    /** Blind: what made a sound shows its outline through the darkness. Everybody: a creature pointed at glows. */
    @Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
    private void limiti$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            return;
        }
        if (Me.has(Limit.BLIND) ? Fx.echoing(entity) : Pings.pinged(entity)) {
            cir.setReturnValue(true);
        }
    }
}
