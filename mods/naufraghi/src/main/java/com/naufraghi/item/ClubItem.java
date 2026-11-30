package com.naufraghi.item;

import com.naufraghi.effect.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The shark-tooth club: heavy, slow, and the teeth make the target bleed (sharks smell it). */
public class ClubItem extends Item {
    /** Ticks of bleeding after a blow. */
    public static final int BLEED_TICKS = 100;

    public ClubItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.postHurtEnemy(stack, target, attacker);
        if (com.naufraghi.entity.Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[club] hit {}", target);
        }
        target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, BLEED_TICKS, 0), attacker);
    }
}
