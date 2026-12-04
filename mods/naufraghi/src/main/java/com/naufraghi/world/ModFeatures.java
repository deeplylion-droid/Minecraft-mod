package com.naufraghi.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.naufraghi.Naufraghi;
import com.naufraghi.block.BeachDecorationBlock;
import com.naufraghi.block.CoconutBlock;
import com.naufraghi.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.Fluids;

/** World generation features of the islands. */
public final class ModFeatures {
    private ModFeatures() {
    }

    /** A coconut palm at the given spot (on sand or earth), leaning towards the sea when there is some. */
    public record Palm(float ripe, float fallen) implements Feature {
        public static final MapCodec<Palm> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.FLOAT.optionalFieldOf("ripe", 0.6F).forGetter(Palm::ripe),
                Codec.FLOAT.optionalFieldOf("fallen", 0.35F).forGetter(Palm::fallen)
        ).apply(i, Palm::new));

        @Override
        public MapCodec<? extends Feature> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
            if (!PalmGrower.place(level, origin, random, this.ripe, false)) {
                return false;
            }
            if (random.nextFloat() < this.fallen) {
                PalmGrower.scatterNuts(level, origin, random);
            }
            return true;
        }
    }

    /**
     * What the sea leaves on a beach: tufts of grass, aloe, seashells, pebbles, bleached driftwood, a
     * stray coconut, here and there a banana plant; under shallow water shells, pebbles and sea urchins.
     */
    public record Beach(int tries) implements Feature {
        public static final MapCodec<Beach> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.INT.optionalFieldOf("tries", 1).forGetter(Beach::tries)).apply(i, Beach::new));

        @Override
        public MapCodec<? extends Feature> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
            BlockPos pos = origin;
            BlockState here = level.getBlockState(pos);
            BlockState below = level.getBlockState(pos.below());
            boolean wet = here.getFluidState().is(Fluids.WATER);
            if (!(here.isAir() || wet) || !below.is(BlockTags.SAND) && !below.is(BlockTags.DIRT)) {
                return false;
            }
            if (wet) {
                // only small things in shallow water
                if (!level.getBlockState(pos.above()).isAir() && !level.getBlockState(pos.above(2)).isAir() || !here.getFluidState().isSource()) {
                    return false;
                }
                if (random.nextInt(7) == 0) {
                    // a sea urchin where bare feet go
                    level.setBlock(pos, ModBlocks.SEA_URCHIN.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true), 2);
                    return true;
                }
                Block b = random.nextInt(3) == 0 ? ModBlocks.PEBBLES : ModBlocks.SEASHELL;
                level.setBlock(pos, deco(b, random).setValue(BeachDecorationBlock.WATERLOGGED, true), 2);
                return true;
            }
            // banana plants: a few behind the beach, more inland
            if (random.nextInt(below.is(BlockTags.DIRT) ? 12 : 70) == 0 && level.getBlockState(pos.above()).isAir()) {
                level.setBlock(pos, ModBlocks.BANANA_PLANT.defaultBlockState()
                        .setValue(com.naufraghi.block.BananaPlantBlock.AGE, random.nextInt(4) == 0 ? 2 : 3), 2);
                return true;
            }
            int roll = random.nextInt(100);
            if (roll < 45) {
                if (!below.is(BlockTags.SAND) && !below.is(BlockTags.DIRT)) {
                    return false;
                }
                level.setBlock(pos, ModBlocks.BEACH_GRASS.defaultBlockState(), 2);
            } else if (roll < 51) {
                // aloe, for sunburn
                level.setBlock(pos, ModBlocks.ALOE.defaultBlockState().setValue(com.naufraghi.block.AloeBlock.AGE, 2 + random.nextInt(2)), 2);
            } else if (roll < 72) {
                level.setBlock(pos, deco(ModBlocks.SEASHELL, random), 2);
            } else if (roll < 88) {
                level.setBlock(pos, deco(ModBlocks.PEBBLES, random), 2);
            } else if (roll < 95) {
                driftwood(level, pos, random);
            } else {
                level.setBlock(pos, ModBlocks.COCONUT.defaultBlockState().setValue(CoconutBlock.SPROUT, random.nextInt(2)), 2);
            }
            return true;
        }

        private static BlockState deco(Block b, RandomSource random) {
            return b.defaultBlockState().setValue(BeachDecorationBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random))
                    .setValue(BeachDecorationBlock.KIND, random.nextInt(4));
        }

        /** A bleached log lying on the sand, two or three blocks long. */
        private static void driftwood(WorldGenLevel level, BlockPos pos, RandomSource random) {
            Direction.Axis axis = random.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z;
            int len = 2 + random.nextInt(2);
            BlockState log = ModBlocks.DRIFTWOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
            for (int i = 0; i < len; i++) {
                BlockPos p = axis == Direction.Axis.X ? pos.east(i) : pos.south(i);
                if (!level.getBlockState(p).isAir() || !level.getBlockState(p.below()).isSolid()) {
                    return;
                }
                level.setBlock(p, log, 2);
            }
        }
    }

    public static void init() {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Naufraghi.id("palm"), Palm.CODEC);
        Registry.register(BuiltInRegistries.FEATURE_TYPE, Naufraghi.id("beach"), Beach.CODEC);
    }
}
