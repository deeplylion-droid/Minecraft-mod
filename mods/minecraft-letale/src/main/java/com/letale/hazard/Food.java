package com.letale.hazard;

import com.letale.effect.ModEffects;
import com.letale.server.ModRules;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * What you eat and drink: raw meat and rotten flesh can poison you (throwing up), a bottle of water from
 * a river can carry dysentery. A golden apple stops the zombie infection, a golden carrot slows it.
 */
public final class Food {
    private Food() {
    }

    public static final Map<Item, Float> RAW = Map.of(
            Items.ROTTEN_FLESH, 0.8F,
            Items.CHICKEN, 0.6F,
            Items.BEEF, 0.3F,
            Items.PORKCHOP, 0.3F,
            Items.MUTTON, 0.3F,
            Items.RABBIT, 0.4F,
            Items.COD, 0.3F,
            Items.SALMON, 0.3F,
            Items.SPIDER_EYE, 0.5F);
    public static final float DIRTY_WATER = 0.2F;
    public static final int POISON_TICKS = 600;
    public static final int WATER_TICKS = 400;
    public static final int CARROT_TICKS = 600;

    public static void init() {
    }

    /** Called when {@code user} finishes eating or drinking {@code stack} (before it is used up). */
    public static void eaten(ServerLevel level, LivingEntity user, ItemStack stack) {
        if (!(user instanceof ServerPlayer p) || !ModRules.on(level.getServer(), ModRules.HAZARDS)) {
            return;
        }
        if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            if (p.hasEffect(ModEffects.INFECTION)) {
                p.removeEffect(ModEffects.INFECTION);
                p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("letale.infection.cured").withStyle(net.minecraft.ChatFormatting.GREEN));
            }
            return;
        }
        if (stack.is(Items.GOLDEN_CARROT)) {
            MobEffectInstance inf = p.getEffect(ModEffects.INFECTION);
            if (inf != null) {
                p.removeEffect(ModEffects.INFECTION);
                p.addEffect(ModEffects.quiet(ModEffects.INFECTION, inf.getDuration() + CARROT_TICKS, inf.getAmplifier()));
                p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("letale.infection.slowed").withStyle(net.minecraft.ChatFormatting.YELLOW));
            }
            return;
        }
        if (!Hazards.exposed(p)) {
            return;
        }
        Float raw = RAW.get(stack.getItem());
        if (raw != null && level.getRandom().nextFloat() < raw) {
            poison(p, POISON_TICKS, "letale.food.poisoned");
            return;
        }
        if (stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)
                && level.getRandom().nextFloat() < DIRTY_WATER) {
            poison(p, WATER_TICKS, "letale.food.dirty_water");
        }
    }

    public static void poison(ServerPlayer p, int ticks, String key) {
        MobEffectInstance old = p.getEffect(ModEffects.FOOD_POISONING);
        p.addEffect(ModEffects.quiet(ModEffects.FOOD_POISONING, Math.max(ticks, old == null ? 0 : old.getDuration()), 0));
        Hazards.warn(p, key);
    }
}
