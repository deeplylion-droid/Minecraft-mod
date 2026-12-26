package com.ondate.abyss;

import com.ondate.Ondate;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The bottom of the trench: a valley of black rock and mud with steep sides, chimneys that smoke, the bones of a whale, a flag
 * with the depth. It is built under the house while it covers the last stretch, a few columns a tick, from the edges in, so that when
 * it lands there is something to land on.
 */
final class Bottom {
    private Bottom() {
    }

    /** Half the side of the valley, blocks. */
    private static final int R = 40;
    private static final int COLUMNS_A_TICK = 36;
    /** The ground the lamps of the house would show (within this many blocks) waits for the cloud of mud: this part of the dive. */
    private static final double NEAR = 26.0;
    private static final double HIDDEN_FROM = 0.5;

    private static @Nullable Job job;


    private static final class Job {
        final BlockPos platform;
        final int width;
        final double depth;
        final List<long[]> columns = new ArrayList<>();
        final SimplexNoise noise;
        final RandomSource random;
        int next;
        boolean dressed;

        Job(BlockPos platform, int width, double depth, long seed) {
            this.platform = platform;
            this.width = width;
            this.depth = depth;
            this.random = RandomSource.create(seed);
            this.noise = new SimplexNoise(RandomSource.create(seed ^ 0x5EABEDL));
        }
    }

    static void forget() {
        job = null;
    }

