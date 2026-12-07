package com.natale;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/** The mod's damage types (data/natale/damage_type/*.json, all with "scaling": "never"). */
public final class ModDamage {
    private ModDamage() {
    }

    public static final ResourceKey<DamageType> SNOWBALL = key("snowball");
    public static final ResourceKey<DamageType> BAUBLE = key("bauble");
    public static final ResourceKey<DamageType> STAR = key("star");
    public static final ResourceKey<DamageType> FART = key("fart");
    public static final ResourceKey<DamageType> POOP = key("poop");
    public static final ResourceKey<DamageType> GIFT_BOMB = key("gift_bomb");
    public static final ResourceKey<DamageType> GALLOP = key("gallop");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Natale.id(name));
    }
}
