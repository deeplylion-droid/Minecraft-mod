package com.naufraghi.world;

import static com.naufraghi.world.Islands.DETAIL_FLAGS;
import static com.naufraghi.world.Islands.TAU;
import static com.naufraghi.world.Islands.angDiff;
import static com.naufraghi.world.Islands.fbm;
import static com.naufraghi.world.Islands.hash01;
import static com.naufraghi.world.Islands.surface;
import static com.naufraghi.world.Islands.vnoise;

import com.naufraghi.Naufraghi;
import com.naufraghi.raft.ClamSpawner;
import com.naufraghi.world.Islands.Col;
import com.naufraghi.world.Islands.Job;
import com.naufraghi.world.Islands.Kind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.AquaticFeatures;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.data.worldgen.features.VegetationFeatures;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The four islands of 2.1, raised by {@link Islands} like the first three (their ground a slice per tick,
 * then their details one step per tick). Shapes and blocks are pure functions of the island's seed, so the
 * chart draws them from the same numbers that built them.
 *
 * <ul>
 *   <li><b>Atoll</b>: a ring of low sandy islets with palms round a shallow lagoon, a reef outside, two
 *   passes for a raft; off its middle a blue hole thirty blocks deep, a shelf with giant clams round its
 *   mouth, and the sunken temple on its floor.</li>
 *   <li><b>Lighthouse</b>: a steep rock with a flat top where the old lighthouse and the keeper's cottage
 *   stand, a path cut in the rock down to a cove with a jetty, rocks like teeth in the sea all round.</li>
 *   <li><b>Graveyard</b>: shoals, sand bars, a few cays and black rocks that wrecked seven ships; the boats
 *   lie on beds of sand at the depth each needs.</li>
 *   <li><b>Jungle</b>: a green mountain with a terrace on one side; a river crosses it from a spring and
 *   falls from the cliff into a cove that opens to the sea, and behind the waterfall is the pirates'
 *   hideout.</li>
 * </ul>
 */
final class Isles {
    private Isles() {
    }

    // ---------------------------------------------------------------- dispatch

    static @Nullable Col shape(Kind k, long s, int sea, double dx, double dz) {
        return switch (k) {
            case ATOLL -> atoll(s, sea, dx, dz);
            case LIGHTHOUSE -> lighthouse(s, sea, dx, dz);
            case GRAVEYARD -> graveyard(s, sea, dx, dz);
            case JUNGLE -> jungle(s, sea, dx, dz);
            default -> null;
        };
    }

    static BlockState block(Kind k, long s, Col col, int sea, int x, int y, int z) {
        return switch (k) {
            case ATOLL -> atollBlock(s, col, x, y, z);
            case LIGHTHOUSE -> lighthouseBlock(s, col, sea, x, y, z);
            case GRAVEYARD -> graveyardBlock(s, col, sea, x, y, z);
            default -> jungleBlock(s, col, sea, x, y, z);
        };
    }

    /** One step of an island's details; true when there are no more. */
    static boolean details(Islands islands, ServerLevel level, Job j, long s, int step) {
        switch (j.kind) {
            case ATOLL -> {
                switch (step) {
                    case 0 -> corals(level, j, s);
                    case 1 -> atollPalms(level, j, s);
                    case 2 -> clams(level, j, s);
                    case 3 -> IsleBuildings.temple(level, j, s);
                    case 4 -> plants(level, j, s);
                    case 5 -> islands.biome(level, j, s, ATOLL_BIOME, col -> col.zone() != A_SEA || col.top() >= level.getSeaLevel() - 7);
                    default -> {
                        return true;
                    }
                }
            }
            case LIGHTHOUSE -> {
                switch (step) {
                    case 0 -> IsleBuildings.lighthouse(level, j, s);
                    case 1 -> lighthousePath(level, j, s);
                    case 2 -> jetty(level, j, s);
                    case 3 -> plants(level, j, s);
                    default -> {
                        return true;
                    }
                }
            }
            case GRAVEYARD -> {
                if (step < FLEET.length) {
                    IsleBuildings.boat(level, j, s, step);
                    return false;
                }
                switch (step - FLEET.length) {
                    case 0 -> cays(level, j, s);
                    case 1 -> plants(level, j, s);
                    case 2 -> islands.biome(level, j, s, GRAVEYARD_BIOME, col -> col.d() < 1.12);
                    default -> {
                        return true;
                    }
                }
            }
            case JUNGLE -> {
                switch (step) {
                    case 0 -> IsleBuildings.hideout(level, j, s);
                    case 1 -> waterfall(level, j, s);
                    case 2 -> weather(level, j, s);
                    case 3 -> jungleTrees(level, j, s, true);
                    case 4 -> jungleTrees(level, j, s, false);
                    case 5 -> undergrowth(level, j, s);
                    case 6 -> plants(level, j, s);
                    case 7 -> junglePalms(level, j, s);
                    case 8 -> parrots(level, j, s);
                    case 9 -> islands.biome(level, j, s, Biomes.JUNGLE, col -> col.zone() != J_SEA);
                    default -> {
                        return true;
                    }
                }
            }
            default -> {
                return true;
            }
        }
        return false;
    }

    static final ResourceKey<Biome> ATOLL_BIOME = ResourceKey.create(Registries.BIOME, Naufraghi.id("atollo"));
    static final ResourceKey<Biome> GRAVEYARD_BIOME = ResourceKey.create(Registries.BIOME, Naufraghi.id("cimitero"));

    // ---------------------------------------------------------------- small maths

