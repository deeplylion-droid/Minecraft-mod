package com.tsunami.wave;

import com.tsunami.block.GiantFlowerBlock;
import com.tsunami.block.ModBlocks;
import com.tsunami.block.VoidCrystalBlock;
import com.tsunami.bunker.Bunker;
import com.tsunami.element.Element;
import com.tsunami.game.TsunamiData;
import com.tsunami.game.WaveMath;
import com.tsunami.game.WaveState;
import com.tsunami.server.ModRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * What a tsunami leaves on the town when it goes away: the water sand and dead coral, the lava embers,
 * magma and charred wood, the acid puddles and bones, the nature giant flowers, roots and moss, the void
 * cracks, crystals, holes and floating rocks. The columns are visited while the flood goes down.
 */
public final class Aftermath {
    private Aftermath() {
    }

    /** How far from the bunker the marks go. */
    public static final float RADIUS = 110.0F;
    private static final int BUDGET = 700;
    private static final List<Long> COLUMNS = new ArrayList<>();
    private static int next;

    public static void start(ServerLevel level, TsunamiData d) {
        COLUMNS.clear();
        next = 0;
        if (!ModRules.on(level.getServer(), ModRules.DESTRUCTION)) {
            return;
        }
        int r = (int) RADIUS;
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (x * x + z * z <= r * r) {
                    COLUMNS.add(BlockPos.asLong(d.cx + x, 0, d.cz + z));
                }
            }
        }
        // a fixed shuffle: the marks appear everywhere at once, not in lines
        RandomSource r2 = RandomSource.create(d.waveStart);
        for (int i = COLUMNS.size() - 1; i > 0; i--) {
            int j = r2.nextInt(i + 1);
            Long t = COLUMNS.get(i);
            COLUMNS.set(i, COLUMNS.get(j));
            COLUMNS.set(j, t);
        }
    }

    public static void tick(ServerLevel level, TsunamiData d, WaveState s, long now) {
        if (COLUMNS.isEmpty() || next >= COLUMNS.size()) {
            return;
        }
        // as many columns as the time left needs, at most the budget
        long left = Math.max(1, d.phaseEnd - now);
        int per = (int) Math.min(BUDGET, (COLUMNS.size() - next) / left + 1);
        Element e = d.element();
        RandomSource r = level.getRandom();
        for (int i = 0; i < per && next < COLUMNS.size(); i++, next++) {
            long key = COLUMNS.get(next);
            column(level, d, e, BlockPos.getX(key), BlockPos.getZ(key), r);
        }
    }

    /** Whatever is left when the flood is gone. */
    public static void finish(ServerLevel level, TsunamiData d) {
        if (COLUMNS.isEmpty()) {
            return;
        }
        Element e = d.element();
        RandomSource r = level.getRandom();
        int done = 0;
        while (next < COLUMNS.size() && done < 4000) {
            long key = COLUMNS.get(next++);
            column(level, d, e, BlockPos.getX(key), BlockPos.getZ(key), r);
            done++;
        }
        COLUMNS.clear();
        next = 0;
    }

    private static void set(ServerLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void column(ServerLevel level, TsunamiData d, Element e, int x, int z, RandomSource r) {
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
            return;
        }
        int air = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos top = new BlockPos(x, air - 1, z);
        BlockPos above = top.above();
        if (Bunker.protects(d, top)) {
            return;
        }
        BlockState ground = level.getBlockState(top);
        if (!ground.getFluidState().isEmpty()) {
            return;
        }
        boolean soil = ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(Blocks.GRAVEL);
        boolean stone = ground.is(BlockTags.BASE_STONE_OVERWORLD) || ground.is(Blocks.COBBLESTONE);
        boolean free = level.getBlockState(above).isAir() || level.getBlockState(above).canBeReplaced();
        float f = r.nextFloat();
        switch (e) {
            case ACQUA -> {
                if (soil && f < 0.24F) {
                    set(level, top, r.nextInt(5) == 0 ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState());
                } else if (soil && f < 0.255F) {
                    set(level, top, deadCoral(r));
                } else if (free && f < 0.29F && (soil || stone)) {
                    set(level, above, deadFan(r));
                } else if (free && f < 0.3F && soil) {
                    set(level, above, Blocks.SEA_PICKLE.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.SeaPickleBlock.WATERLOGGED, false));
                }
                if (r.nextInt(6) == 0) {
                    dryCrops(level, above);
                }
            }
            case LAVA -> {
                if (soil && f < 0.18F) {
                    set(level, top, Blocks.COARSE_DIRT.defaultBlockState());
                } else if ((soil || stone) && f < 0.24F) {
                    set(level, top, Blocks.MAGMA_BLOCK.defaultBlockState());
                } else if ((soil || stone) && f < 0.28F) {
                    set(level, top, r.nextBoolean() ? Blocks.BASALT.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState());
                } else if (free && f < 0.33F && (soil || stone)) {
                    set(level, above, ModBlocks.EMBERS.defaultBlockState());
                }
                charWood(level, d, x, z, air);
            }
            case ACIDO -> {
                if (soil && f < 0.32F) {
                    set(level, top, Blocks.COARSE_DIRT.defaultBlockState());
                } else if (free && f < 0.38F && (soil || stone)) {
                    set(level, above, ModBlocks.ACID_PUDDLE.defaultBlockState());
                } else if (free && f < 0.42F && soil) {
                    set(level, above, Blocks.DEAD_BUSH.defaultBlockState());
                } else if (free && f < 0.428F && (soil || stone)) {
                    set(level, above, Blocks.BONE_BLOCK.defaultBlockState());
                }
                stripLeaves(level, d, x, z, air);
            }
            case NATURA -> {
                if (soil && f < 0.2F) {
                    set(level, top, Blocks.MOSS_BLOCK.defaultBlockState());
                } else if (free && f < 0.215F && soil && level.getBlockState(above.above()).isAir()) {
                    int colour = r.nextInt(3);
                    BlockState flower = ModBlocks.GIANT_FLOWER.defaultBlockState().setValue(GiantFlowerBlock.COLOR, colour);
                    set(level, top, Blocks.MOSS_BLOCK.defaultBlockState());
                    set(level, above, flower.setValue(GiantFlowerBlock.HALF, DoubleBlockHalf.LOWER));
                    set(level, above.above(), flower.setValue(GiantFlowerBlock.HALF, DoubleBlockHalf.UPPER));
                } else if (free && f < 0.222F && (soil || stone)) {
                    root(level, d, above, r);
                } else if (free && f < 0.32F && soil) {
                    set(level, above, r.nextInt(4) == 0 ? Blocks.FERN.defaultBlockState() : Blocks.SHORT_GRASS.defaultBlockState());
                } else if (free && f < 0.335F && soil) {
                    set(level, above, r.nextBoolean() ? Blocks.RED_MUSHROOM.defaultBlockState() : Blocks.BROWN_MUSHROOM.defaultBlockState());
                }
                vines(level, d, x, z, air, r);
            }
            case VUOTO -> {
                if ((soil || stone) && f < 0.07F) {
                    set(level, top, ModBlocks.VOID_CRACK.defaultBlockState());
                } else if ((soil || stone) && f < 0.16F) {
                    set(level, top, Blocks.END_STONE.defaultBlockState());
                } else if ((soil || stone) && f < 0.17F) {
                    set(level, top, r.nextInt(3) == 0 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState());
                } else if (free && f < 0.195F && (soil || stone)) {
                    set(level, above, ModBlocks.VOID_CRYSTAL.defaultBlockState().setValue(VoidCrystalBlock.FACING, Direction.UP));
                } else if (f < 0.215F && (soil || stone)) {
                    // a hole in the ground
                    int depth = 1 + r.nextInt(3);
                    for (int i = 0; i < depth; i++) {
                        BlockPos p = top.below(i);
                        if (!Bunker.protects(d, p) && !level.getBlockState(p).is(Blocks.BEDROCK)) {
                            set(level, p, Blocks.AIR.defaultBlockState());
                        }
                    }
                } else if (free && f < 0.225F && (soil || stone)) {
                    // a piece of ground floating in the air
                    BlockPos up = above.above(3 + r.nextInt(5));
                    if (level.getBlockState(up).isAir() && !Bunker.protects(d, up)) {
                        set(level, up, ground.is(BlockTags.DIRT) ? Blocks.DIRT.defaultBlockState() : ground);
                        set(level, top, Blocks.AIR.defaultBlockState());
                        if (r.nextBoolean() && level.getBlockState(up.below()).isAir()) {
                            set(level, up.below(), ModBlocks.VOID_CRYSTAL.defaultBlockState().setValue(VoidCrystalBlock.FACING, Direction.DOWN));
                        }
                    }
                }
            }
            case TEMPESTA -> {
                if ((soil || stone) && f < 0.045F) {
                    set(level, top, ModBlocks.FULGURITE.defaultBlockState());
                } else if (soil && f < 0.16F) {
                    set(level, top, r.nextBoolean() ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
                } else if (free && f < 0.175F && soil) {
                    set(level, above, Blocks.FIRE.defaultBlockState());
                } else if (free && f < 0.19F && (soil || stone)) {
                    // a lightning scar: a short line of fulgurite
                    Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(r);
                    for (int i = 0; i < 3 + r.nextInt(3); i++) {
                        BlockPos p = top.relative(dir, i);
                        if (!Bunker.protects(d, p) && level.getBlockState(p.above()).isAir() && !level.getBlockState(p).isAir()) {
                            set(level, p, ModBlocks.FULGURITE.defaultBlockState());
                        }
                    }
                }
                stripLeaves(level, d, x, z, air);
            }
            case SABBIA -> {
                if ((soil || stone) && f < 0.42F) {
                    set(level, top, Blocks.SAND.defaultBlockState());
                    if (free && r.nextInt(3) == 0) {
                        // a dune: one or two blocks of sand more
                        int h = 1 + (r.nextInt(3) == 0 ? 1 : 0);
                        for (int i = 0; i < h; i++) {
                            BlockPos p = above.above(i);
                            if (!Bunker.protects(d, p) && level.getBlockState(p).isAir()) {
                                set(level, p, Blocks.SAND.defaultBlockState());
                            }
                        }
                    }
                } else if ((soil || stone) && f < 0.47F) {
                    set(level, top, ModBlocks.QUICKSAND.defaultBlockState());
                } else if (free && f < 0.52F && soil) {
                    set(level, top, Blocks.SAND.defaultBlockState());
                    set(level, above, Blocks.DEAD_BUSH.defaultBlockState());
                } else if (free && f < 0.524F && soil && level.getBlockState(above.above()).isAir()) {
                    set(level, top, Blocks.SAND.defaultBlockState());
                    set(level, above, Blocks.CACTUS.defaultBlockState());
                } else if (free && f < 0.53F && (soil || stone)) {
                    set(level, top, Blocks.SANDSTONE.defaultBlockState());
                    set(level, above, Blocks.BONE_BLOCK.defaultBlockState());
                }
                stripLeaves(level, d, x, z, air);
            }
            case ORO -> {
                if ((soil || stone) && f < 0.1F) {
                    set(level, top, Blocks.GOLD_BLOCK.defaultBlockState());
                } else if ((soil || stone) && f < 0.15F) {
                    set(level, top, Blocks.RAW_GOLD_BLOCK.defaultBlockState());
                } else if ((soil || stone) && f < 0.2F) {
                    set(level, top, Blocks.DYED_TERRACOTTA.yellow().defaultBlockState());
                } else if (free && f < 0.24F && (soil || stone)) {
                    // gold coins on the ground
                    set(level, above, Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState());
                } else if (free && f < 0.2415F && (soil || stone) && level.getBlockState(above.above()).isAir()) {
                    goldStatue(level, above, r);
                }
                gildWood(level, d, x, z, air, r);
            }
            case GLITCH -> {
                if ((soil || stone) && f < 0.05F) {
                    set(level, top, ModBlocks.GLITCH_BLOCK.defaultBlockState());
                } else if ((soil || stone) && f < 0.11F) {
                    set(level, top, Destruction.WRONG[r.nextInt(Destruction.WRONG.length)].defaultBlockState());
                } else if (f < 0.125F && (soil || stone)) {
                    // a missing piece of the world
                    for (int i = 0; i < 2 + r.nextInt(3); i++) {
                        BlockPos p = top.below(i);
                        if (!Bunker.protects(d, p) && !level.getBlockState(p).is(Blocks.BEDROCK)) {
                            set(level, p, Blocks.AIR.defaultBlockState());
                        }
                    }
                } else if (free && f < 0.14F && (soil || stone)) {
                    // the ground copied in the wrong place: a column standing up, or a block floating
                    if (r.nextBoolean()) {
                        int h = 2 + r.nextInt(3);
                        for (int i = 0; i < h; i++) {
                            BlockPos p = above.above(i);
                            if (!Bunker.protects(d, p) && level.getBlockState(p).isAir()) {
                                set(level, p, i == h - 1 && r.nextBoolean() ? ModBlocks.GLITCH_BLOCK.defaultBlockState() : ground);
                            }
                        }
                    } else {
                        BlockPos up = above.above(2 + r.nextInt(6));
                        if (level.getBlockState(up).isAir() && !Bunker.protects(d, up)) {
                            set(level, up, r.nextInt(3) == 0 ? ModBlocks.GLITCH_BLOCK.defaultBlockState() : ground);
                        }
                    }
                }
            }
        }
    }

    /** A golden statue standing in the town: an armour stand dressed in gold. */
    private static void goldStatue(ServerLevel level, BlockPos at, RandomSource r) {
        net.minecraft.world.entity.decoration.ArmorStand stand = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(level,
                net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        if (stand == null) {
            return;
        }
        stand.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, r.nextFloat() * 360.0F, 0.0F);
        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_HELMET));
        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_CHESTPLATE));
        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_LEGGINGS));
        stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_BOOTS));
        level.addFreshEntity(stand);
    }

    /** The wood left standing in the column turns to gold, the leaves fall. */
    private static void gildWood(ServerLevel level, TsunamiData d, int x, int z, int air, RandomSource r) {
        for (int y = air; y >= air - 12; y--) {
            BlockPos p = new BlockPos(x, y, z);
            if (Bunker.protects(d, p)) {
                return;
            }
            BlockState s = level.getBlockState(p);
            if ((s.is(BlockTags.LOGS) || s.is(BlockTags.PLANKS)) && r.nextInt(3) != 0) {
                set(level, p, Blocks.GOLD_BLOCK.defaultBlockState());
            } else if (s.is(BlockTags.LEAVES)) {
                set(level, p, Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static BlockState deadCoral(RandomSource r) {
        Block[] c = {Blocks.DEAD_BRAIN_CORAL_BLOCK, Blocks.DEAD_BUBBLE_CORAL_BLOCK, Blocks.DEAD_FIRE_CORAL_BLOCK, Blocks.DEAD_HORN_CORAL_BLOCK,
                Blocks.DEAD_TUBE_CORAL_BLOCK};
        return c[r.nextInt(c.length)].defaultBlockState();
    }

    private static BlockState deadFan(RandomSource r) {
        Block[] c = {Blocks.DEAD_BRAIN_CORAL_FAN, Blocks.DEAD_BUBBLE_CORAL_FAN, Blocks.DEAD_FIRE_CORAL_FAN, Blocks.DEAD_HORN_CORAL_FAN,
                Blocks.DEAD_TUBE_CORAL_FAN, Blocks.DEAD_BRAIN_CORAL, Blocks.DEAD_TUBE_CORAL};
        BlockState s = c[r.nextInt(c.length)].defaultBlockState();
        if (s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)) {
            s = s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, false);
        }
        return s;
    }

    private static void dryCrops(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.is(BlockTags.CROPS)) {
            set(level, p, Blocks.AIR.defaultBlockState());
        }
    }

    /** Wood left standing in the column turns to charcoal. */
    private static void charWood(ServerLevel level, TsunamiData d, int x, int z, int air) {
        for (int y = air; y >= air - 12; y--) {
            BlockPos p = new BlockPos(x, y, z);
            BlockState s = level.getBlockState(p);
            if (Bunker.protects(d, p)) {
                return;
            }
            if (s.is(BlockTags.LOGS) || s.is(BlockTags.PLANKS)) {
                Direction.Axis axis = s.hasProperty(RotatedPillarBlock.AXIS) ? s.getValue(RotatedPillarBlock.AXIS) : Direction.Axis.Y;
                set(level, p, ModBlocks.CHARRED_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
            } else if (s.is(BlockTags.LEAVES)) {
                set(level, p, Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static void stripLeaves(ServerLevel level, TsunamiData d, int x, int z, int air) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        for (int y = top; y >= air; y--) {
            BlockPos p = new BlockPos(x, y, z);
            if (!Bunker.protects(d, p) && level.getBlockState(p).is(BlockTags.LEAVES)) {
                set(level, p, Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** A giant root that comes out of the ground and goes back in: an arch of 5-9 blocks. */
    private static void root(ServerLevel level, TsunamiData d, BlockPos start, RandomSource r) {
        Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(r);
        int len = 5 + r.nextInt(5);
        int high = 2 + r.nextInt(2);
        for (int i = 0; i < len; i++) {
            double k = i / (double) (len - 1);
            int y = (int) Math.round(Math.sin(k * Math.PI) * high);
            BlockPos p = start.relative(dir, i).above(y);
            if (Bunker.protects(d, p)) {
                return;
            }
            BlockState now = level.getBlockState(p);
            if (now.isAir() || now.canBeReplaced()) {
                Direction.Axis axis = (i == 0 || i == len - 1) ? Direction.Axis.Y : dir.getAxis();
                set(level, p, ModBlocks.GIANT_ROOT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
            }
        }
    }

    /** Vines on the walls that are left. */
    private static void vines(ServerLevel level, TsunamiData d, int x, int z, int air, RandomSource r) {
        if (r.nextInt(5) != 0) {
            return;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos wall = new BlockPos(x, air - 1, z).relative(dir);
            BlockPos at = new BlockPos(x, air, z);
            BlockState w = level.getBlockState(wall.above());
            if (w.isFaceSturdy(level, wall.above(), dir.getOpposite()) && level.getBlockState(at).isAir() && !Bunker.protects(d, at)) {
                int n = 1 + r.nextInt(4);
                for (int i = 0; i < n; i++) {
                    BlockPos p = at.above(i);
                    if (!level.getBlockState(p).isAir() || !level.getBlockState(p.relative(dir)).isFaceSturdy(level, p.relative(dir), dir.getOpposite())) {
                        break;
                    }
                    set(level, p, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(dir), true));
                }
                return;
            }
        }
    }

    /** Is the column under the flood still (so marks would be hidden)? Not used for now: marks appear while it goes down. */
    static boolean under(WaveState s, int x, int z, int ground, long now) {
        float lv = WaveMath.level(s, now);
        return !Float.isNaN(lv) && lv > ground + 1;
    }

    static int floor(double v) {
        return Mth.floor(v);
    }
}
