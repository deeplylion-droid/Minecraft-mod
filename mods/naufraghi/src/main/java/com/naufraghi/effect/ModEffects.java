package com.naufraghi.effect;

import com.naufraghi.ModDamage;
import com.naufraghi.Naufraghi;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** Status effects of the mod. */
public final class ModEffects {
    private ModEffects() {
    }

    /** Bleeding (from the shark-tooth club): one point of damage every second and a bit, red drops. */
    public static final class Bleeding extends MobEffect {
        Bleeding() {
            super(MobEffectCategory.HARMFUL, 0x8a0a0a, new DustParticleOptions(0x8a0a0a, 1.0F));
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
            int every = Math.max(8, 25 >> amplification);
            return tickCount % every == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            mob.hurtServer(level, level.damageSources().source(ModDamage.BLEEDING), 1.0F);
            return true;
        }
    }

    public static final Holder<MobEffect> BLEEDING = Registry.<MobEffect, MobEffect>registerForHolder(BuiltInRegistries.MOB_EFFECT, Naufraghi.id("bleeding"), new Bleeding());

    public static void init() {
    }
}
