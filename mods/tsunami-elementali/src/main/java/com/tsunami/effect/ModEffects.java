package com.tsunami.effect;

import com.tsunami.Tsunami;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The effects of the version 1.1 elements: the gilding of the gold (every level slows you, at the fifth you are a
 * statue), the golden statue (you cannot move, jump, dig or hit, and the blows hurt more) and the glitch's lag
 * (frozen in place while the screen stutters). They have their icon in the inventory and the time left.
 */
public final class ModEffects {
    private ModEffects() {
    }

    /** Gold on the skin: each level 12% slower. {@link com.tsunami.power.Gild} turns the fifth level into a statue. */
    public static final class Gilding extends MobEffect {
        Gilding() {
            super(MobEffectCategory.HARMFUL, 0xFFC93A, new DustParticleOptions(0xFFD54A, 0.7F));
            this.addAttributeModifier(Attributes.MOVEMENT_SPEED, Tsunami.id("effect.gilding"), -0.12, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
    }

    /** A statue of gold, or frozen by the lag: no step, no jump, no digging, no blow. */
    public static final class Frozen extends MobEffect {
        Frozen(int colour, String name) {
            super(MobEffectCategory.HARMFUL, colour);
            this.addAttributeModifier(Attributes.MOVEMENT_SPEED, Tsunami.id("effect." + name), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            this.addAttributeModifier(Attributes.JUMP_STRENGTH, Tsunami.id("effect." + name), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            this.addAttributeModifier(Attributes.BLOCK_BREAK_SPEED, Tsunami.id("effect." + name), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            this.addAttributeModifier(Attributes.ATTACK_SPEED, Tsunami.id("effect." + name), -0.9, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            this.addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, Tsunami.id("effect." + name), 1.0, AttributeModifier.Operation.ADD_VALUE);
        }
    }

    public static final Holder<MobEffect> DORATURA = register("doratura", new Gilding());
    public static final Holder<MobEffect> STATUA = register("statua", new Frozen(0xE8B020, "statua"));
    public static final Holder<MobEffect> LAG = register("lag", new Frozen(0xFF2BD6, "lag"));

    private static Holder<MobEffect> register(String name, MobEffect effect) {
        return Registry.<MobEffect, MobEffect>registerForHolder(BuiltInRegistries.MOB_EFFECT, Tsunami.id(name), effect);
    }

    public static void init() {
    }
}
