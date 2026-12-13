package com.poliziotti.item;

import com.poliziotti.ModSounds;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * The melee things: the rolled newspaper (paper flies), the shock baton (sparks; a player hit by it is slowed
 * for a moment) and the crooks' bat. How much each wears down a crook is in {@code Gadgets.power}.
 */
public class CopWeaponItem extends Item {
    public enum Kind {
        NEWSPAPER, BATON, BAT
    }

    private final Kind kind;

    public CopWeaponItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        double x = target.getX();
        double y = target.getY() + target.getBbHeight() * 0.7;
        double z = target.getZ();
        switch (this.kind) {
            case NEWSPAPER -> {
                level.playSound(null, x, y, z, ModSounds.NEWSPAPER_HIT, SoundSource.PLAYERS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.25F);
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), x, y, z, 8, 0.25, 0.25, 0.25, 0.12);
            }
            case BATON -> {
                level.playSound(null, x, y, z, ModSounds.BATON_ZAP, SoundSource.PLAYERS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 18, 0.3, 0.4, 0.3, 0.25);
                if (target instanceof Player) {
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1));
                }
            }
            case BAT -> level.playSound(null, x, y, z, ModSounds.BAT_HIT, SoundSource.PLAYERS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        String id = switch (this.kind) {
            case NEWSPAPER -> "rolled_newspaper";
            case BATON -> "shock_baton";
            case BAT -> "baseball_bat";
        };
        out.accept(Component.translatable("item.poliziotti." + id + ".tip").withStyle(ChatFormatting.GRAY));
    }
}
