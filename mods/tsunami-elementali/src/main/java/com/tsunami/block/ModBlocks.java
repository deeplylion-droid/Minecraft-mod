package com.tsunami.block;

import com.tsunami.Tsunami;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Every block of the mod. The bunker cannot be broken (only in creative). */
public final class ModBlocks {
    private ModBlocks() {
    }

    /** Blocks that have an item of their own, in creative-tab order. */
    public static final List<Item> BLOCK_ITEMS = new ArrayList<>();

    // ------------------------------------------------------------------ the bunker
    public static final Block PLATE = block("piastra_bunker", Block::new, steel().isValidSpawn((st, g, ps, t) -> false));
    public static final Block WALL = block("parete_bunker", Block::new, steel().isValidSpawn((st, g, ps, t) -> false));
    public static final Block FRAME = block("telaio_cupola", Block::new, steel().isValidSpawn((st, g, ps, t) -> false));
    public static final Block GLASS = block("vetro_cupola", DomeGlassBlock::new, glass());
    public static final Block REINFORCED_GLASS = block("vetro_rinforzato", DomeGlassBlock::new, glass());
    public static final Block LIGHT = block("luce_bunker", LitBlock::new,
            steel().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 15 : 0));
    public static final Block DOOR = block("porta_stagna", AirlockBlock::new, steel().noOcclusion().isValidSpawn((st, g, ps, t) -> false));
    public static final Block KEYPAD = block("tastierino", KeypadBlock::new, steel().noOcclusion().noCollision().lightLevel(s -> 4));
    public static final Block PAD = block("piazzola", PadBlock::new, steel().lightLevel(s -> 5).isValidSpawn((st, g, ps, t) -> false));
    public static final Block CONSOLE = block("console_bunker", ConsoleBlock::new, steel().noOcclusion().lightLevel(s -> 6));
    public static final Block ELEVATOR_PAD = block("pad_ascensore", ElevatorPadBlock::new,
            steel().lightLevel(s -> 6).dynamicShape().isSuffocating(Blocks::never).isViewBlocking((st, g, ps, box) -> false).isValidSpawn((st, g, ps, t) -> false));
    public static final Block ELEVATOR_PANEL = block("pannello_ascensore", ElevatorPanelBlock::new, steel().noOcclusion().lightLevel(s -> 4));

    // ------------------------------------------------------------------ the rooms
    public static final Block MED_POD = block("capsula_medica", p -> new TallFurnitureBlock(p, true), steel().noOcclusion().lightLevel(s -> 6));
    public static final Block KITCHEN = block("cucina_automatica", p -> new FurnitureBlock(p, 16.0), steel().noOcclusion().lightLevel(s -> 3));
    public static final Block POTIONS = block("distributore_pozioni", p -> new TallFurnitureBlock(p, false),
            steel().noOcclusion().lightLevel(s -> 4));
    public static final Block RADAR_TABLE = block("tavolo_radar", p -> new RoomBlock(p, 12.0), steel().noOcclusion().lightLevel(s -> 5));
    public static final Block FORGE = block("forgia_magma", p -> new FurnitureBlock(p, 16.0),
            steel().sound(SoundType.STONE).noOcclusion().lightLevel(s -> 13));
    public static final Block LAB = block("banco_laboratorio", p -> new FurnitureBlock(p, 16.0), steel().noOcclusion().lightLevel(s -> 6));
    public static final Block PLANTER = block("fioriera_dorata", PlanterBlock::new,
            steel().sound(SoundType.WOOD).noOcclusion().randomTicks().lightLevel(s -> s.getValue(BlockStateProperties.AGE_3) == 3 ? 4 : 0));
    public static final Block TERMINAL = block("terminale", p -> new FurnitureBlock(p, 16.0), steel().noOcclusion().lightLevel(s -> 7));
    public static final Block CONDENSER = block("pilastro_condensatore", CondenserBlock::new,
            steel().noOcclusion().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 12 : 2));
    public static final Block SIREN = block("sirena", SirenBlock::new,
            steel().noOcclusion().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 12 : 0));
    public static final Block SAFE = block("cassaforte", SafeBlock::new, steel().noOcclusion());
    public static final Block GENERATOR = block("generatore", p -> new LitFurnitureBlock(p, 16.0),
            steel().noOcclusion().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 8 : 0));
    public static final Block WORKBENCH = block("banco_officina", p -> new FurnitureBlock(p, 16.0), steel().noOcclusion());

    // ------------------------------------------------------------------ the rooms of floors 4 and 5 (version 1.1)
    public static final Block WEAPON_RACK = block("rastrelliera_armi", p -> new TallFurnitureBlock(p, false), steel().noOcclusion().lightLevel(s -> 5));
    public static final Block WEIGHT_BENCH = block("panca_pesi", p -> new FurnitureBlock(p, 16.0), steel().noOcclusion());
    public static final Block TREADMILL = block("tapis_roulant", p -> new FurnitureBlock(p, 14.0, 3.0), steel().noOcclusion().lightLevel(s -> 3));
    public static final Block AMPLIFIER = block("amplificatore_arcano", CondenserBlock::new,
            steel().noOcclusion().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 12 : 3));
    public static final Block REFINERY = block("raffineria_essenze", p -> new LitFurnitureBlock(p, 16.0),
            steel().noOcclusion().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 8 : 2));
    public static final Block ARMOR_STAND = block("manichino_corazza", p -> new TallFurnitureBlock(p, false), steel().noOcclusion().lightLevel(s -> 3));
    public static final Block LASER_BATTERY = block("batteria_laser", p -> new LitFurnitureBlock(p, 16.0),
            steel().noOcclusion().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 9 : 2));
    public static final Block FIELD_EMITTER = block("emettitore_campo", CondenserBlock::new,
            steel().noOcclusion().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 12 : 3));
    public static final Block REGEN_TANK = block("vasca_rigenerante", p -> new TallFurnitureBlock(p, false), steel().noOcclusion().lightLevel(s -> 10));

    // ------------------------------------------------------------------ what the tsunamis leave
    public static final Block ACID_PUDDLE = block("pozza_acida", AcidPuddleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).strength(0.2F).sound(SoundType.SLIME_BLOCK).noCollision()
                    .noOcclusion().lightLevel(s -> 6).pushReaction(PushReaction.POPPED).replaceable());
    public static final Block EMBERS = block("brace", EmberBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.3F).sound(SoundType.WOOL).noCollision().noOcclusion()
                    .lightLevel(s -> 10).pushReaction(PushReaction.POPPED).replaceable());
    public static final Block CHARRED_LOG = block("legno_carbonizzato", RotatedPillarBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.0F).sound(SoundType.WOOD).lightLevel(s -> 3));
    public static final Block GIANT_ROOT = block("radice_gigante", RotatedPillarBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(2.0F).sound(SoundType.ROOTS));
    public static final Block GIANT_FLOWER = block("fiore_gigante", GiantFlowerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.4F).sound(SoundType.GRASS).noCollision().noOcclusion()
                    .pushReaction(PushReaction.POPPED));
    public static final Block VOID_CRYSTAL = block("cristallo_vuoto", VoidCrystalBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5F).sound(SoundType.AMETHYST_CLUSTER).noOcclusion()
                    .lightLevel(s -> 10).pushReaction(PushReaction.POPPED));
    public static final Block VOID_CRACK = block("crepa_vuoto", VoidCrackBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F, 6.0F).sound(SoundType.DEEPSLATE).lightLevel(s -> 7));

    // version 1.1
    public static final Block FULGURITE = block("fulgurite", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.6F).sound(SoundType.GLASS).lightLevel(s -> 4));
    public static final Block QUICKSAND = block("sabbie_mobili", QuicksandBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.5F).sound(SoundType.SAND).isSuffocating(Blocks::never)
                    .isViewBlocking((st, g, ps, box) -> false).dynamicShape());
    public static final Block GLITCH_BLOCK = block("blocco_glitch", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_MAGENTA).strength(1.0F).sound(SoundType.AMETHYST).lightLevel(s -> 6));

    public static final BlockEntityType<SafeBlockEntity> SAFE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Tsunami.id("cassaforte"), new BlockEntityType<>(SafeBlockEntity::new, Set.of(SAFE)));

    private static BlockBehaviour.Properties steel() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).sound(SoundType.METAL).noLootTable();
    }

    private static BlockBehaviour.Properties glass() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noLootTable().noOcclusion()
                .isValidSpawn((st, g, ps, t) -> false).isRedstoneConductor(Blocks::never).isSuffocating(Blocks::never).isViewBlocking((st, g, ps, box) -> false);
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Tsunami.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Tsunami.id(name));
        Item it = Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        BLOCK_ITEMS.add(it);
        return block;
    }

    public static void init() {
    }

    /** The bunker's own blocks: the tsunami never knocks them down. */
    public static boolean isBunker(Block b) {
        return b == PLATE || b == WALL || b == FRAME || b == GLASS || b == REINFORCED_GLASS || b == LIGHT || b == DOOR || b == KEYPAD
                || b == PAD || b == CONSOLE || b == ELEVATOR_PAD || b == ELEVATOR_PANEL || b == MED_POD || b == KITCHEN || b == POTIONS
                || b == RADAR_TABLE || b == FORGE || b == LAB || b == PLANTER || b == TERMINAL || b == CONDENSER || b == SIREN || b == SAFE
                || b == GENERATOR || b == WORKBENCH || b == WEAPON_RACK || b == WEIGHT_BENCH || b == TREADMILL || b == AMPLIFIER || b == REFINERY
                || b == ARMOR_STAND || b == LASER_BATTERY || b == FIELD_EMITTER || b == REGEN_TANK;
    }
}