    static double smooth(double t) {
        t = Mth.clamp(t, 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    private static BlockState pick(double h, Block... blocks) {
        return blocks[Math.min(blocks.length - 1, (int) (h * blocks.length))].defaultBlockState();
    }

    private static final Block[] CORAL = {Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK,
            Blocks.HORN_CORAL_BLOCK};
    private static final Block[] DEAD_CORAL = {Blocks.DEAD_TUBE_CORAL_BLOCK, Blocks.DEAD_BRAIN_CORAL_BLOCK, Blocks.DEAD_BUBBLE_CORAL_BLOCK,
            Blocks.DEAD_FIRE_CORAL_BLOCK, Blocks.DEAD_HORN_CORAL_BLOCK};
    private static final Block[] CORAL_PLANTS = {Blocks.TUBE_CORAL, Blocks.BRAIN_CORAL, Blocks.BUBBLE_CORAL, Blocks.FIRE_CORAL, Blocks.HORN_CORAL,
            Blocks.TUBE_CORAL_FAN, Blocks.BRAIN_CORAL_FAN, Blocks.BUBBLE_CORAL_FAN, Blocks.FIRE_CORAL_FAN, Blocks.HORN_CORAL_FAN};

    // ================================================================= the atoll

    static final int A_SEA = 60, A_REEF = 61, A_MOTU = 62, A_BEACH = 63, A_PASS = 64, A_LAGOON = 65, A_HEAD = 66, A_SHELF = 67, A_HOLE = 68;
    /** The blue hole: its shaft's radius, the depth of its floor (blocks under the sea), the shelf round its mouth. */
    static final double HOLE_R = 18.0, SHELF_W = 4.5;
    static final int HOLE_FLOOR = 31, SHELF_D = 9;

    /** The blue hole's middle, from the island's (a little off centre, as they are). */
    static double[] holeCentre(long s) {
        double a = hash01(s, 21, 0) * TAU;
        double r = Kind.ATOLL.radius * 0.08;
        return new double[]{Math.cos(a) * r, Math.sin(a) * r};
    }

    /** The two passes through the ring, where a raft gets into the lagoon. */
    static double[] passes(long s) {
        double p0 = hash01(s, 22, 0) * TAU;
        return new double[]{p0, p0 + 2.3 + 0.8 * hash01(s, 23, 0)};
    }

    static @Nullable Col atoll(long s, int sea, double dx, double dz) {
        int radius = Kind.ATOLL.radius;
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r > radius * Kind.ATOLL.reach + 4) {
            return null;
        }
        double theta = Math.atan2(dz, dx);
        double c = Math.cos(theta);
        double sn = Math.sin(theta);
        double ring = radius * (0.86 + 0.04 * vnoise(s + 1, c * 1.6, sn * 1.6));
        double half = radius * (0.10 + 0.04 * vnoise(s + 2, c * 2.3, sn * 2.3));
        double across = (r - ring) / half;
        double[] h = holeCentre(s);
        double hx = dx - h[0];
        double hz = dz - h[1];
        double hr = Math.sqrt(hx * hx + hz * hz);
        double ht = Math.atan2(hz, hx);
        double hole = HOLE_R + 0.5 + 0.9 * vnoise(s + 4, Math.cos(ht) * 2.0, Math.sin(ht) * 2.0);
        if (hr < hole) {
            return new Col(sea - HOLE_FLOOR, A_HOLE, hr / hole, across, ht, Col.DRY, true);
        }
        double shelf = hole + SHELF_W + 1.2 * vnoise(s + 5, Math.cos(ht) * 3.0, Math.sin(ht) * 3.0);
        if (hr < shelf) {
            return new Col(sea - SHELF_D + (hr > shelf - 1.0 ? 1 : 0), A_SHELF, (hr - hole) / (shelf - hole), across, ht, Col.DRY, true);
        }
        if (across < -1.0) {
            // the lagoon: shallow by the islets, four or five deep in the middle, a few coral heads
            double t = Math.min(1.0, (-1.0 - across) / 0.7);
            int floor = sea - 1 - (int) Math.round(t * (3.0 + 0.8 * fbm(s + 6, dx / 9.0, dz / 9.0, 2)));
            if (hr < shelf + 3.0) {
                floor = Math.min(floor, sea - 5); // the lagoon deepens at the shelf's edge
            }
            if (t > 0.6 && hr > shelf + 3.0 && vnoise(s + 7, dx / 5.0, dz / 5.0) > 0.62) {
                return new Col(Math.max(floor + 2, sea - 3), A_HEAD, t, across, theta, Col.DRY, true);
            }
            return new Col(Math.min(floor, sea - 2), A_LAGOON, t, across, theta, Col.DRY, true);
        }
        if (across <= 1.0) {
            for (double p : passes(s)) {
                if (angDiff(theta, p) * r < 3.2 + 0.8 * vnoise(s + 8, r / 4.0, p)) {
                    return new Col(sea - 4, A_PASS, 0.0, across, theta, Col.DRY, true);
                }
            }
            double motu = vnoise(s + 3, c * 2.8, sn * 2.8);
            double q = 1.0 - across * across;
            if (motu > -0.3 && q > 0.12) {
                int top = Math.max(sea, sea + (int) Math.floor(q * 2.4 + 0.5 * vnoise(s + 9, dx / 4.0, dz / 4.0)));
                return new Col(top, q > 0.55 && motu > 0.05 ? A_MOTU : A_BEACH, q, across, theta);
            }
            return new Col(sea - 2, A_REEF, q, across, theta, Col.DRY, true); // the reef flat between the islets
        }
        double out = r - ring - half;
        if (out < 3.0) {
            return new Col(sea - 2, A_REEF, 0.0, across, theta);
        }
        int top = sea - 3 - (int) Math.round((out - 3.0) * 1.1 + 2.0 * vnoise(s + 10, c * 9.0, sn * 9.0) * Math.min(1.0, out / 8.0));
        return new Col(top, A_SEA, 0.0, across, theta);
    }

    private static BlockState atollBlock(long s, Col c, int x, int y, int z) {
        int depth = c.top() - y;
        double n = vnoise(s + 12, x / 4.0, z / 4.0);
        double h = hash01(s + 13, x, y * 31 + z);
        switch (c.zone()) {
            case A_MOTU, A_BEACH -> {
                if (depth == 0 && c.zone() == A_MOTU && c.u() > 0.8 && n > -0.25) {
                    return Blocks.GRASS_BLOCK.defaultBlockState();
                }
                if (depth <= 1 && c.zone() == A_MOTU && c.u() > 0.8 && n > -0.25) {
                    return Blocks.DIRT.defaultBlockState();
                }
                if (depth <= 3) {
                    return Blocks.SAND.defaultBlockState();
                }
                if (depth <= 6) {
                    return Blocks.SANDSTONE.defaultBlockState();
                }
            }
            case A_REEF -> {
                if (depth == 0) {
                    return h < 0.3 ? pick(hash01(s + 14, x, z), CORAL) : h < 0.5 ? pick(hash01(s + 15, x, z), DEAD_CORAL)
                            : h < 0.62 ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState();
                }
                if (depth <= 2) {
                    return Blocks.SANDSTONE.defaultBlockState();
                }
            }
            case A_HEAD -> {
                if (depth <= 1) {
                    return pick(hash01(s + 14, x, z), CORAL);
                }
                if (depth <= 3) {
                    return Blocks.SAND.defaultBlockState();
                }
            }
            case A_LAGOON, A_PASS, A_SHELF, A_HOLE -> {
                if (depth <= 2) {
                    return n > 0.62 && c.zone() != A_HOLE ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState();
                }
                if (depth <= 5) {
                    return Blocks.SANDSTONE.defaultBlockState();
                }
            }
            case A_SEA -> {
                if (depth == 0) {
                    return n > 0.3 ? Blocks.SAND.defaultBlockState() : n > -0.2 ? Blocks.GRAVEL.defaultBlockState()
                            : pick(hash01(s + 15, x, z), DEAD_CORAL);
                }
                if (depth <= 2) {
                    return Blocks.SAND.defaultBlockState();
                }
            }
            default -> {
            }
        }
        // the old reef under it all: pale limestone (calcite), stone, a little diorite
        double k = vnoise(s + 16, x / 6.0 + y / 8.0, z / 6.0 - y / 10.0);
        return k > 0.3 ? Blocks.CALCITE.defaultBlockState() : k < -0.5 ? Blocks.DIORITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
    }

    /** The reef's coral: whole coral trees on the coral heads, the outer slope and the hole's shelf (never where a raft goes). */
    private static void corals(ServerLevel level, Job j, long s) {
        Holder<Feature> reef = Islands.tree(level, AquaticFeatures.WARM_OCEAN_VEGETATION);
        Holder<Feature> pickles = Islands.tree(level, AquaticFeatures.SEA_PICKLE);
        if (reef == null) {
            return;
        }
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int box = Kind.ATOLL.box();
        int grown = 0;
        for (int gx = -box; gx <= box; gx += 3) {
            for (int gz = -box; gz <= box; gz += 3) {
                int dx = gx + (int) Math.round((hash01(s + 60, gx, gz) - 0.5) * 2.0);
                int dz = gz + (int) Math.round((hash01(s + 61, gx, gz) - 0.5) * 2.0);
                Col col = atoll(s, sea, dx, dz);
                if (col == null) {
                    continue;
                }
                double chance = switch (col.zone()) {
                    case A_HEAD -> 0.85;
                    case A_SHELF -> 0.22;
                    case A_SEA -> col.top() > sea - 16 && col.top() < sea - 5 ? 0.3 : 0.0;
                    default -> 0.0;
                };
                if (hash01(s + 62, gx, gz) >= chance) {
                    continue;
                }
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
                if (at.getY() >= sea - 1 || !level.getBlockState(at).is(Blocks.WATER) || !level.getBlockState(at.above()).is(Blocks.WATER)) {
                    continue;
                }
                Holder<Feature> f = pickles != null && hash01(s + 63, gx, gz) < 0.15 ? pickles : reef;
                if (f.value().place(level, level.getChunkSource().getGenerator(), RandomSource.create(s ^ at.asLong()), at)) {
                    grown++;
                }
            }
        }
        Naufraghi.LOGGER.info("{} corals grew on the atoll", grown);
    }

    /** A dozen palms on the islets, a few leaning out over the lagoon. */
    private static void atollPalms(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int radius = Kind.ATOLL.radius;
        List<BlockPos> palms = new ArrayList<>();
        for (int n = 0; n < 240 && palms.size() < 14; n++) {
            double a = hash01(s, 300 + n, 1) * TAU;
            double rr = radius * (0.76 + 0.2 * hash01(s, 300 + n, 2));
            int dx = (int) Math.round(Math.cos(a) * rr);
            int dz = (int) Math.round(Math.sin(a) * rr);
            Col col = atoll(s, sea, dx, dz);
            if (col == null || col.zone() != A_MOTU && col.zone() != A_BEACH || col.top() < sea + 1) {
                continue;
            }
            BlockPos ground = new BlockPos(c.getX() + dx, surface(level, c.getX() + dx, c.getZ() + dz), c.getZ() + dz);
            boolean near = false;
            for (BlockPos o : palms) {
                near |= o.distSqr(ground) < 36;
            }
            if (near || !level.getBlockState(ground).getFluidState().isEmpty() || !level.getBlockState(ground.above()).isAir()) {
                continue;
            }
            if (!level.getBlockState(ground).is(Blocks.SAND)) {
                level.setBlock(ground, Blocks.SAND.defaultBlockState(), DETAIL_FLAGS);
            }
            if (PalmGrower.place(level, ground.above(), RandomSource.create(s ^ ground.asLong()), 0.4F, false)) {
                palms.add(ground);
            }
        }
        Naufraghi.LOGGER.info("{} palms grew on the atoll", palms.size());
    }

    /** Three giant clams on the shelf round the blue hole: the pearls the temple's door wants are there. */
    private static void clams(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        double[] h = holeCentre(s);
        int made = 0;
        for (int i = 0; i < 24 && made < 3; i++) {
            double a = hash01(s, 330, 0) * TAU + made * TAU / 3.0 + (i / 3) * 0.37;
            double rr = HOLE_R + 2.6;
            int dx = (int) Math.round(h[0] + Math.cos(a) * rr);
            int dz = (int) Math.round(h[1] + Math.sin(a) * rr);
            Col col = atoll(s, sea, dx, dz);
            if (col == null || col.zone() != A_SHELF) {
                continue;
            }
            int x = c.getX() + dx;
            int z = c.getZ() + dz;
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
            if (!level.getBlockState(at).is(Blocks.WATER) || !level.getBlockState(at.above()).is(Blocks.WATER)) {
                continue;
            }
            float yaw = (float) (Mth.atan2(-(h[0] - dx), h[1] - dz) * Mth.RAD_TO_DEG);
            if (ClamSpawner.spawn(level, Vec3.atBottomCenterOf(at), yaw) != null) {
                made++;
            }
        }
        Naufraghi.LOGGER.info("{} giant clams on the atoll's shelf", made);
    }

    // ================================================================= the lighthouse

    static final int L_SEA = 80, L_SHORE = 81, L_SLOPE = 82, L_TOP = 83, L_TOOTH = 84, L_COVE = 85, L_TOWER = 86;
    /** The flat top's height over the sea (the lighthouse's platform is laid on it) and its radius, in radii. */
    static final int TOP_H = 15;
    static final double TOP_R = 0.66;

    /** Where the cove with the landing and the jetty is. */
    static double landingAngle(long s) {
        return hash01(s, 31, 0) * TAU;
    }

    /** Which way round the path climbs from the cove (+1 or -1), and how far round (radians). */
    static double pathTurn(long s) {
        return (hash01(s, 33, 0) < 0.5 ? 1.0 : -1.0) * 1.75;
    }

    /** Six rocks like teeth in the sea round it (none in front of the cove): the reason for a lighthouse. */
    private static @Nullable Col tooth(long s, int sea, double dx, double dz) {
        int radius = Kind.LIGHTHOUSE.radius;
        for (int i = 0; i < 6; i++) {
            double a = hash01(s, 34 + i, 1) * TAU;
            if (angDiff(a, landingAngle(s)) < 0.7) {
                continue;
            }
            double r = radius * (1.18 + 0.3 * hash01(s, 34 + i, 2));
            double size = 1.4 + 1.6 * hash01(s, 34 + i, 3);
            double dd = Math.hypot(dx - Math.cos(a) * r, dz - Math.sin(a) * r) / size;
            if (dd < 1.0) {
                int top = sea - 1 + (int) Math.round((1.0 - dd * dd) * (2.0 + 3.5 * hash01(s, 34 + i, 4)));
                return new Col(top, L_TOOTH, 1.0 - dd, dd, a);
            }
        }
        return null;
    }

    static @Nullable Col lighthouse(long s, int sea, double dx, double dz) {
        int radius = Kind.LIGHTHOUSE.radius;
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r > radius * Kind.LIGHTHOUSE.reach + 4) {
            return null;
        }
        double theta = Math.atan2(dz, dx);
        Col tooth = tooth(s, sea, dx, dz);
        if (tooth != null) {
            return tooth;
        }
        double d = r / radius + 0.07 * fbm(s, dx / 9.0, dz / 9.0, 3) * Math.min(1.0, r / (radius * 0.7));
        if (d < TOP_R) {
            return new Col(sea + TOP_H, r < 4.5 ? L_TOWER : L_TOP, 1.0, d, theta);
        }
        if (d < 1.0) {
            double u = (d - TOP_R) / (1.0 - TOP_R); // 0 at the top's edge, 1 at the shore
            double h = TOP_H * (1.0 - Math.pow(u, 2.2)) + 6.0 * u * (1.0 - u) * vnoise(s + 2, dx / 4.0, dz / 4.0);
            // the cove of the landing: a little shingle beach down by the sea
            double cove = Math.max(0.0, 1.0 - angDiff(theta, landingAngle(s)) / 0.42);
            if (cove > 0.0 && u > 0.45) {
                h = Mth.lerp(cove * Math.min(1.0, (u - 0.45) / 0.2), h, 1.0 + Math.max(0.0, 0.8 - u) * 10.0);
            }
            int top = sea + Math.max(0, (int) Math.round(h));
            return new Col(top, cove > 0.3 && u > 0.7 ? L_COVE : u > 0.85 ? L_SHORE : L_SLOPE, u, d, theta);
        }
        int top = sea - 2 - (int) Math.round((d - 1.0) * 30.0 + 1.5 * vnoise(s + 3, dx / 5.0, dz / 5.0));
        return new Col(top, L_SEA, 0.0, d, theta);
    }