    static void start(ServerLevel level, AbyssData d) {
        Job j = new Job(d.deep, d.width, d.to, d.gameId * 7919L + 13L);
        int cx = d.deep.getX() + d.width / 2;
        int cz = d.deep.getZ() + d.width / 2;
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                if (x * x + z * z <= R * R) {
                    j.columns.add(new long[]{cx + x, cz + z, x * x + z * z});
                }
            }
        }
        // from the edges towards the house: near the windows it comes last, in the dark
        j.columns.sort((a, b) -> Long.compare(b[2], a[2]));
        job = j;
        Ondate.LOG.info("Ondate: building the bottom ({} columns)", j.columns.size());
    }

    static void tick(MinecraftServer server, AbyssData d) {
        Job j = job;
        if (j == null || !d.phase.deep()) {
            return;
        }
        ServerLevel level = Abyss.sea(server);
        if (level == null) {
            return;
        }
        // done before the house arrives, whatever the length of the dive
        long left = d.phase == AbyssPhase.DIVE ? Math.max(1L, d.total - d.elapsed - 30L) : 1L;
        boolean hidden = d.phase != AbyssPhase.DIVE || d.elapsed >= d.total * HIDDEN_FROM;
        int n = (int) Math.max(COLUMNS_A_TICK, (j.columns.size() - j.next) / left + 1L);
        for (int i = 0; i < n && j.next < j.columns.size(); i++) {
            long[] c = j.columns.get(j.next);
            if (!hidden && c[2] < NEAR * NEAR) {
                break;
            }
            j.next++;
            column(level, j, (int) c[0], (int) c[1], Math.sqrt(c[2]));
        }
        if (j.next >= j.columns.size() && !j.dressed) {
            j.dressed = true;
            dress(level, j);
            Ondate.LOG.info("Ondate: the bottom is ready");
        }
    }

    /** Height of the ground here, relative to the platform (which lies on y 0): flat around the house, then up the sides of the trench. */
    private static int ground(Job j, int x, int z, double far) {
        double flat = j.width * 0.5 + 4.0;
        double n = j.noise.get(x * 0.055, z * 0.055) * 1.6 + j.noise.get(x * 0.17 + 40.0, z * 0.17) * 0.7;
        double out = Math.max(0.0, far - flat);
        double k = Math.min(1.0, out / 5.0);
        double slope = Math.max(0.0, far - 22.0);
        // two sides of the trench are walls, the other two open further away
        double wall = slope * slope * 0.085 * (0.55 + 0.45 * Math.abs(Math.cos(Math.atan2(z - (j.platform.getZ() + j.width * 0.5), x - (j.platform.getX() + j.width * 0.5)))));
        double terrace = Math.floor((wall + n * 0.7) / 3.0) * 3.0;
        return -1 + (int) Math.round(n * k + (wall > 3.0 ? terrace : wall));
    }

    private static void column(ServerLevel level, Job j, int x, int z, double far) {
        int top = j.platform.getY() + Math.min(46, ground(j, x, z, far));
        int bottom = j.platform.getY() - 7;
        double m = j.noise.get(x * 0.09 + 90.0, z * 0.09 - 30.0);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, 0, z);
        boolean under = x >= j.platform.getX() - 1 && z >= j.platform.getZ() - 1 && x <= j.platform.getX() + j.width && z <= j.platform.getZ() + j.width;
        if (under) {
            // the platform itself lies on it
            top = j.platform.getY() - 1;
        }
        for (int y = bottom; y <= top; y++) {
            p.setY(y);
            int d = top - y;
            BlockState s;
            if (d == 0) {
                s = m > 0.35 ? Blocks.TUFF.defaultBlockState() : m > 0.0 ? Blocks.GRAVEL.defaultBlockState() : m > -0.4 ? Blocks.MUD.defaultBlockState()
                        : Blocks.CLAY.defaultBlockState();
                if (far > 24.0) {
                    s = m > 0.2 ? Blocks.BLACKSTONE.defaultBlockState() : m > -0.25 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.SMOOTH_BASALT.defaultBlockState();
                }
            } else {
                s = d > 3 ? Blocks.DEEPSLATE.defaultBlockState() : m > 0.0 ? Blocks.TUFF.defaultBlockState() : Blocks.SMOOTH_BASALT.defaultBlockState();
            }
            level.setBlock(p, s, Hull.QUIET);
        }
    }

    private static int top(ServerLevel level, Job j, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, j.platform.getY() + 46, z);
        while (p.getY() > j.platform.getY() - 8 && (level.getBlockState(p).isAir() || !level.getFluidState(p).isEmpty())) {
            p.move(Direction.DOWN);
        }
        return p.getY();
    }

    /** Chimneys, bones, glowing things, the flag. */
    private static void dress(ServerLevel level, Job j) {
        RandomSource r = j.random;
        double cx = j.platform.getX() + j.width * 0.5;
        double cz = j.platform.getZ() + j.width * 0.5;
        double near = j.width * 0.5 + 5.0;
        for (int i = 0; i < 5; i++) {
            double a = i * Mth.TWO_PI / 5.0 + r.nextDouble() * 0.7;
            double far = near + 2.0 + r.nextDouble() * 9.0;
            chimney(level, j, Mth.floor(cx + Math.cos(a) * far), Mth.floor(cz + Math.sin(a) * far), 3 + r.nextInt(5));
        }
        whale(level, j, r, cx, cz, near + 7.0);
        for (int i = 0; i < 90; i++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            double far = near - 2.0 + r.nextDouble() * (R - near - 2.0);
            int x = Mth.floor(cx + Math.cos(a) * far);
            int z = Mth.floor(cz + Math.sin(a) * far);
            int y = top(level, j, x, z) + 1;
            BlockPos p = new BlockPos(x, y, z);
            if (!level.getBlockState(p).is(Blocks.WATER)) {
                continue;
            }
            switch (r.nextInt(6)) {
                case 0, 1 -> level.setBlock(p, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 1 + r.nextInt(4)).setValue(SeaPickleBlock.WATERLOGGED, true), Hull.QUIET);
                case 2 -> level.setBlock(p.below(), Blocks.MAGMA_BLOCK.defaultBlockState(), Hull.QUIET);
                case 3 -> {
                    // tube worms: a tuft of white and red
                    for (int k = 0; k < 4; k++) {
                        BlockPos q = p.offset(r.nextInt(3) - 1, 0, r.nextInt(3) - 1);
                        if (level.getBlockState(q).is(Blocks.WATER) && !level.getBlockState(q.below()).is(Blocks.WATER)) {
                            level.setBlock(q, Blocks.QUARTZ_PILLAR.defaultBlockState(), Hull.QUIET);
                            level.setBlock(q.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Hull.QUIET);
                        }
                    }
                }
                case 4 -> level.setBlock(p, Blocks.DEAD_FIRE_CORAL_FAN.defaultBlockState(), Hull.QUIET);
                default -> level.setBlock(p.below(), Blocks.DEEPSLATE_COAL_ORE.defaultBlockState(), Hull.QUIET);
            }
        }
        flag(level, j);
    }

    private static void chimney(ServerLevel level, Job j, int x, int z, int height) {
        int y = top(level, j, x, z);
        for (int k = 0; k <= height; k++) {
            double wide = 1.7 * (1.0 - k / (height + 2.0)) + 0.5;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx * dx + dz * dz <= wide * wide) {
                        boolean core = dx == 0 && dz == 0;
                        BlockState s = core && k == height ? Blocks.MAGMA_BLOCK.defaultBlockState()
                                : j.random.nextInt(7) == 0 ? Blocks.MAGMA_BLOCK.defaultBlockState()
                                : j.random.nextInt(3) == 0 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.BASALT.defaultBlockState();
                        level.setBlock(new BlockPos(x + dx, y + k, z + dz), s, Hull.QUIET);
                    }
                }
            }
        }
        for (int k = height + 1; k < height + 22; k++) {
            BlockPos p = new BlockPos(x, y + k, z);
            if (!level.getBlockState(p).is(Blocks.WATER)) {
                break;
            }
            level.setBlock(p, Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, false), Hull.QUIET);
        }
    }

    /** The skeleton of a whale, half buried: the spine, the ribs, the skull. */
    private static void whale(ServerLevel level, Job j, RandomSource r, double cx, double cz, double far) {
        double a = r.nextDouble() * Mth.TWO_PI;
        int x0 = Mth.floor(cx + Math.cos(a) * far);
        int z0 = Mth.floor(cz + Math.sin(a) * far);
        // along the direction that keeps it at the same distance from the house
        boolean alongX = Math.abs(Math.sin(a)) > Math.abs(Math.cos(a));
        BlockState spine = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
        BlockState up = Blocks.BONE_BLOCK.defaultBlockState();
        BlockState across = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, alongX ? Direction.Axis.Z : Direction.Axis.X);
        int y = top(level, j, x0, z0) + 1;
        for (int i = -8; i <= 8; i++) {
            int x = x0 + (alongX ? i : 0);
            int z = z0 + (alongX ? 0 : i);
            int g = top(level, j, x, z);
            int back = Math.max(g + 1, y + (Math.abs(i) < 6 ? 3 : 2) - Math.max(0, i - 4) / 2);
            put(level, new BlockPos(x, back, z), spine);
            if (i % 2 == 0 && Math.abs(i) <= 6) {
                int rib = Math.abs(i) <= 2 ? 3 : 2;
                for (int side = -1; side <= 1; side += 2) {
                    for (int k = 1; k <= rib; k++) {
                        put(level, new BlockPos(x + (alongX ? 0 : side * k), back, z + (alongX ? side * k : 0)), across);
                    }
                    for (int k = 1; k <= 3; k++) {
                        put(level, new BlockPos(x + (alongX ? 0 : side * rib), back - k, z + (alongX ? side * rib : 0)), up);
                    }
                }
            }
            if (i == -8) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        put(level, new BlockPos(x + (alongX ? -1 : dx), back + dy, z + (alongX ? dx : -1)), up);
                    }
                }
            }
        }
    }

    private static void put(ServerLevel level, BlockPos p, BlockState s) {
        if (level.getBlockState(p).is(Blocks.WATER)) {
            level.setBlock(p, s, Hull.QUIET);
        }
    }

    /** In front of the platform: a post with a banner and the depth. */
    private static void flag(ServerLevel level, Job j) {
        int x = j.platform.getX() + j.width / 2;
        int z = j.platform.getZ() - 3;
        int y = top(level, j, x, z);
        BlockPos p = new BlockPos(x, y, z);
        level.setBlock(p, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Hull.QUIET);
        level.setBlock(p.above(), Blocks.SEA_LANTERN.defaultBlockState(), Hull.QUIET);
        for (int side = -1; side <= 1; side += 2) {
            level.setBlock(p.offset(side, 0, 0), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Hull.QUIET);
            level.setBlock(p.offset(side, 1, 0), Blocks.BANNER.pick(side < 0 ? DyeColor.LIGHT_BLUE : DyeColor.ORANGE).defaultBlockState(), Hull.QUIET);
        }
        BlockPos s = p.above(2);
        // rotation 0 looks south, at the house
        level.setBlock(s, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0).setValue(StandingSignBlock.WATERLOGGED, true), Hull.QUIET);
        if (level.getBlockEntity(s) instanceof SignBlockEntity sign) {
            com.ondate.scenario.Scenario sc = com.ondate.scenario.Scenarios.get(AbyssData.get(level.getServer()).scenario);
            String name = sc == null || sc.abyss() == null ? "" : sc.abyss().bottomName();
            List<Component> lines = List.of(Component.literal(name), Component.literal(metres(j.depth)), Component.translatable("ondate.abyss.sign"), Component.empty());
            sign.setText(new SignText(lines, lines, DyeColor.WHITE, true), SignTextSlot.FRONT);
            sign.setWaxed(true);
            level.sendBlockUpdated(s, level.getBlockState(s), level.getBlockState(s), Block.UPDATE_CLIENTS);
        }
    }

    /** "10.935 m". */
    static String metres(double m) {
        return String.format(java.util.Locale.ITALY, "%,d m", Math.round(m));
    }

    /** The mud that rises when the platform touches down. */
    static void dust(ServerLevel level, AbyssData d) {
        BlockState mud = Blocks.MUD.defaultBlockState();
        for (int i = 0; i < 90; i++) {
            double a = i * Mth.TWO_PI / 90.0;
            double half = d.width * 0.5 + 0.8;
            double k = half / Math.max(Math.abs(Math.cos(a)), Math.abs(Math.sin(a)));
            Vec3 c = Platforms.centre(d.deep, d.width);
            double x = c.x + Math.cos(a) * k;
            double z = c.z + Math.sin(a) * k;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, mud), true, false, x, c.y, z, 6, 0.4, 0.5, 0.4, 0.1);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, false, x, c.y + 0.2, z, 0, Math.cos(a) * 0.09, 0.02, Math.sin(a) * 0.09, 1.0);
            level.sendParticles(ParticleTypes.BUBBLE, true, false, x, c.y, z, 3, 0.3, 0.3, 0.3, 0.1);
        }
    }

    /** No fireworks down there: glowing sparks that spread in the water, in the colours of a party. */
    static void fireworks(ServerLevel level, AbyssData d) {
        RandomSource r = level.getRandom();
        Vec3 c = Platforms.centre(d.deep, d.width);
        double a = r.nextDouble() * Mth.TWO_PI;
        double far = d.width * 0.5 + 3.0 + r.nextDouble() * 8.0;
        double x = c.x + Math.cos(a) * far;
        double y = c.y + 3.0 + r.nextDouble() * 9.0;
        double z = c.z + Math.sin(a) * far;
        int[] palette = {0xFF5A3C, 0xFFD23C, 0x4CF08C, 0x3CC8FF, 0xFF5AC8, 0xF4F4FF};
        int colour = palette[r.nextInt(palette.length)];
        level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(colour, 2.2F), true, false, x, y, z, 60, 1.3, 1.3, 1.3, 0.0);
        level.sendParticles(ParticleTypes.GLOW, true, false, x, y, z, 40, 1.0, 1.0, 1.0, 0.4);
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, true, false, x, y, z, 20, 1.0, 1.0, 1.0, 0.2);
        level.playSound(null, x, y, z, r.nextBoolean() ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.AMBIENT, 2.0F, 0.7F);
    }
}
