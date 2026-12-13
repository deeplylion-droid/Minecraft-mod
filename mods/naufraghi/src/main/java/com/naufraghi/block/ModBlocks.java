package com.naufraghi.block;

import com.naufraghi.Naufraghi;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class ModBlocks {
    private ModBlocks() {
    }

    /** Blocks that have an item of their own, in creative-tab order. */
    public static final List<Item> BLOCK_ITEMS = new ArrayList<>();

    // ------------------------------------------------------------------ coconut palm wood
    public static final Block PALM_LOG = block("palm_log", RotatedPillarBlock::new,
            Blocks.logProperties(MapColor.TERRACOTTA_WHITE, MapColor.COLOR_BROWN, SoundType.WOOD), true);
    public static final Block PALM_WOOD = block("palm_wood", RotatedPillarBlock::new,
            Blocks.logProperties(MapColor.COLOR_BROWN, MapColor.COLOR_BROWN, SoundType.WOOD), true);
    public static final Block STRIPPED_PALM_LOG = block("stripped_palm_log", RotatedPillarBlock::new,
            Blocks.logProperties(MapColor.TERRACOTTA_WHITE, MapColor.TERRACOTTA_WHITE, SoundType.WOOD), true);
    public static final Block STRIPPED_PALM_WOOD = block("stripped_palm_wood", RotatedPillarBlock::new,
            Blocks.logProperties(MapColor.TERRACOTTA_WHITE, MapColor.TERRACOTTA_WHITE, SoundType.WOOD), true);
    public static final Block PALM_PLANKS = block("palm_planks", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F)
                    .sound(SoundType.WOOD).ignitedByLava(), true);
    public static final Block PALM_STAIRS = block("palm_stairs", p -> new StairBlock(PALM_PLANKS.defaultBlockState(), p),
            BlockBehaviour.Properties.ofLegacyCopy(PALM_PLANKS), true);
    public static final Block PALM_SLAB = block("palm_slab", SlabBlock::new, BlockBehaviour.Properties.ofLegacyCopy(PALM_PLANKS), true);
    public static final Block PALM_FENCE = block("palm_fence", FenceBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F)
                    .ignitedByLava().sound(SoundType.WOOD), true);
    public static final Block PALM_FENCE_GATE = block("palm_fence_gate", p -> new FenceGateBlock(WoodType.JUNGLE, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F, 3.0F).ignitedByLava(), true);
    public static final Block PALM_DOOR = block("palm_door", p -> new DoorBlock(BlockSetType.JUNGLE, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASS).strength(3.0F).noOcclusion()
                    .ignitedByLava().pushReaction(PushReaction.POPPED), true);
    public static final Block PALM_TRAPDOOR = block("palm_trapdoor", p -> new TrapDoorBlock(BlockSetType.JUNGLE, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASS).strength(3.0F).noOcclusion()
                    .isValidSpawn(Blocks::never).ignitedByLava(), true);
    public static final Block PALM_LEAVES = block("palm_leaves", PalmLeavesBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.2F).randomTicks().sound(SoundType.GRASS).noOcclusion()
                    .isValidSpawn(Blocks::never).isSuffocating(Blocks::never).ignitedByLava()
                    .pushReaction(PushReaction.POPPED).isRedstoneConductor(Blocks::never), true);

    // ------------------------------------------------------------------ coconuts
    public static final Block HANGING_COCONUT = block("hanging_coconut", HangingCoconutBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.6F).sound(SoundType.WOOD).noOcclusion().randomTicks()
                    .pushReaction(PushReaction.POPPED), false);
    /** The coconut item places this: a whole coconut on the ground. */
    public static final Block COCONUT = block("coconut", CoconutBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.4F).sound(SoundType.WOOD).noOcclusion().randomTicks()
                    .pushReaction(PushReaction.POPPED), true);

    // ------------------------------------------------------------------ beach
    public static final Block BEACH_GRASS = block("beach_grass", BeachGrassBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).replaceable().noCollision().instabreak().sound(SoundType.GRASS)
                    .offsetType(BlockBehaviour.OffsetType.XZ).ignitedByLava().pushReaction(PushReaction.POPPED), true);
    public static final Block SEASHELL = block("seashell", BeachDecorationBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instabreak().sound(SoundType.CORAL_BLOCK).noOcclusion()
                    .pushReaction(PushReaction.POPPED), true);
    public static final Block PEBBLES = block("pebble", BeachDecorationBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instabreak().sound(SoundType.STONE).noOcclusion()
                    .pushReaction(PushReaction.POPPED), true);
    public static final Block DRIFTWOOD = block("driftwood", RotatedPillarBlock::new,
            Blocks.logProperties(MapColor.TERRACOTTA_LIGHT_GRAY, MapColor.TERRACOTTA_LIGHT_GRAY, SoundType.WOOD), true);
    public static final Block THATCH = block("thatch", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).instrument(NoteBlockInstrument.BANJO).strength(0.5F).sound(SoundType.GRASS)
                    .ignitedByLava(), true);
    public static final Block THATCH_STAIRS = block("thatch_stairs", p -> new StairBlock(THATCH.defaultBlockState(), p),
            BlockBehaviour.Properties.ofLegacyCopy(THATCH), true);
    public static final Block THATCH_SLAB = block("thatch_slab", SlabBlock::new, BlockBehaviour.Properties.ofLegacyCopy(THATCH), true);

    /** Aloe vera on the beaches: its leaves soothe sunburn. */
    public static final Block ALOE = block("aloe", AloeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision().instabreak().sound(SoundType.GRASS).randomTicks()
                    .offsetType(BlockBehaviour.OffsetType.XZ).ignitedByLava().pushReaction(PushReaction.POPPED), true);

    /** A jellyfish in a bottle: a soft light (placed on the ground, on a table, on the raft). */
    public static final Block JELLYFISH_LANTERN = block("jellyfish_lantern", JellyfishLanternBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).strength(0.3F).sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 12)
                    .pushReaction(PushReaction.POPPED), true);

    /** A tall bamboo torch with a coconut-shell bowl of embers: light for the camp. */
    public static final Block TIKI_TORCH = block("tiki_torch", TikiTorchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).noCollision().instabreak().sound(SoundType.BAMBOO).lightLevel(s -> 15)
                    .pushReaction(PushReaction.POPPED), true);

    /** The collection shells (fifteen kinds in one block; their items are in ModItems.SHELLS). */
    public static final Block SHELL = block("shell", com.naufraghi.shell.ShellBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).instabreak().sound(SoundType.CORAL_BLOCK).noOcclusion()
                    .lightLevel(s -> s.getValue(com.naufraghi.shell.ShellBlock.KIND) == com.naufraghi.shell.ShellKind.GHOST.ordinal() ? 7 : 0)
                    .pushReaction(PushReaction.POPPED), false);

    /** A banana plant: a shoot that grows into a tall plant and bears a bunch again and again. */
    public static final Block BANANA_PLANT = block("banana_plant", BananaPlantBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision().strength(0.3F).sound(SoundType.GRASS).randomTicks()
                    .ignitedByLava().pushReaction(PushReaction.POPPED), false);
    /** A banana peel on the ground: who walks on it slips. */
    public static final Block BANANA_PEEL = block("banana_peel", BananaPeelBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).noCollision().instabreak().sound(SoundType.SLIME_BLOCK)
                    .pushReaction(PushReaction.POPPED), false);
    /** A sea urchin in the shallows: do not step on it barefoot. */
    public static final Block SEA_URCHIN = block("sea_urchin", SeaUrchinBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).noCollision().instabreak().sound(SoundType.CORAL_BLOCK)
                    .pushReaction(PushReaction.POPPED), false);

    // ------------------------------------------------------------------ the wreck and the three islands
    /** A hole in the wreck's plating below the waterline (waterlogged): seal it with a hull patch. */
    public static final Block HULL_BREACH = block("hull_breach", HullBreachBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                    .sound(SoundType.COPPER).pushReaction(PushReaction.IMMOVEABLE), false);
    /** The breach once patched: tarred planks riveted over the hole. */
    public static final Block HULL_PATCH_BLOCK = block("hull_patch_block", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(-1.0F, 3600000.0F).noLootTable()
                    .sound(SoundType.WOOD).pushReaction(PushReaction.IMMOVEABLE), false);
    /** Natural tar in the mangrove swamp: scoop it with a coconut shell or a bottle. */
    public static final Block TAR_PIT = block("tar_pit", TarPitBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F).noLootTable()
                    .sound(SoundType.MUD).speedFactor(0.4F).jumpFactor(0.6F).randomTicks().pushReaction(PushReaction.IMMOVEABLE), true);
    /** Sulfur crusted on the volcano's rock: mine it with a pickaxe. */
    public static final Block SULFUR_CRUST = block("sulfur_crust", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(1.2F, 3.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.TUFF).instrument(NoteBlockInstrument.BASEDRUM), true);
    /** A steaming vent on the volcano: hot underfoot. */
    public static final Block FUMAROLE = block("fumarole", FumaroleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(-1.0F, 3600000.0F).noLootTable()
                    .sound(SoundType.TUFF).lightLevel(s -> 3).pushReaction(PushReaction.IMMOVEABLE), true);
    /** Sea birds' droppings crusted on the cliff ledges: dig them for guano. */
    public static final Block GUANO_BLOCK = block("guano_block", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(0.6F).sound(SoundType.GRAVEL), true);

    // ------------------------------------------------------------------ 2.1: the temple, the lighthouse, the powder
    /** A carved socket on the sunken temple's façade: a pearl goes in it. */
    public static final Block PEARL_SOCKET = block("pearl_socket", PearlSocketBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().sound(SoundType.TUFF_BRICKS)
                    .lightLevel(s -> s.getValue(PearlSocketBlock.FILLED) ? 9 : 0).pushReaction(PushReaction.IMMOVEABLE), true);
    /** The stones of the temple's sealed door: they sink when the three pearls are in. */
    public static final Block TEMPLE_SEAL = block("temple_seal", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.TUFF_BRICKS)
                    .pushReaction(PushReaction.IMMOVEABLE), true);
    /** The altar the relic floats over. */
    public static final Block RELIC_PEDESTAL = block("relic_pedestal", RelicPedestalBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                    .sound(SoundType.TUFF_BRICKS).lightLevel(s -> 4).pushReaction(PushReaction.IMMOVEABLE), true);
    /** Tuff bricks carved with the glyphs of a forgotten sea people. */
    public static final Block TEMPLE_GLYPHS = block("temple_glyphs", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_GRAY).strength(1.5F, 6.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.TUFF_BRICKS), true);
    /** The lighthouse's great lamp: coal lights it till morning. */
    public static final Block LIGHTHOUSE_LAMP = block("lighthouse_lamp", LighthouseLampBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion()
                    .sound(SoundType.COPPER).lightLevel(s -> s.getValue(LighthouseLampBlock.LIT) ? 15 : 0).pushReaction(PushReaction.IMMOVEABLE), true);
    /** A keg of black powder: light it and run. */
    public static final Block POWDER_KEG = block("powder_keg", PowderKegBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.8F).sound(SoundType.WOOD).ignitedByLava(), true);
    /** For the client's beam over the lit lamp. */
    public static final net.minecraft.world.level.block.entity.BlockEntityType<LampBlockEntity> LAMP_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, Naufraghi.id("lighthouse_lamp"),
            new net.minecraft.world.level.block.entity.BlockEntityType<>(LampBlockEntity::new, java.util.Set.of(LIGHTHOUSE_LAMP)));

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, boolean item) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Naufraghi.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
        if (item) {
            ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Naufraghi.id(name));
            Item it = Registry.register(BuiltInRegistries.ITEM, itemKey,
                    new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
            BLOCK_ITEMS.add(it);
        }
        return block;
    }

    public static void init() {
        FlammableBlockRegistry f = FlammableBlockRegistry.getDefaultInstance();
        for (Block b : new Block[]{PALM_LOG, PALM_WOOD, STRIPPED_PALM_LOG, STRIPPED_PALM_WOOD, DRIFTWOOD}) {
            f.add(b, 5, 5);
        }
        for (Block b : new Block[]{PALM_PLANKS, PALM_STAIRS, PALM_SLAB, PALM_FENCE, PALM_FENCE_GATE}) {
            f.add(b, 5, 20);
        }
        f.add(PALM_LEAVES, 30, 60);
        f.add(BEACH_GRASS, 60, 100);
        f.add(BANANA_PLANT, 30, 60);
        for (Block b : new Block[]{THATCH, THATCH_STAIRS, THATCH_SLAB}) {
            f.add(b, 60, 20);
        }
    }
}