    private static BlockState lighthouseBlock(long s, Col c, int sea, int x, int y, int z) {
        int depth = c.top() - y;
        double n = vnoise(s + 12, x / 4.0, z / 4.0);
        double h = hash01(s + 13, x, y * 31 + z);
        switch (c.zone()) {
            case L_TOP, L_TOWER -> {
                if (depth == 0) {
                    return n > 0.5 ? Blocks.GRAVEL.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
                }
                if (depth <= 2) {
                    return Blocks.DIRT.defaultBlockState();
                }
            }
            case L_SLOPE -> {
                if (depth == 0 && c.u() < 0.45 && n > -0.1) {
                    return Blocks.GRASS_BLOCK.defaultBlockState();
                }
                if (depth == 0 && h < 0.12) {
                    return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                }
            }
            case L_COVE -> {
                if (depth <= 1) {
                    return n > 0.0 ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState();
                }
            }
            case L_SHORE, L_TOOTH -> {
                if (depth == 0 && y <= sea && h < 0.25) {
                    return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                }
            }
            case L_SEA -> {
                if (depth == 0) {
                    return n > 0.2 ? Blocks.GRAVEL.defaultBlockState() : n > -0.3 ? Blocks.STONE.defaultBlockState() : Blocks.SAND.defaultBlockState();
                }
            }
            default -> {
            }
        }
        // granite in thick tilted beds, with stone and a little andesite
        double k = vnoise(s + 14, x / 7.0 + y / 5.0, z / 7.0);
        double band = Math.sin((y + x * 0.25 + z * 0.15) * 0.55 + 2.0 * k);
        return band > 0.25 ? Blocks.GRANITE.defaultBlockState() : band < -0.65 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
    }

    /** The path's points, from the cove (t = 0) to the top's edge (t = 1): where it is round the rock and how high it walks. */
    static double[] pathPoint(long s, double t) {
        int radius = Kind.LIGHTHOUSE.radius;
        double a = landingAngle(s) + pathTurn(s) * t;
        // it keeps to where the rock is about its own height, so it is cut in only a little
        double walk = 2.0 + (TOP_H - 1.0) * t;
        double u = Math.sqrt(Math.max(0.0, 1.0 - (walk - 1.0) / TOP_H));
        double rr = radius * (TOP_R + (1.0 - TOP_R) * u) - 1.2;
        rr = Math.min(rr, radius * 0.93);
        return new double[]{Math.cos(a) * rr, Math.sin(a) * rr, walk};
    }

