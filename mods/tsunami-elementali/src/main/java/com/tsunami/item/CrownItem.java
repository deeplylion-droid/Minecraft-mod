package com.tsunami.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The elemental crown, left by the void god: worn on the head it gives the strength of all five elements. */
public class CrownItem extends Item {
    public CrownItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        if (slot == EquipmentSlot.HEAD && owner instanceof LivingEntity l && l.tickCount % 40 == 0) {
            l.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false, true));
            l.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 0, true, false, true));
            l.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
            l.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
            l.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0, true, false, true));
        }
    }
}
