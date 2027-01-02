package com.ascensore;

import com.ascensore.lift.DoorBlock;
import com.ascensore.lift.LiftLever;
import com.ascensore.world.TileBlock;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The few blocks vanilla does not have: the opening of the lift and the big tiles of the floors. */
public final class ModBlocks {
    private ModBlocks() {
    }

    /** The cells of the opening: see {@link DoorBlock}. */
    public static final Block DOOR = register("porta", DoorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(-1.0F, 3600000.0F)
            .noLootTable().noOcclusion().dynamicShape().pushReaction(PushReaction.IMMOVEABLE).isValidSpawn((s, l, p, t) -> false)
            .isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false));
    /** The lever: see {@link LiftLever}. */
    public static final Block LEVER = register("leva", LiftLever::new, BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(-1.0F, 3600000.0F)
            .noLootTable().noOcclusion().noCollision().sound(SoundType.STONE).pushReaction(PushReaction.IMMOVEABLE));
    /** Tiles of two blocks by two: the floor of the lift, of the hospital, of the school. */
    public static final Block STONE_TILE = register("piastrella_pietra", TileBlock::new, tile());
    public static final Block WHITE_TILE = register("piastrella_bianca", TileBlock::new, tile());
    public static final Block DARK_TILE = register("piastrella_scura", TileBlock::new, tile());

    private static BlockBehaviour.Properties tile() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.5F, 6.0F).sound(SoundType.STONE);
    }

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> make, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Ascensore.id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, make.apply(properties.setId(key)));
    }

    public static void init() {
    }
}