    /** The path cut in the rock from the cove up to the top: two blocks wide, half a block a step, a few posts on the outer side. */
    private static void lighthousePath(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
        BlockState mossy = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        BlockState slab = Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState mossySlab = Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        long lastCell = Long.MIN_VALUE;
        int cells = 0;
        for (int i = 0; i <= 600; i++) {
            double t = i / 600.0;
            double[] p = pathPoint(s, t);
            double len = Math.hypot(p[0], p[1]);
            for (int w = 0; w < 2; w++) {
                // the tread and the cell beside it, outwards
                double f = (len + w) / len;
                int x = c.getX() + Mth.floor(p[0] * f + 0.5);
                int z = c.getZ() + Mth.floor(p[1] * f + 0.5);
                long cell = BlockPos.asLong(x, 0, z) * 2 + w;
                if (w == 0 && cell == lastCell) {
                    break;
                }
                if (w == 0) {
                    lastCell = cell;
                    cells++;
                }
                int half = (int) Math.round(p[2] * 2.0);
                int solidTop = sea + (half >> 1) - 1;
                boolean slabbed = (half & 1) == 1;
                // fill under it, clear over it
                int ground = surface(level, x, z);
                for (int y = Math.min(ground, solidTop) - 1; y <= solidTop; y++) {
                    BlockPos q = new BlockPos(x, y, z);
                    if (y > ground || y == solidTop) {
                        level.setBlock(q, hash01(s + 40, x, y * 7 + z) < 0.25 ? mossy : cobble, DETAIL_FLAGS);
                    }
                }
                int clearFrom = solidTop + 1;
                if (slabbed) {
                    level.setBlock(new BlockPos(x, solidTop + 1, z), hash01(s + 41, x, z) < 0.25 ? mossySlab : slab, DETAIL_FLAGS);
                    clearFrom = solidTop + 2;
                }
                // three blocks of room over it; where it is cut deep into the rock, open to the sky (a trench, not a tunnel)
                int clearTo = Math.max(clearFrom + 2, Math.min(ground, clearFrom + 8));
                for (int y = clearFrom; y <= clearTo; y++) {
                    BlockPos q = new BlockPos(x, y, z);
                    if (!level.getBlockState(q).isAir()) {
                        level.setBlock(q, Blocks.AIR.defaultBlockState(), DETAIL_FLAGS);
                    }
                }
                // a post now and then on the drop side, where it falls away
                if (w == 1 && cells % 5 == 0 && t > 0.1 && t < 0.95) {
                    int ox = c.getX() + Mth.floor(p[0] * (len + 2) / len + 0.5);
                    int oz = c.getZ() + Mth.floor(p[1] * (len + 2) / len + 0.5);
                    BlockPos post = new BlockPos(ox, slabbed ? solidTop + 1 : solidTop + 1, oz);
                    if (surface(level, ox, oz) < solidTop - 1 && level.getBlockState(post).isAir()) {
                        for (int y = solidTop; y >= surface(level, ox, oz) + 1 && y > solidTop - 6; y--) {
                            level.setBlock(new BlockPos(ox, y, oz), cobble, DETAIL_FLAGS);
                        }
                        level.setBlock(post, Blocks.SPRUCE_FENCE.defaultBlockState(), DETAIL_FLAGS);
                    }
                }
            }
        }
        Naufraghi.LOGGER.info("The lighthouse's path: {} steps", cells);
    }

