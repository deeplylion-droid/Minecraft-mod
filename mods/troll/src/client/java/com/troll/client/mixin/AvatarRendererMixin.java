package com.troll.client.mixin;

import com.troll.client.creature.CreatureVisual;
import com.troll.client.render.TrollVisual;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void troll$extract(Avatar entity, AvatarRenderState state, float partial, CallbackInfo ci) {
        TrollVisual.extract(entity, state, partial);
        CreatureVisual.extract(entity, state, partial);
    }
}
