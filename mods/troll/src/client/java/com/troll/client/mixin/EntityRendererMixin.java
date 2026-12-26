package com.troll.client.mixin;

import com.troll.client.ClientState;
import com.troll.client.Targeting;
import com.troll.creature.CreatureBody;
import com.troll.data.ModData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The invisible king is really invisible (armour, item, name and all), except for himself and for
 * whoever has the antivirus, who sees him outlined in red and his fake copies in green. On the king's
 * own screen the player he is aiming at has an outline in his colour.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void troll$hidden(Entity entity, Frustum culler, double camX, double camY, double camZ, float partial, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof Player p && entity != Minecraft.getInstance().player && ModData.king(p).invisible(p.level().getGameTime())
                && !ClientState.amImmune()) {
            cir.setReturnValue(false);
        }
    }

    /** The creature is longer than its hitbox: its tail must not vanish at the edge of the picture. */
    @Inject(method = "getBoundingBoxForCulling", at = @At("RETURN"), cancellable = true)
    private void troll$longer(Entity entity, float partial, CallbackInfoReturnable<AABB> cir) {
        if (CreatureBody.is(entity)) {
            cir.setReturnValue(cir.getReturnValue().inflate(CreatureBody.stage(entity).length() * 0.6));
        }
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V",
            at = @At("TAIL"))
    private void troll$outline(Entity entity, EntityRenderState state, float partial, CallbackInfo ci) {
        if (entity instanceof Player p && p != Minecraft.getInstance().player) {
            if (ClientState.amKing() && Targeting.isTarget(p.getId())) {
                state.outlineColor = ClientState.color();
                return;
            }
            if (ModData.king(p).invisible(p.level().getGameTime()) && ClientState.amImmune()) {
                state.outlineColor = 0xFFFF3040;
            }
        } else if (entity.hasAttached(ModData.DECOY) && ClientState.amImmune()) {
            state.outlineColor = 0xFF60FF90;
        }
    }
}
