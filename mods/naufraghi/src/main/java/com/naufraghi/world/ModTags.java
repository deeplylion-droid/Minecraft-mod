package com.naufraghi.world;

import com.naufraghi.Naufraghi;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

/** Tags of the mod. */
public final class ModTags {
    private ModTags() {
    }

    /** Biomes whose water is the sea (salty): oceans, beaches, the islands. */
    public static final TagKey<Biome> SALTY_WATER = TagKey.create(Registries.BIOME, Naufraghi.id("salty_water"));
    /** What mends the castaway's clothes: fibre and rags. */
    public static final TagKey<net.minecraft.world.item.Item> REPAIRS_CASTAWAY = TagKey.create(Registries.ITEM, Naufraghi.id("repairs_castaway"));
    /** What mends the shark-tooth club: shark teeth. */
    public static final TagKey<net.minecraft.world.item.Item> REPAIRS_CLUB = TagKey.create(Registries.ITEM, Naufraghi.id("repairs_club"));
}
