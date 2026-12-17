package com.tsunami;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/** Damage types of the mod (data/tsunami/damage_type, all with "scaling": "never"). */
public final class ModDamage {
    private ModDamage() {
    }

    /** Hit by the wall of the tsunami. */
    public static final ResourceKey<DamageType> WAVE = key("wave");
    /** Drowned in the water flood. */
    public static final ResourceKey<DamageType> DROWNED = key("drowned");
    /** Burnt in the lava flood. */
    public static final ResourceKey<DamageType> MOLTEN = key("molten");
    /** Dissolved in the acid flood or a puddle. */
    public static final ResourceKey<DamageType> ACID = key("acid");
    /** Crushed by the roots of the nature flood. */
    public static final ResourceKey<DamageType> ROOTS = key("roots");
    /** Swallowed by the void flood. */
    public static final ResourceKey<DamageType> VOID = key("void");
    /** Embers under the feet. */
    public static final ResourceKey<DamageType> EMBERS = key("embers");
    /** A power of the gauntlet (with the player who cast it). */
    public static final ResourceKey<DamageType> POWER = key("power");
    /** A blow of an elemental monster or boss. */
    public static final ResourceKey<DamageType> ELEMENTAL = key("elemental");
    /** A blow of the elements whose creature is gone (a zone or bolt left without its owner). */
    public static final ResourceKey<DamageType> FURY = key("fury");
    /** A turret of the bunker. */
    public static final ResourceKey<DamageType> TURRET = key("turret");
    /** Struck in the storm flood. */
    public static final ResourceKey<DamageType> STORM = key("storm");
    /** Buried in the sand flood or swallowed by the quicksand. */
    public static final ResourceKey<DamageType> SAND = key("sand");
    /** Turned to gold (the gold flood, a statue that shatters). */
    public static final ResourceKey<DamageType> GOLD = key("gold");
    /** Deleted by the glitch. */
    public static final ResourceKey<DamageType> GLITCH = key("glitch");
    /** The storm spear (thrown or its lightning, with the player who threw it). */
    public static final ResourceKey<DamageType> SPEAR = key("spear");
    /** The gold cannon's coins (with the player who fired). */
    public static final ResourceKey<DamageType> CANNON = key("cannon");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Tsunami.id(name));
    }
}
