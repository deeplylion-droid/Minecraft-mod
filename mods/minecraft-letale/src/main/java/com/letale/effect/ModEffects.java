package com.letale.effect;

import com.letale.Letale;
import com.letale.ModDamage;
import com.letale.ModParticles;
import com.letale.ModSounds;
import com.letale.util.Fx;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The wounds and illnesses, as status effects (so they show in the inventory with their icon and the
 * time left). Milk does not cure the wounds nor the zombie infection: only food poisoning and fever.
 */
public final class ModEffects {
    private ModEffects() {
    }

    /** Bitten by a zombie: after the minute it kills. A golden apple or the serum cures it. */
    public static final class Infection extends MobEffect {
        Infection() {
            super(MobEffectCategory.HARMFUL, 0x5E9C2F, new DustParticleOptions(0x4E8A28, 0.8F));
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int left, int amplification) {
            return left <= 1 || left % 20 == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            MobEffectInstance self = mob.getEffect(INFECTION);
            int left = self == null ? 0 : self.getDuration();
            if (left <= 1) {
                // turned: dead (vanilla removes the effect when this returns false)
                ModDamage.hurt(mob, ModDamage.INFECTION, Float.MAX_VALUE);
                return false;
            }
            if (left % 100 == 0 || (left < 300 && left % 40 == 0)) {
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), left < 400 ? ModSounds.INFECTED_GROAN : ModSounds.COUGH,
                        SoundSource.PLAYERS, 0.8F, 0.8F + level.getRandom().nextFloat() * 0.3F);
                Fx.send(level, Fx.COUGH, mob, left < 400 ? 1.0F : 0.0F);
            }
            if (left < 600 && !mob.hasEffect(MobEffects.HUNGER)) {
                mob.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 0, false, false, false));
            }
            if (left < 300) {
                mob.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false, false));
                mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, left < 140 ? 1 : 0, false, false, false));
            }
            return true;
        }
    }

    /** Splinters in the hand (one level per splinter): it stings now and then, the hand is clumsy. */
    public static final class Splinters extends MobEffect {
        Splinters() {
            super(MobEffectCategory.HARMFUL, 0xA87438);
            this.addAttributeModifier(Attributes.BLOCK_BREAK_SPEED, Letale.id("effect.splinters"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            this.addAttributeModifier(Attributes.ATTACK_SPEED, Letale.id("effect.splinters"), -0.1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int left, int amplification) {
            int every = Math.max(50, 200 / (amplification + 1));
            return left % every == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            if (level.getRandom().nextFloat() < 0.6F) {
                ModDamage.hurt(mob, ModDamage.SPLINTERS, 1.0F);
                level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), ModSounds.SPLINTER, SoundSource.PLAYERS, 0.6F, 1.2F);
            }
            return true;
        }
    }

    /** Bleeding: a point of damage every few seconds, red drops, and no healing until it stops (a bandage stops it). */
    public static final class Bleeding extends MobEffect {
        Bleeding() {
            super(MobEffectCategory.HARMFUL, 0x9E1010, new DustParticleOptions(0x8A0A0A, 1.0F));
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int left, int amplification) {
            int every = Math.max(15, 60 >> amplification);
            return left % every == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            ModDamage.hurt(mob, ModDamage.BLEEDING, 1.0F);
            // the drops are for who looks: born on your own body they would be red squares in front of your eyes
            for (net.minecraft.server.level.ServerPlayer viewer : level.players()) {
                if (viewer != mob) {
                    level.sendParticles(viewer, ModParticles.BLOOD, false, false, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 6,
                            0.2, 0.3, 0.2, 0.02);
                }
            }
            return true;
        }
    }

    /** Radiation sickness: damage, and at the higher levels nausea and weakness. */
    public static final class Radiation extends MobEffect {
        Radiation() {
            super(MobEffectCategory.HARMFUL, 0x7CFF3A, new DustParticleOptions(0x8CFF40, 0.7F));
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int left, int amplification) {
            int every = Math.max(20, 80 / (amplification + 1));
            return left % every == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            ModDamage.hurt(mob, ModDamage.RADIATION, 1.0F);
            if (amplification >= 2) {
                mob.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, false, false, false));
                mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0, false, false, false));
            }
            return true;
        }
    }

    /** A broken leg: half as fast, low jumps (a splint makes it heal sooner). */
    public static final class BrokenLeg extends MobEffect {
        BrokenLeg() {
            super(MobEffectCategory.HARMFUL, 0xD8C8A0);
            this.addAttributeModifier(Attributes.MOVEMENT_SPEED, Letale.id("effect.broken_leg"), -0.55, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            this.addAttributeModifier(Attributes.JUMP_STRENGTH, Letale.id("effect.broken_leg"), -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
    }

    /** The leg in a splint: still slow, but it heals in half a minute. */
    public static final class Splinted extends MobEffect {
        Splinted() {
            super(MobEffectCategory.NEUTRAL, 0xC8A060);
            this.addAttributeModifier(Attributes.MOVEMENT_SPEED, Letale.id("effect.splinted"), -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            this.addAttributeModifier(Attributes.JUMP_STRENGTH, Letale.id("effect.splinted"), -0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
    }

    /** Leeches on the body (one level per leech): they suck blood. A torch burns them off. */
    public static final class Leeches extends MobEffect {
        Leeches() {
            super(MobEffectCategory.HARMFUL, 0x3B2A1E);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int left, int amplification) {
            int every = Math.max(40, 200 / (amplification + 1));
            return left % every == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            ModDamage.hurt(mob, ModDamage.LEECHES, 1.0F);
            return true;
        }
    }

    /** Food poisoning: throwing up now and then (hunger goes down, the stomach turns). */
    public static final class FoodPoisoning extends MobEffect {
        FoodPoisoning() {
            super(MobEffectCategory.HARMFUL, 0x8DA03A);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int left, int amplification) {
            return left % 110 == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            if (mob instanceof ServerPlayer p) {
                p.getFoodData().setFoodLevel(Math.max(0, p.getFoodData().getFoodLevel() - 2 - amplification));
                p.getFoodData().setSaturation(0.0F);
            }
            ModDamage.hurt(mob, ModDamage.FOOD_POISONING, 1.0F);
            mob.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 90, 0, false, false, false));
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), ModSounds.VOMIT, SoundSource.PLAYERS, 0.9F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            Fx.send(level, Fx.VOMIT, mob, 1.0F);
            return true;
        }
    }

    /** Fever (dirty water in a wound, leeches): weak and slow, it hurts now and then. */
    public static final class Fever extends MobEffect {
        Fever() {
            super(MobEffectCategory.HARMFUL, 0xFF6A3A);
            this.addAttributeModifier(Attributes.MOVEMENT_SPEED, Letale.id("effect.fever"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            this.addAttributeModifier(Attributes.ATTACK_DAMAGE, Letale.id("effect.fever"), -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int left, int amplification) {
            return left % 160 == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
            ModDamage.hurt(mob, ModDamage.FEVER, 1.0F);
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), ModSounds.COUGH, SoundSource.PLAYERS, 0.7F, 1.0F);
            return true;
        }
    }

    /** The air round you is charged: a bolt is about to strike you (get under a roof!). */
    public static final class Electrified extends MobEffect {
        Electrified() {
            super(MobEffectCategory.HARMFUL, 0x58C8FF, new DustParticleOptions(0x9FE4FF, 0.6F));
        }
    }

    public static final Holder<MobEffect> INFECTION = register("infection", new Infection());
    public static final Holder<MobEffect> SPLINTERS = register("splinters", new Splinters());
    public static final Holder<MobEffect> BLEEDING = register("bleeding", new Bleeding());
    public static final Holder<MobEffect> RADIATION = register("radiation", new Radiation());
    public static final Holder<MobEffect> BROKEN_LEG = register("broken_leg", new BrokenLeg());
    public static final Holder<MobEffect> SPLINTED = register("splinted", new Splinted());
    public static final Holder<MobEffect> LEECHES = register("leeches", new Leeches());
    public static final Holder<MobEffect> FOOD_POISONING = register("food_poisoning", new FoodPoisoning());
    public static final Holder<MobEffect> FEVER = register("fever", new Fever());
    public static final Holder<MobEffect> ELECTRIFIED = register("electrified", new Electrified());

    private static Holder<MobEffect> register(String name, MobEffect effect) {
        return Registry.<MobEffect, MobEffect>registerForHolder(BuiltInRegistries.MOB_EFFECT, Letale.id(name), effect);
    }

    /** The effects milk does not take away. */
    public static List<MobEffectInstance> stubborn(LivingEntity entity) {
        List<MobEffectInstance> list = new ArrayList<>();
        for (Holder<MobEffect> e : List.of(INFECTION, SPLINTERS, BLEEDING, RADIATION, BROKEN_LEG, SPLINTED, LEECHES, ELECTRIFIED)) {
            MobEffectInstance inst = entity.getEffect(e);
            if (inst != null) {
                list.add(new MobEffectInstance(inst));
            }
        }
        return list;
    }

    /** Adds {@code n} levels to a counted effect (splinters, leeches), up to {@code most}, and sets its time. */
    public static void stack(LivingEntity entity, Holder<MobEffect> effect, int n, int most, int ticks) {
        MobEffectInstance old = entity.getEffect(effect);
        int level = old == null ? n - 1 : Math.min(most - 1, old.getAmplifier() + n);
        int time = old == null ? ticks : Math.max(old.getDuration(), ticks);
        entity.removeEffect(effect);
        entity.addEffect(quiet(effect, time, level));
    }

    /**
     * An effect without the swirling particles: near the camera, in first person, they become big squares
     * in front of the eyes. What the others see of the wounds is drawn by the client (Ambience, the layers);
     * the icon stays.
     */
    public static MobEffectInstance quiet(Holder<MobEffect> effect, int ticks, int amplifier) {
        return new MobEffectInstance(effect, ticks, amplifier, false, false, true);
    }

    /** How many of a counted effect (0 = none). */
    public static int count(LivingEntity entity, Holder<MobEffect> effect) {
        MobEffectInstance inst = entity.getEffect(effect);
        return inst == null ? 0 : inst.getAmplifier() + 1;
    }

    public static void init() {
    }
}
