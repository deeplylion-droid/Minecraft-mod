package com.natale.item;

import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * The nutcracker: a heavy wooden hammer (9 damage, slow). A critical hit (jumping and hitting while
 * falling) is a "low blow": the victim is stunned and sick for a few seconds.
 */
public class NutcrackerItem extends Item {
    public NutcrackerItem(Properties properties) {
        super(properties);
    }

    /** Vanilla's rule for a critical hit, checked when the blow lands. */
    public static boolean critical(LivingEntity attacker) {
        return attacker.fallDistance > 0.0 && !attacker.onGround() && !attacker.onClimbable() && !attacker.isInWater() && !attacker.isPassenger()
                && !attacker.hasEffect(MobEffects.BLINDNESS);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        if (critical(attacker)) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3), attacker);
            target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0), attacker);
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), attacker);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.NUT_CRIT, SoundSource.PLAYERS, 1.2F, 1.0F);
            Fx.send(level, Fx.NUT_CRIT, target, attacker, target.position(), 0.0F, 64.0);
            if (target instanceof ServerPlayer victim) {
                victim.sendOverlayMessage(Component.translatable("natale.nutcracker.victim").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                Fx.to(victim, Fx.SHAKE, 1.0F);
            }
            if (attacker instanceof ServerPlayer p) {
                p.sendOverlayMessage(Component.translatable("natale.nutcracker.hit").withStyle(ChatFormatting.GOLD));
            }
        } else {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.NUT_CRACK, SoundSource.PLAYERS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("natale.nutcracker.tip").withStyle(ChatFormatting.GRAY));
    }
}
