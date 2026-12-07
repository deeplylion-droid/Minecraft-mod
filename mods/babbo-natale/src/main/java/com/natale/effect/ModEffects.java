package com.natale.effect;

import com.natale.Natale;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Gelo (the Giant Reindeer's blizzard: you freeze like in powder snow, slower and slower) and Calore (hot
 * chocolate: the cold cannot get you).
 */
public final class ModEffects {
    private ModEffects() {
    }

    /** Frost: freezes a little more every tick (the vanilla frozen screen, damage when fully frozen), slower. */
    public static final Holder<MobEffect> FROST = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Natale.id("frost"),
            new Frost().addAttributeModifier(Attributes.MOVEMENT_SPEED, Natale.id("frost"), -0.12, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Warmth: frost and freezing do nothing. */
    public static final Holder<MobEffect> WARMTH = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Natale.id("warmth"),
            new Plain(MobEffectCategory.BENEFICIAL, 0xFF8A3D));

    public static void init() {
    }

    private static final class Frost extends MobEffect {
        Frost() {
            super(MobEffectCategory.HARMFUL, 0xBFE9FF, ParticleTypes.SNOWFLAKE);
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplifier) {
            if (mob.hasEffect(WARMTH)) {
                mob.setTicksFrozen(Math.max(0, mob.getTicksFrozen() - 4));
                return true;
            }
            // +3 a tick beats the -2 a tick vanilla thaws by; capped a little past "fully frozen"
            int target = Math.min(mob.getTicksRequiredToFreeze() + 40, mob.getTicksFrozen() + 3 + amplifier);
            mob.setTicksFrozen(target);
            return true;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int tickCount, int amplifier) {
            return true;
        }
    }

    private static final class Plain extends MobEffect {
        Plain(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
