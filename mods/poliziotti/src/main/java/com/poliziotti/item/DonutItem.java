package com.poliziotti.item;

import com.poliziotti.ModDamage;
import com.poliziotti.ModParticles;
import com.poliziotti.ModSounds;
import com.poliziotti.role.Tier;
import com.poliziotti.util.Fx;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Donuts. The stale one (1 €): takes ages to chew, feeds little, and one bite in three costs half a heart (a
 * tooth). The golden one (1,000,000 €): gone in a second, full food, instant health, absorption and a run.
 */
public class DonutItem extends Item {
    private final Tier tier;

    public DonutItem(Properties properties, Tier tier) {
        super(properties);
        this.tier = tier;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (level instanceof ServerLevel server) {
            server.playSound(null, user.getX(), user.getY(), user.getZ(), ModSounds.DONUT_CRUNCH, SoundSource.PLAYERS, 1.0F,
                    this.tier.rich() ? 1.2F : 0.8F);
            if (this.tier.rich()) {
                user.addEffect(new MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, 0));
                user.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 1));
                user.addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 0));
                server.sendParticles(ModParticles.GOLD_SPARKLE, user.getX(), user.getY() + 1.0, user.getZ(), 24, 0.4, 0.6, 0.4, 0.02);
            } else if (server.getRandom().nextInt(3) == 0) {
                user.hurtServer(server, server.damageSources().source(ModDamage.TOOTH), 1.0F);
                Fx.say(user, "poliziotti.say.tooth", 3, 50, Fx.STYLE_SAY);
            }
        }
        return super.finishUsingItem(stack, level, user);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(this.tier.rich() ? "item.poliziotti.golden_donut.tip" : "item.poliziotti.stale_donut.tip")
                .withStyle(ChatFormatting.GRAY));
    }
}
