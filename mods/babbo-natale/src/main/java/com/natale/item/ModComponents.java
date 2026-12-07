package com.natale.item;

import com.mojang.serialization.Codec;
import com.natale.Natale;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

/** Numbers stored on the mod's items. */
public final class ModComponents {
    private ModComponents() {
    }

    /** Gifts ready in Santa's sack. */
    public static final DataComponentType<Integer> CHARGES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Natale.id("charges"),
            DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** The snowball gun's heat (shots fired since it last cooled down). */
    public static final DataComponentType<Integer> HEAT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Natale.id("heat"),
            DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static void init() {
    }
}
