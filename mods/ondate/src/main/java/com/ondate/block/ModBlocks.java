package com.ondate.block;

import com.ondate.Ondate;
import com.ondate.item.ModItems;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** The repair foam: what the sealant gun leaves in a hole. It holds, but it cracks as easily as glass. */
public final class ModBlocks {
    private ModBlocks() {
    }

    public static final Block SCHIUMA = register("schiuma", BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6F).sound(SoundType.WOOL));

    private static Block register(String name, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Ondate.id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, new Block(properties.setId(key)));
    }

    public static void init() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Ondate.id("schiuma"));
        ModItems.SCHIUMA = Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(SCHIUMA, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
    }
}