    /** The jetty in the cove: a deck of slabs on posts, seven blocks out, a lantern at its end. */
    private static void jetty(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        double a = landingAngle(s);
        Direction out = Direction.getApproximateNearest(Math.cos(a), 0.0, Math.sin(a));
        Direction side = out.getClockWise();
        // the first column of water on the way out of the cove
        BlockPos start = null;
        for (int k = (int) (Kind.LIGHTHOUSE.radius * 0.7); k < Kind.LIGHTHOUSE.radius * 1.4; k++) {
            int x = c.getX() + Mth.floor(Math.cos(a) * k + 0.5);
            int z = c.getZ() + Mth.floor(Math.sin(a) * k + 0.5);
            if (level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) < sea) {
                start = new BlockPos(x, sea, z);
                break;
            }
        }
        if (start == null) {
            Naufraghi.LOGGER.warn("No water for the lighthouse's jetty");
            return;
        }
        BlockState deck = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState post = Blocks.SPRUCE_FENCE.defaultBlockState();
        for (int i = -1; i < 8; i++) {
            for (int w = 0; w <= 1; w++) {
                BlockPos p = start.relative(out, i).relative(side, w);
                if (i < 0 && !level.getBlockState(p).isAir()) {
                    continue;
                }
                level.setBlock(p, deck, DETAIL_FLAGS);
                if (i >= 0 && i % 3 == 0) {
                    // a post down to the bottom
                    for (int y = sea - 1; y > level.getMinY() && y > sea - 16; y--) {
                        BlockPos q = new BlockPos(p.getX(), y, p.getZ());
                        BlockState here = level.getBlockState(q);
                        if (!here.is(Blocks.WATER) && !here.isAir()) {
                            break;
                        }
                        level.setBlock(q, post.setValue(BlockStateProperties.WATERLOGGED, here.is(Blocks.WATER)), DETAIL_FLAGS);
                    }
                }
            }
        }
        BlockPos end = start.relative(out, 7).relative(side, 2).above();
        level.setBlock(end.below(), Blocks.SPRUCE_FENCE.defaultBlockState(), DETAIL_FLAGS);
        level.setBlock(end, Blocks.SPRUCE_FENCE.defaultBlockState(), DETAIL_FLAGS);
        level.setBlock(end.above(), Blocks.LANTERN.defaultBlockState(), DETAIL_FLAGS);
        Naufraghi.LOGGER.info("The lighthouse's jetty at {}", start.toShortString());
    }

    // ================================================================= the graveyard

    static final int G_SEA = 100, G_FLOOR = 101, G_BAR = 102, G_CAY = 103, G_ROCK = 104, G_BED = 105, G_BOAT = 106;

    /** The boats of the graveyard: the template, the depth of the sand under it (blocks under the sea), the room it needs. */
    enum Boat {
        STEAMER("graveyard_steamer", 13, 13.5),
        SCHOONER("graveyard_schooner", 8, 12.5),
        SLOOP("graveyard_sloop", 7, 9.5),
        ROWBOAT("graveyard_rowboat", 3, 4.5);

        final String template;
        final int depth;
        final double room;

        Boat(String template, int depth, double room) {
            this.template = template;
            this.depth = depth;
            this.room = room;
        }
    }

    /** The seven: one steamer (the spare blade of a propeller is in it), a schooner, two sloops, three rowing boats. */
    static final Boat[] FLEET = {Boat.STEAMER, Boat.SCHOONER, Boat.SLOOP, Boat.SLOOP, Boat.ROWBOAT, Boat.ROWBOAT, Boat.ROWBOAT};

    /** Where a boat lies (from the island's middle) and which way round ({@link net.minecraft.world.level.block.Rotation#ordinal()}). */
    record Site(double x, double z, Boat boat, int turn) {
    }

    private static final Map<Long, Site[]> SITES = Collections.synchronizedMap(new LinkedHashMap<>(8, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Site[]> eldest) {
            return this.size() > 8;
        }
    });

    static Site[] sites(long s) {
        return SITES.computeIfAbsent(s, Isles::makeSites);
    }

    private static Site[] makeSites(long s) {
        int radius = Kind.GRAVEYARD.radius;
        Site[] out = new Site[FLEET.length];
        for (int i = 0; i < FLEET.length; i++) {
            Boat b = FLEET[i];
            Site best = null;
            double bestGap = -1e9;
            for (int t = 0; t < 64; t++) {
                double a = hash01(s, 900 + i, t) * TAU;
                double rr = radius * (0.1 + 0.72 * Math.sqrt(hash01(s, 950 + i, t)));
                double x = Math.cos(a) * rr;
                double z = Math.sin(a) * rr;
                double gap = radius * 1.0 - (rr + b.room);
                for (int k = 0; k < i; k++) {
                    gap = Math.min(gap, Math.hypot(x - out[k].x(), z - out[k].z()) - out[k].boat().room - b.room - 2.5);
                }
                if (gap > bestGap) {
                    bestGap = gap;
                    best = new Site(x, z, b, (int) (hash01(s, 990 + i, t) * 4.0));
                }
                if (gap >= 0.0) {
                    break;
                }
            }
            out[i] = best;
        }
        return out;
    }

    /** Ten black rocks: the teeth that tore the hulls open. */
    private static @Nullable Col rock(long s, int sea, double dx, double dz, Site[] sites) {
        int radius = Kind.GRAVEYARD.radius;
        for (int i = 0; i < 10; i++) {
            double a = hash01(s, 1000 + i, 1) * TAU;
            double rr = radius * (0.15 + 0.9 * hash01(s, 1000 + i, 2));
            double rx = Math.cos(a) * rr;
            double rz = Math.sin(a) * rr;
            double size = 1.2 + 1.8 * hash01(s, 1000 + i, 3);
            double dd = Math.hypot(dx - rx, dz - rz) / size;
            if (dd >= 1.0) {
                continue;
            }
            boolean clear = true;
            for (Site site : sites) {
                clear &= Math.hypot(rx - site.x(), rz - site.z()) > site.boat().room + size + 1.0;
            }
            if (clear) {
                int top = sea - 1 + (int) Math.round((1.0 - dd * dd) * (2.0 + 4.0 * hash01(s, 1000 + i, 4)));
                return new Col(top, G_ROCK, 1.0 - dd, dd, a);
            }
        }
        return null;
    }

    static @Nullable Col graveyard(long s, int sea, double dx, double dz) {
        int radius = Kind.GRAVEYARD.radius;
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r > radius * Kind.GRAVEYARD.reach + 4) {
            return null;
        }
        double theta = Math.atan2(dz, dx);
        double d = r / radius + 0.12 * fbm(s, dx / 22.0, dz / 22.0, 3);
        Site[] sites = sites(s);
        // the shoal's floor, and the deep round it
        double floor = -9.0 + 1.6 * fbm(s + 1, dx / 11.0, dz / 11.0, 3);
        if (d > 1.0) {
            floor -= (d - 1.0) * 32.0;
        }
        // the boats' beds: flat sand at the depth each needs, eased into the floor round it
        for (Site site : sites) {
            double sd = Math.hypot(dx - site.x(), dz - site.z());
            double room = site.boat().room;
            if (sd < room) {
                return new Col(sea - site.boat().depth, sd < room * 0.62 ? G_BOAT : G_BED, sd / room, d, theta, Col.DRY, true);
            }
            if (sd < room + 5.0) {
                double t = smooth((sd - room) / 5.0);
                floor = Mth.lerp(t, -site.boat().depth, floor);
                return new Col(sea + (int) Math.round(floor), G_FLOOR, 0.0, d, theta, Col.DRY, site.boat().depth >= 7 && t < 0.5);
            }
        }
        if (d > 1.12) {
            return new Col(sea + (int) Math.round(floor), G_SEA, 0.0, d, theta);
        }
        Col rock = rock(s, sea, dx, dz, sites);
        if (rock != null) {
            return rock;
        }
        // long sand bars, a couple of blocks under the surface, with cays on them
        double bar = Math.abs(fbm(s + 2, dx / 26.0, dz / 26.0, 2));
        if (bar < 0.07 && d < 0.95) {
            double t = 1.0 - bar / 0.07;
            double cay = vnoise(s + 3, dx / 9.0, dz / 9.0);
            if (cay > 0.3 && t > 0.25) {
                return new Col(sea + (cay > 0.55 && t > 0.6 ? 1 : 0), G_CAY, t, d, theta);
            }
            return new Col(sea + (int) Math.round(Mth.lerp(t, floor, -2.0)), G_BAR, t, d, theta);
        }
        return new Col(sea + (int) Math.round(floor), G_FLOOR, 0.0, d, theta);
    }

    private static BlockState graveyardBlock(long s, Col c, int sea, int x, int y, int z) {
        int depth = c.top() - y;
        double n = vnoise(s + 12, x / 4.0, z / 4.0);
        double h = hash01(s + 13, x, y * 31 + z);
        switch (c.zone()) {
            case G_ROCK -> {
                return h < 0.35 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : h < 0.6 ? Blocks.TUFF.defaultBlockState()
                        : h < 0.8 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.ANDESITE.defaultBlockState();
            }
            case G_CAY, G_BAR, G_BED, G_BOAT -> {
                if (depth <= 2) {
                    return depth == 0 && c.zone() == G_BAR && n < -0.4 ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState();
                }
            }
            case G_FLOOR, G_SEA -> {
                if (depth == 0) {
                    return n > 0.25 ? Blocks.SAND.defaultBlockState() : n > -0.25 ? Blocks.GRAVEL.defaultBlockState()
                            : h < 0.3 ? pick(hash01(s + 15, x, z), DEAD_CORAL) : Blocks.CLAY.defaultBlockState();
                }
                if (depth <= 2) {
                    return n > 0.0 ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
                }
            }
            default -> {
            }
        }
        double k = vnoise(s + 16, x / 6.0 + y / 8.0, z / 6.0);
        return k > 0.4 ? Blocks.TUFF.defaultBlockState() : Blocks.STONE.defaultBlockState();
    }

    /** On the cays: a skull, bones, a cross of driftwood, a mast stuck in the sand, a dead bush. */
    private static void cays(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int box = Kind.GRAVEYARD.box();
        int made = 0;
        for (int gx = -box; gx <= box; gx += 2) {
            for (int gz = -box; gz <= box; gz += 2) {
                Col col = graveyard(s, sea, gx, gz);
                if (col == null || col.zone() != G_CAY) {
                    continue;
                }
                double h = hash01(s + 70, gx, gz);
                if (h > 0.16) {
                    continue;
                }
                int x = c.getX() + gx;
                int z = c.getZ() + gz;
                BlockPos at = new BlockPos(x, surface(level, x, z) + 1, z);
                if (!level.getBlockState(at).isAir() || !level.getBlockState(at.below()).is(Blocks.SAND)) {
                    continue;
                }
                if (h < 0.03) {
                    level.setBlock(at, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, (int) (hash01(s + 71, x, z) * 16)), DETAIL_FLAGS);
                } else if (h < 0.055) {
                    Direction.Axis axis = hash01(s + 72, x, z) < 0.5 ? Direction.Axis.X : Direction.Axis.Z;
                    level.setBlock(at.below(), Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis), DETAIL_FLAGS);
                } else if (h < 0.07) {
                    // a cross of two posts: somebody buried somebody here
                    level.setBlock(at, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), DETAIL_FLAGS);
                    level.setBlock(at.above(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), DETAIL_FLAGS);
                    Direction side = hash01(s + 73, x, z) < 0.5 ? Direction.EAST : Direction.SOUTH;
                    for (Direction arm : new Direction[]{side, side.getOpposite()}) {
                        BlockPos p = at.above().relative(arm);
                        if (level.getBlockState(p).isAir()) {
                            level.setBlock(p, Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                                    .setValue(BlockStateProperties.HORIZONTAL_FACING, arm).setValue(BlockStateProperties.OPEN, true), DETAIL_FLAGS);
                        }
                    }
                } else if (h < 0.085) {
                    // the stump of a mast
                    int tall = 2 + (int) (hash01(s + 74, x, z) * 3);
                    for (int y = 0; y < tall; y++) {
                        level.setBlock(at.above(y), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), DETAIL_FLAGS);
                    }
                } else {
                    level.setBlock(at, Blocks.DEAD_BUSH.defaultBlockState(), DETAIL_FLAGS);
                }
                made++;
            }
        }
        Naufraghi.LOGGER.info("{} things left on the graveyard's cays", made);
    }

    // ================================================================= the jungle

    static final int J_SEA = 120, J_BEACH = 121, J_LOW = 122, J_SLOPE = 123, J_PEAK = 124, J_TERRACE = 125, J_RIVER = 126, J_POND = 127,
            J_COVE = 128, J_GORGE = 129;
    /** The terrace's ground over the sea (the top of the cliff). */
    static final int TERRACE_H = 14;
    /** How far back the terrace goes from the face, and its half-width. */
    static final double TERRACE_DEEP = 24.0, TERRACE_HALF = 13.0;

    /** The way the cliff faces (out to the cove and the sea): the hideout's mouth looks that way. */
    static Direction fallSide(long s) {
        return Direction.from2DDataValue((int) (hash01(s, 51, 0) * 4.0));
    }

    /** The cliff's face, in blocks from the island's middle along {@link #fallSide}. */
    static int face() {
        return (int) Math.round(Kind.JUNGLE.radius * 0.62);
    }

    static @Nullable Col jungle(long s, int sea, double dx, double dz) {
        int radius = Kind.JUNGLE.radius;
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r > radius * Kind.JUNGLE.reach + 4) {
            return null;
        }
        double theta = Math.atan2(dz, dx);
        Direction side = fallSide(s);
        // u: out towards the cove, v: across
        double u = dx * side.getStepX() + dz * side.getStepZ();
        double v = -dx * side.getStepZ() + dz * side.getStepX();
        int face = face();
        double d = r / radius + 0.10 * fbm(s, dx / 24.0, dz / 24.0, 3) * Math.min(1.0, r / (radius * 0.45));
        double out = u - face;
        // the cove: from the foot of the falls out to the open sea, a raft fits in it
        double coveHalf = 4.5 + (out > 7.0 ? 1.2 * vnoise(s + 9, u / 5.0, 0.5) + (out - 7.0) * 0.15 : 0.0);
        if (out >= 1.0 && Math.abs(v) < coveHalf && d < 1.16) {
            return new Col(sea - 4 - (out < 6.0 ? 1 : 0), J_COVE, out, d, theta, Col.DRY, true);
        }
        if (d >= 1.0) {
            return new Col(sea - 2 - (int) Math.round((d - 1.0) * 30.0), J_SEA, 0.0, d, theta);
        }
        double w = 1.0 - d;
        double ridge = 1.0 - 2.0 * Math.abs(vnoise(s + 10, dx / 14.0, dz / 14.0));
        double h = 1.0 + 35.0 * Math.pow(smooth((w - 0.08) / 0.85), 1.25) + 6.0 * w * (1.0 - w) * ridge;
        // the terrace: flat ground at the top of the cliff, cut into the mountain's side
        double back = face - TERRACE_DEEP;
        double half = TERRACE_HALF + 1.5 * vnoise(s + 11, u / 6.0, 0.3);
        double av = Math.abs(v);
        if (u <= face && u > back - 6.0 && av < half + 5.0) {
            double t = Math.max((av - half) / 5.0, (back - u) / 6.0);
            if (t <= 0.0) {
                if (Math.hypot(u - (back + 3.5), v) < 3.8) {
                    return new Col(sea + TERRACE_H - 4, J_POND, 1.0, d, theta, sea + TERRACE_H - 1, false); // the spring
                }
                if (av < 1.5 && u > back + 3.0) {
                    return new Col(sea + TERRACE_H - 3, J_RIVER, 1.0, d, theta, sea + TERRACE_H - 1, false);
                }
                return new Col(sea + TERRACE_H, J_TERRACE, 1.0, d, theta);
            }
            h = Mth.lerp(smooth(t), TERRACE_H, h);
        }
        if (w < 0.06) {
            return new Col(sea + (w < 0.025 ? 0 : 1), J_BEACH, w, d, theta);
        }
        int top = sea + Math.max(1, (int) Math.round(h));
        int zone = h > 27.0 ? J_PEAK : out > 0.0 && av < coveHalf + 3.0 && d < 0.95 ? J_GORGE : h > 12.0 ? J_SLOPE : J_LOW;
        return new Col(top, zone, w, d, theta);
    }

    private static BlockState jungleBlock(long s, Col c, int sea, int x, int y, int z) {
        int depth = c.top() - y;
        double n = vnoise(s + 12, x / 4.0, z / 4.0);
        switch (c.zone()) {
            case J_BEACH -> {
                if (depth <= 2) {
                    return Blocks.SAND.defaultBlockState();
                }
                if (depth <= 4) {
                    return Blocks.SANDSTONE.defaultBlockState();
                }
            }
            case J_COVE, J_SEA -> {
                if (depth == 0) {
                    return n > 0.1 ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
                }
                if (depth <= 2) {
                    return Blocks.SAND.defaultBlockState();
                }
            }
            case J_RIVER, J_POND -> {
                if (depth == 0) {
                    return n > 0.3 ? Blocks.CLAY.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
                }
            }
            case J_PEAK -> {
                if (depth == 0) {
                    return n > 0.25 ? Blocks.GRASS_BLOCK.defaultBlockState() : n > -0.25 ? Blocks.MOSS_BLOCK.defaultBlockState()
                            : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                }
                if (depth <= 1 && n > -0.25) {
                    return Blocks.DIRT.defaultBlockState();
                }
            }
            default -> {
                // the green: grass, under the big trees podzol, here and there bare earth
                if (depth == 0) {
                    return n < -0.6 ? Blocks.COARSE_DIRT.defaultBlockState() : n > 0.55 ? Blocks.PODZOL.defaultBlockState()
                            : Blocks.GRASS_BLOCK.defaultBlockState();
                }
                if (depth <= 3) {
                    return Blocks.DIRT.defaultBlockState();
                }
            }
        }
        double k = vnoise(s + 14, x / 6.0 + y / 9.0, z / 6.0 - y / 11.0);
        return k > 0.4 ? Blocks.ANDESITE.defaultBlockState() : k < -0.55 ? Blocks.TUFF.defaultBlockState() : Blocks.STONE.defaultBlockState();
    }

    /** A place in the jungle's frame (u out of the cliff, v across) as a world column. */
    static BlockPos frame(Job j, long s, double u, double v, int y) {
        Direction side = fallSide(s);
        BlockPos c = j.centre();
        int x = c.getX() + (int) Math.round(u * side.getStepX() - v * side.getStepZ());
        int z = c.getZ() + (int) Math.round(u * side.getStepZ() + v * side.getStepX());
        return new BlockPos(x, y, z);
    }

    /**
     * The waterfall: the river spills over the edge, three blocks wide, and falls to the cove in front of the
     * hideout's mouth. The falling water is put there already (it would make itself, but only once somebody
     * is near enough for the water to move) and told to flow.
     */
    private static void waterfall(ServerLevel level, Job j, long s) {
        int sea = level.getSeaLevel();
        int top = sea + TERRACE_H - 1;
        int face = face();
        for (int v = -1; v <= 1; v++) {
            for (int y = sea; y <= top; y++) {
                BlockPos p = frame(j, s, face + 1, v, y);
                BlockState water = y == top ? Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1)
                        : Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
                level.setBlock(p, water, DETAIL_FLAGS);
                level.scheduleTick(p, Fluids.WATER, 5);
            }
            level.scheduleTick(frame(j, s, face, v, top), Fluids.WATER, 5);
        }
        Naufraghi.LOGGER.info("The jungle's waterfall falls at {}", frame(j, s, face + 1, 0, sea).toShortString());
    }

    /** Moss and vines on the cliff and the walls of the cove. */
    private static void weather(ServerLevel level, Job j, long s) {
        int sea = level.getSeaLevel();
        int face = face();
        Direction side = fallSide(s);
        int made = 0;
        for (int u = face - 2; u <= face + 26; u++) {
            for (int v = -18; v <= 18; v++) {
                BlockPos col = frame(j, s, u, v, 0);
                int topY = surface(level, col.getX(), col.getZ());
                for (int y = sea - 3; y <= Math.min(topY, sea + TERRACE_H); y++) {
                    BlockPos p = new BlockPos(col.getX(), y, col.getZ());
                    BlockState here = level.getBlockState(p);
                    if (!here.is(Blocks.STONE) && !here.is(Blocks.ANDESITE) && !here.is(Blocks.TUFF) && !here.is(Blocks.DIRT)) {
                        continue;
                    }
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        BlockPos q = p.relative(dir);
                        BlockState open = level.getBlockState(q);
                        double h = hash01(s + 80, p.getX() * 4 + dir.ordinal(), y * 131 + p.getZ());
                        if (open.isAir() && y > sea) {
                            if (h < 0.18) {
                                level.setBlock(p, h < 0.09 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState(), DETAIL_FLAGS);
                            }
                            if (h > 0.55 && dir != side.getOpposite() || h > 0.8) {
                                // vines hanging from it, a few blocks down
                                int len = 2 + (int) (hash01(s + 81, p.getX(), p.getZ() + y) * 6);
                                for (int k = 0; k < len; k++) {
                                    BlockPos vp = q.below(k);
                                    if (!level.getBlockState(vp).isAir()) {
                                        break;
                                    }
                                    level.setBlock(vp, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(dir.getOpposite()), true), DETAIL_FLAGS);
                                }
                                made++;
                            }
                            break;
                        }
                    }
                }
            }
        }
        Naufraghi.LOGGER.info("{} vines on the jungle's cliffs", made);
    }

    /** True if a tree here would hide the falls or block the cove, the river or the cave. */
    private static boolean keepClear(long s, double u, double v) {
        int face = face();
        double av = Math.abs(v);
        if (u > face - 6 && u < face + 30 && av < 10) {
            return true; // in front of the falls and over the cove
        }
        return u > face - TERRACE_DEEP && u <= face && av < 4.5; // along the river
    }

    private static void jungleTrees(ServerLevel level, Job j, long s, boolean mega) {
        Holder<Feature> tree = Islands.tree(level, mega ? TreeFeatures.MEGA_JUNGLE_TREE : TreeFeatures.JUNGLE_TREE);
        if (tree == null) {
            return;
        }
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int box = Kind.JUNGLE.box();
        Direction side = fallSide(s);
        int step = mega ? 13 : 7;
        int grown = 0;
        for (int gx = -box; gx <= box; gx += step) {
            for (int gz = -box; gz <= box; gz += step) {
                int dx = gx + (int) Math.round((hash01(s + (mega ? 90 : 92), gx, gz) - 0.5) * (step - 2));
                int dz = gz + (int) Math.round((hash01(s + (mega ? 91 : 93), gx, gz) - 0.5) * (step - 2));
                Col col = jungle(s, sea, dx, dz);
                if (col == null || col.zone() != J_LOW && col.zone() != J_SLOPE && col.zone() != J_TERRACE && (mega || col.zone() != J_GORGE)) {
                    continue;
                }
                double u = dx * side.getStepX() + dz * side.getStepZ();
                double v = -dx * side.getStepZ() + dz * side.getStepX();
                if (keepClear(s, u, v) || hash01(s + 94, gx, gz) < (mega ? 0.25 : 0.12)) {
                    continue;
                }
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                BlockPos at = new BlockPos(x, surface(level, x, z) + 1, z);
                if (!level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK) && !level.getBlockState(at.below()).is(Blocks.PODZOL)) {
                    continue;
                }
                if (tree.value().place(level, level.getChunkSource().getGenerator(), RandomSource.create(s ^ at.asLong()), at)) {
                    grown++;
                }
            }
        }
        Naufraghi.LOGGER.info("{} {}jungle trees grew", grown, mega ? "giant " : "");
    }

    /** The undergrowth: jungle bushes, bamboo thickets, melons. */
    private static void undergrowth(ServerLevel level, Job j, long s) {
        Holder<Feature> bush = Islands.tree(level, TreeFeatures.JUNGLE_BUSH);
        Holder<Feature> bamboo = Islands.tree(level, VegetationFeatures.BAMBOO_SOME_PODZOL);
        Holder<Feature> melon = Islands.tree(level, VegetationFeatures.MELON);
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int box = Kind.JUNGLE.box();
        Direction side = fallSide(s);
        int made = 0;
        for (int gx = -box; gx <= box; gx += 4) {
            for (int gz = -box; gz <= box; gz += 4) {
                int dx = gx + (int) Math.round((hash01(s + 95, gx, gz) - 0.5) * 3.0);
                int dz = gz + (int) Math.round((hash01(s + 96, gx, gz) - 0.5) * 3.0);
                Col col = jungle(s, sea, dx, dz);
                if (col == null || col.zone() != J_LOW && col.zone() != J_SLOPE && col.zone() != J_TERRACE && col.zone() != J_GORGE) {
                    continue;
                }
                double u = dx * side.getStepX() + dz * side.getStepZ();
                double v = -dx * side.getStepZ() + dz * side.getStepX();
                double h = hash01(s + 97, gx, gz);
                Holder<Feature> f = h < 0.3 ? bush : h < 0.36 ? bamboo : h < 0.4 ? melon : null;
                if (f == null || f == bush && keepClear(s, u, v) && Math.abs(v) < 5 || f == bamboo && keepClear(s, u, v)) {
                    continue;
                }
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                BlockPos at = new BlockPos(x, surface(level, x, z) + 1, z);
                if (!level.getBlockState(at).isAir()) {
                    continue;
                }
                if (f.value().place(level, level.getChunkSource().getGenerator(), RandomSource.create(s ^ at.asLong()), at)) {
                    made++;
                }
            }
        }
        Naufraghi.LOGGER.info("{} bushes, bamboo and melons in the jungle", made);
    }

    /** Palms along the beach. */
    private static void junglePalms(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int radius = Kind.JUNGLE.radius;
        List<BlockPos> palms = new ArrayList<>();
        for (int n = 0; n < 240 && palms.size() < 12; n++) {
            double a = hash01(s, 1100 + n, 1) * TAU;
            double rr = radius * (0.9 + 0.1 * hash01(s, 1100 + n, 2));
            int dx = (int) Math.round(Math.cos(a) * rr);
            int dz = (int) Math.round(Math.sin(a) * rr);
            Col col = jungle(s, sea, dx, dz);
            if (col == null || col.zone() != J_BEACH && col.zone() != J_LOW) {
                continue;
            }
            BlockPos ground = new BlockPos(c.getX() + dx, surface(level, c.getX() + dx, c.getZ() + dz), c.getZ() + dz);
            boolean near = false;
            for (BlockPos o : palms) {
                near |= o.distSqr(ground) < 49;
            }
            if (near || ground.getY() < sea || !level.getBlockState(ground).getFluidState().isEmpty() || !level.getBlockState(ground.above()).isAir()) {
                continue;
            }
            level.setBlock(ground, Blocks.SAND.defaultBlockState(), DETAIL_FLAGS);
            if (PalmGrower.place(level, ground.above(), RandomSource.create(s ^ ground.asLong()), 0.4F, false)) {
                palms.add(ground);
            }
        }
    }

    /** A few parrots in the treetops: the pirates' birds came from somewhere. */
    private static void parrots(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int made = 0;
        for (int n = 0; n < 60 && made < 6; n++) {
            int dx = (int) Math.round((hash01(s, 1200 + n, 1) * 2.0 - 1.0) * Kind.JUNGLE.radius * 0.7);
            int dz = (int) Math.round((hash01(s, 1200 + n, 2) * 2.0 - 1.0) * Kind.JUNGLE.radius * 0.7);
            Col col = jungle(s, sea, dx, dz);
            if (col == null || col.zone() == J_SEA || col.zone() == J_COVE || col.zone() == J_BEACH) {
                continue;
            }
            int x = c.getX() + dx;
            int z = c.getZ() + dz;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            Parrot parrot = EntityTypes.PARROT.create(level, EntitySpawnReason.STRUCTURE);
            if (parrot == null) {
                continue;
            }
            parrot.snapTo(x + 0.5, y, z + 0.5, (float) (hash01(s, 1200 + n, 3) * 360.0), 0.0F);
            parrot.finalizeSpawn(level, level.getCurrentDifficultyAt(parrot.blockPosition()), EntitySpawnReason.STRUCTURE, null);
            parrot.setPersistenceRequired();
            level.addFreshEntity(parrot);
            made++;
        }
    }

    // ================================================================= plants (all four)

    private static void plants(ServerLevel level, Job j, long s) {
        Kind k = j.kind;
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        int box = k.box();
        ModFeatures.Beach beach = new ModFeatures.Beach(1);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -box; dx <= box; dx++) {
            for (int dz = -box; dz <= box; dz++) {
                Col col = shape(k, s, sea, dx, dz);
                if (col == null) {
                    continue;
                }
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                double h = hash01(s + 120, x, z);
                int top = surface(level, x, z);
                p.set(x, top, z);
                BlockState ground = level.getBlockState(p);
                BlockPos above = p.above();
                if (ground.is(Blocks.WATER)) {
                    water(level, k, col, s, sea, x, z, h);
                    continue;
                }
                if (!level.getBlockState(above).isAir()) {
                    continue;
                }
                boolean sand = ground.is(Blocks.SAND) || ground.is(Blocks.GRAVEL);
                if (sand && top >= sea && h < (k == Kind.ATOLL ? 0.05 : 0.03)) {
                    // shells, pebbles, beach grass, driftwood, a coconut: what the home island's beaches have
                    beach.place(level, level.getChunkSource().getGenerator(), RandomSource.create(s ^ above.asLong()), above.immutable());
                    continue;
                }
                BlockState plant = null;
                if (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PODZOL)) {
                    plant = switch (k) {
                        case JUNGLE -> h < 0.3 ? Blocks.SHORT_GRASS.defaultBlockState() : h < 0.45 ? Blocks.FERN.defaultBlockState()
                                : h < 0.5 ? Blocks.LARGE_FERN.defaultBlockState() : h < 0.52 ? Blocks.TALL_GRASS.defaultBlockState()
                                : h < 0.525 ? Blocks.BLUE_ORCHID.defaultBlockState() : h < 0.53 ? Blocks.POPPY.defaultBlockState() : null;
                        case LIGHTHOUSE -> h < 0.3 ? Blocks.SHORT_GRASS.defaultBlockState() : h < 0.33 ? Blocks.TALL_GRASS.defaultBlockState()
                                : h < 0.345 ? Blocks.OXEYE_DAISY.defaultBlockState() : h < 0.355 ? Blocks.DANDELION.defaultBlockState()
                                : h < 0.362 ? Blocks.CORNFLOWER.defaultBlockState() : null;
                        default -> h < 0.25 ? Blocks.SHORT_GRASS.defaultBlockState() : h < 0.3 ? Blocks.FERN.defaultBlockState() : null;
                    };
                } else if (ground.is(Blocks.MOSS_BLOCK) && h < 0.3) {
                    plant = Blocks.MOSS_CARPET.defaultBlockState();
                }
                if (plant == null) {
                    continue;
                }
                if (plant.getBlock() instanceof DoublePlantBlock) {
                    if (level.getBlockState(above.above()).isAir()) {
                        DoublePlantBlock.placeAt(level, plant, above, DETAIL_FLAGS);
                    }
                } else if (plant.canSurvive(level, above)) {
                    level.setBlock(above, plant, DETAIL_FLAGS);
                }
            }
        }
    }

    /** The graveyard's own sea bed: sand, gravel, clay, dead coral and its rocks (not the boats lying on it). */
    private static boolean seabed(net.minecraft.world.level.block.state.BlockState b) {
        if (b.is(net.minecraft.tags.BlockTags.SAND) || b.is(Blocks.GRAVEL) || b.is(Blocks.CLAY) || b.is(Blocks.COBBLED_DEEPSLATE)
                || b.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)) {
            return true;
        }
        for (Block c : DEAD_CORAL) {
            if (b.is(c)) {
                return true;
            }
        }
        return false;
    }

    /** Under water: sea grass everywhere, coral plants in the atoll's lagoon, kelp in the graveyard. */
    private static void water(ServerLevel level, Kind k, Col col, long s, int sea, int x, int z, double h) {
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
        BlockPos at = new BlockPos(x, floor, z);
        if (floor > sea - 2 || !level.getBlockState(at).is(Blocks.WATER) || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) {
            return;
        }
        if (k == Kind.GRAVEYARD && !seabed(level.getBlockState(at.below()))) {
            return;     // a deck or a hull of one of the boats: nothing grows out of it
        }
        double g = hash01(s + 121, x, z);
        if (k == Kind.GRAVEYARD && floor < sea - 5 && g < 0.06) {
            // kelp, swaying up to a few blocks under the surface
            int tall = Math.min(sea - 3 - floor, 3 + (int) (hash01(s + 122, x, z) * 9));
            for (int i = 0; i < tall; i++) {
                BlockPos q = at.above(i);
                if (!level.getBlockState(q).is(Blocks.WATER)) {
                    break;
                }
                level.setBlock(q, i == tall - 1 ? Blocks.KELP.defaultBlockState().setValue(BlockStateProperties.AGE_25, 20)
                        : Blocks.KELP_PLANT.defaultBlockState(), DETAIL_FLAGS);
            }
            return;
        }
        if (k == Kind.ATOLL && (col.zone() == A_LAGOON || col.zone() == A_REEF || col.zone() == A_SHELF) && g < 0.05) {
            level.setBlock(at, pick(hash01(s + 123, x, z), CORAL_PLANTS).setValue(BlockStateProperties.WATERLOGGED, true), DETAIL_FLAGS);
            return;
        }
        double grass = k == Kind.ATOLL ? 0.16 : k == Kind.GRAVEYARD ? 0.1 : 0.07;
        if (g < grass) {
            if (g < grass * 0.3 && level.getBlockState(at.above()).is(Blocks.WATER) && floor < sea - 3) {
                DoublePlantBlock.placeAt(level, Blocks.TALL_SEAGRASS.defaultBlockState(), at, DETAIL_FLAGS);
            } else {
                level.setBlock(at, Blocks.SEAGRASS.defaultBlockState(), DETAIL_FLAGS);
            }
        }
    }

    // ================================================================= the chart and the visits

    static @Nullable MapColor chartColour(Job j, Col col, int sea, int x, int z) {
        int zone = col.zone();
        return switch (j.kind) {
            case ATOLL -> switch (zone) {
                case A_MOTU -> col.top() >= sea + 2 ? MapColor.PLANT : MapColor.SAND;
                case A_BEACH -> MapColor.SAND;
                case A_REEF -> MapColor.QUARTZ;
                default -> null;
            };
            case LIGHTHOUSE -> switch (zone) {
                case L_TOWER -> MapColor.COLOR_RED;
                case L_TOP -> MapColor.GRASS;
                case L_SLOPE, L_SHORE, L_COVE -> col.top() >= sea ? MapColor.STONE : null;
                case L_TOOTH -> col.top() >= sea - 1 ? MapColor.COLOR_GRAY : null;
                default -> null;
            };
            case GRAVEYARD -> switch (zone) {
                case G_BOAT -> MapColor.WOOD;
                case G_CAY, G_BAR -> MapColor.SAND;
                case G_ROCK -> col.top() >= sea - 1 ? MapColor.COLOR_BLACK : null;
                default -> null;
            };
            case JUNGLE -> switch (zone) {
                case J_BEACH -> MapColor.SAND;
                case J_TERRACE -> MapColor.GRASS;
                case J_PEAK -> col.top() > sea + 32 ? MapColor.STONE : MapColor.PLANT;
                case J_LOW, J_SLOPE, J_GORGE -> MapColor.PLANT;
                default -> null;
            };
            default -> null;
        };
    }

    /** The island's special places, for the status of the test command ("; buco blu a x z" and so on). */
    static String places(Job j, long s) {
        BlockPos c = j.centre();
        return switch (j.kind) {
            case ATOLL -> {
                double[] h = holeCentre(s);
                yield "; buco blu a " + (c.getX() + Math.round(h[0])) + " " + (c.getZ() + Math.round(h[1]));
            }
            case LIGHTHOUSE -> {
                double[] p0 = pathPoint(s, 0.0);
                double[] p1 = pathPoint(s, 1.0);
                yield "; approdo a " + (c.getX() + Math.round(p0[0])) + " " + (c.getZ() + Math.round(p0[1]))
                        + ", cima del sentiero a " + (c.getX() + Math.round(p1[0])) + " " + (c.getZ() + Math.round(p1[1]));
            }
            case GRAVEYARD -> {
                StringBuilder b = new StringBuilder("; barche:");
                for (Site site : sites(s)) {
                    b.append(' ').append(site.boat().name().toLowerCase(java.util.Locale.ROOT).charAt(0))
                            .append(c.getX() + Math.round(site.x())).append(',').append(c.getZ() + Math.round(site.z()));
                }
                yield b.toString();
            }
            case JUNGLE -> {
                BlockPos foot = frame(j, s, face() + 1, 0, 0);
                BlockPos sea = frame(j, s, face() + 24, 0, 0);
                yield "; cascata a " + foot.getX() + " " + foot.getZ() + " verso " + fallSide(s).getName() + ", baia aperta a " + sea.getX() + " " + sea.getZ();
            }
            default -> "";
        };
    }

    /** Somewhere to stand on the island, for the test command. */
    static @Nullable Vec3 visit(ServerLevel level, Job j, long s) {
        BlockPos c = j.centre();
        int sea = level.getSeaLevel();
        BlockPos at = null;
        switch (j.kind) {
            case ATOLL -> {
                for (int n = 0; n < 200 && at == null; n++) {
                    double a = n * 0.31;
                    double rr = Kind.ATOLL.radius * 0.86;
                    int dx = (int) Math.round(Math.cos(a) * rr);
                    int dz = (int) Math.round(Math.sin(a) * rr);
                    Col col = atoll(s, sea, dx, dz);
                    if (col != null && col.zone() == A_MOTU) {
                        at = c.offset(dx, 0, dz);
                    }
                }
            }
            case LIGHTHOUSE -> {
                double a = landingAngle(s) + pathTurn(s);
                double rr = Kind.LIGHTHOUSE.radius * TOP_R - 3.0;
                at = c.offset((int) Math.round(Math.cos(a) * rr), 0, (int) Math.round(Math.sin(a) * rr));
            }
            case GRAVEYARD -> {
                Site steamer = sites(s)[0];
                at = c.offset((int) Math.round(steamer.x()), 0, (int) Math.round(steamer.z() + steamer.boat().room + 2));
            }
            case JUNGLE -> at = frame(j, s, face() - 3, 5, 0);
            default -> {
            }
        }
        if (at == null) {
            at = c;
        }
        level.getChunk(at.getX() >> 4, at.getZ() >> 4);
        return new Vec3(at.getX() + 0.5, Math.max(sea, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ())), at.getZ() + 0.5);
    }
}
