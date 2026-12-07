package com.natale.block;

import com.natale.Natale;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * The two Christmas ores. Candy (Caramella) takes the place of copper in the world generation
 * (data/minecraft/worldgen/feature/ore_copper_*.json point to it), so it is exactly as common and as deep as
 * copper was; stardust (Polvere di Stelle) is a new ore in every overworld biome, between y -40 and 64
 * (data/natale/worldgen, added in world.Spawns).
 */
public final class ModBlocks {
    private ModBlocks() {
    }

    public static final List<Item> BLOCK_ITEMS = new ArrayList<>();

    public static final Block CANDY_ORE = block("candy_ore", p -> new DropExperienceBlock(UniformInt.of(0, 2), p),
            BlockBehaviour.Properties.ofLegacyCopy(Blocks.COPPER_ORE));
    public static final Block DEEPSLATE_CANDY_ORE = block("deepslate_candy_ore", p -> new DropExperienceBlock(UniformInt.of(0, 2), p),
            BlockBehaviour.Properties.ofLegacyCopy(Blocks.DEEPSLATE_COPPER_ORE));
    public static final Block STARDUST_ORE = block("stardust_ore", p -> new DropExperienceBlock(UniformInt.of(2, 5), p),
            BlockBehaviour.Properties.ofLegacyCopy(Blocks.LAPIS_ORE).lightLevel(s -> 3));
    public static final Block DEEPSLATE_STARDUST_ORE = block("deepslate_stardust_ore", p -> new DropExperienceBlock(UniformInt.of(2, 5), p),
            BlockBehaviour.Properties.ofLegacyCopy(Blocks.DEEPSLATE_LAPIS_ORE).lightLevel(s -> 3));
    /** Nine candies: a red and white striped block to build with. */
    public static final Block CANDY_BLOCK = block("candy_block", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(1.5F, 3.0F).sound(SoundType.CALCITE));
    /** Nine stardusts: a glowing block. */
    public static final Block STARDUST_BLOCK = block("stardust_block", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(2.0F, 3.0F).sound(SoundType.AMETHYST).lightLevel(s -> 12));

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Natale.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Natale.id(name));
        BLOCK_ITEMS.add(Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix())));
        return block;
    }

    public static void init() {
    }
}
