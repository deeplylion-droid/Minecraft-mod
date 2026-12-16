package com.disabilities.client.mixin;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import com.disabilities.client.ClientHooks;
import com.disabilities.client.Fx;
import com.disabilities.client.Me;
import com.disabilities.condition.Condition;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void disabilities$attack(CallbackInfoReturnable<Boolean> cir) {
        if (ClientHooks.handsBlocked(false)) {
            cir.setReturnValue(false);
            return;
        }
        // strabismus: one hit in four goes to the wrong image
        Minecraft mc = (Minecraft) (Object) this;
        if (Me.has(Condition.STRABISMUS) && mc.hitResult instanceof EntityHitResult && mc.player != null && !mc.player.isHandsBusy()
                && mc.player.getRandom().nextFloat() < 0.25F) {
            mc.player.resetAttackStrengthTicker();
            mc.player.swing(InteractionHand.MAIN_HAND, mc.player.getMainHandItem().getAttackAnimation(), false);
            mc.player.connection.send(ServerboundPunchPacket.INSTANCE);
            mc.player.playSound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.8F, 1.2F);
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void disabilities$mine(boolean down, CallbackInfo ci) {
        if (down && ClientHooks.handsBlocked(false)) {
            ci.cancel();
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void disabilities$use(CallbackInfo ci) {
        if (ClientHooks.handsBlocked(true)) {
            ci.cancel();
        }
    }

    /** Blind: what made a sound shows as an outline, through the darkness. */
    @Inject(method = "shouldEntityAppearGlowing", at = @At("RETURN"), cancellable = true)
    private void disabilities$echo(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && Fx.echoing(entity) && Me.has(Condition.BLIND)) {
            cir.setReturnValue(true);
        }
    }
}
