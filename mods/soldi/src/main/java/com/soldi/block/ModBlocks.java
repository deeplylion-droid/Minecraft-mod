package com.soldi.block;

import com.soldi.Soldi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.MapColor;

/** The counter. */
public final class ModBlocks {
    private ModBlocks() {
    }

    public static final Block COUNTER;
    public static final Item COUNTER_ITEM;

    static {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Soldi.id("banco"));
        COUNTER = Registry.register(BuiltInRegistries.BLOCK, key, new CounterBlock(BlockBehaviour.Properties.of().setId(key).mapColor(MapColor.WOOD)
                .strength(2.0F, 6.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava()
                .lightLevel(s -> s.getValue(CounterBlock.HALF) == DoubleBlockHalf.UPPER ? 10 : 0)));
        ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, Soldi.id("banco"));
        COUNTER_ITEM = Registry.register(BuiltInRegistries.ITEM, item, new BlockItem(COUNTER, new Item.Properties().setId(item).useBlockDescriptionPrefix()));
    }

    public static void init() {
    }
}
