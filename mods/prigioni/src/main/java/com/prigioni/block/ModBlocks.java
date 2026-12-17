package com.prigioni.block;

import com.prigioni.Prigioni;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Every block of the mod (their models and textures: assets/prigioni). */
public final class ModBlocks {
    private ModBlocks() {
    }

    /** Blocks that have an item, in creative-tab order. */
    public static final List<Item> BLOCK_ITEMS = new ArrayList<>();

    public static final Block CELL_DOOR = door("cell_door", CellDoorBlock::new,
            metal().strength(25.0F, 1200.0F).noOcclusion().pushReaction(PushReaction.IMMOVEABLE));
    public static final Block TERMINAL = block("terminal", TerminalBlock::new, metal().strength(-1.0F, 3600000.0F).noOcclusion().lightLevel(s -> 7));
    public static final Block MUGSHOT_WALL = block("mugshot_wall", MugshotWallBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(2.0F, 6.0F).sound(SoundType.STONE));
    public static final Block SECURITY_CAMERA = block("security_camera", SecurityCameraBlock::new,
            metal().strength(1.5F, 6.0F).noOcclusion().noCollision().lightLevel(s -> 3));
    public static final Block MONITOR = block("monitor", p -> new FacingBlock(p), metal().strength(2.0F, 6.0F).lightLevel(s -> 7));
    public static final Block BARBED_WIRE = block("barbed_wire", BarbedWireBlock::new,
            metal().strength(2.0F, 6.0F).noOcclusion().noCollision().sound(SoundType.CHAIN));
    public static final Block ELECTRIC_FENCE = block("electric_fence", IronBarsBlock::new,
            metal().strength(25.0F, 1200.0F).noOcclusion().sound(SoundType.METAL).lightLevel(s -> 2));
    public static final Block BUS_STOP_SIGN = block("bus_stop_sign", p -> new FacingBlock(p, 2, 0, 5.25, 14, 16, 8.75),
            metal().strength(1.5F, 6.0F).noOcclusion());
    public static final Block PEDESTAL = block("market_pedestal", PedestalBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(-1.0F, 3600000.0F).sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 6));
    public static final Block LASER_EMITTER = block("laser_emitter", LaserEmitterBlock::new,
            metal().strength(3.0F, 6.0F).noOcclusion().lightLevel(s -> 9));
    public static final Block BENCH_PRESS = block("bench_press", p -> new FacingBlock(p, 4, 0, 1, 12, 7, 12, 2.5, 0, 10, 13.5, 13.75, 15, 0, 11, 11.5, 16, 15, 15),
            metal().strength(2.0F, 6.0F).noOcclusion());
    public static final Block TREADMILL = block("treadmill", p -> new FacingBlock(p, 2, 0, 0, 14, 3, 16, 1.5, 0, 0, 14.5, 15, 3.5),
            metal().strength(2.0F, 6.0F).noOcclusion());
    public static final Block RUNWAY_LIGHT = block("runway_light", p -> new FacingBlock(p, 4, 0, 4, 12, 3.5, 12),
            metal().strength(1.0F, 6.0F).noOcclusion().lightLevel(s -> 13));

    public static final BlockEntityType<PedestalBlockEntity> PEDESTAL_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Prigioni.id("market_pedestal"), new BlockEntityType<>(PedestalBlockEntity::new, Set.of(PEDESTAL)));
    public static final BlockEntityType<LaserEmitterBlockEntity> LASER_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Prigioni.id("laser_emitter"), new BlockEntityType<>(LaserEmitterBlockEntity::new, Set.of(LASER_EMITTER)));

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .isValidSpawn((st, g, ps, t) -> false);
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Prigioni.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Prigioni.id(name));
        Item it = Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        BLOCK_ITEMS.add(it);
        return block;
    }

    private static Block door(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Prigioni.id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Prigioni.id(name));
        Item it = Registry.register(BuiltInRegistries.ITEM, itemKey,
                new DoubleHighBlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        BLOCK_ITEMS.add(it);
        return block;
    }

    public static void init() {
    }

    /** Things the players bought and placed in a prison: given back before the prison rebuilds itself. */
    public static boolean isFurniture(Block b) {
        return b == LASER_EMITTER || b == SECURITY_CAMERA || b == BENCH_PRESS || b == TREADMILL;
    }

    /** The doors the prison code opens and closes. */
    public static boolean isCellDoor(Block b) {
        return b == CELL_DOOR;
    }
}
