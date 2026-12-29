package com.disabilities.mixin;

import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.server.Chooser;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Runs on both sides (the conditions are synced), so prediction and server agree. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    /** Wheelchair: no ladders, vines or scaffolding. */
    @Inject(method = "onClimbable", at = @At("RETURN"), cancellable = true)
    private void disabilities$noClimbing(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && ModData.has((Player) (Object) this, Condition.WHEELCHAIR)) {
            cir.setReturnValue(false);
        }
    }

    /** Narcolepsy: lying on the ground while asleep. Diabetes: fainted. */
    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void disabilities$asleep(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if ((ModData.asleep(self) || ModData.fainted(self)) && !self.isPassenger() && !self.isSpectator()) {
            self.setPose(Pose.SLEEPING);
            ci.cancel();
        }
    }

    /**
     * Lying on the ground (asleep or fainted) a player is a tiny square at the feet: a wider pick box there
     * (under the name tag) so a friend can click them to wake or feed them. Not in a bed.
     */
    public float getPickRadius() {
        Player self = (Player) (Object) this;
        return self.getPose() == Pose.SLEEPING && !self.isSleeping() ? 0.6F : 0.0F;
    }

    /** Badges after the name: in chat, above the head, in death messages. */
    /** Every disability at once (1.3.0): so many deaths, and nobody leaves canes and inhalers all over the place. */
    @Inject(method = "dropEquipment", at = @At("HEAD"))
    private void disabilities$keepAids(net.minecraft.server.level.ServerLevel level, CallbackInfo ci) {
        if ((Object) this instanceof net.minecraft.server.level.ServerPlayer player && com.disabilities.server.AllAtOnce.in(player)) {
            com.disabilities.server.Chooser.takeAids(player, ModData.picks(player).mask());
        }
    }

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void disabilities$badges(CallbackInfoReturnable<Component> cir) {
        Picks picks = ModData.picks((Player) (Object) this);
        if (picks.isEmpty()) {
            return;
        }
        com.disabilities.condition.AllHand hand = ModData.hand((Player) (Object) this);
        if (hand.in()) {
            // every one of them (1.3.0): in a line of text only how many, the icons are over the head
            cir.setReturnValue(cir.getReturnValue().copy().append(Component.literal(" \u00d7" + hand.left()).withStyle(net.minecraft.ChatFormatting.GOLD)));
            return;
        }
        StringBuilder glyphs = new StringBuilder();
        for (Condition c : picks.list()) {
            glyphs.append(c.glyph());
        }
        cir.setReturnValue(cir.getReturnValue().copy().append(Component.literal(" ")).append(Chooser.badge(glyphs.toString())));
    }

    /** Obesity: twice as hungry. Gigantism: a big body needs half as much again. */
    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float disabilities$hungry(float amount) {
        Player player = (Player) (Object) this;
        if (ModData.has(player, Condition.OBESITY)) {
            amount *= 2.0F;
        }
        if (ModData.has(player, Condition.GIGANTISM)) {
            amount *= 1.5F;
        }
        return amount;
    }
}
