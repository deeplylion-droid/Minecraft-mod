package com.ascensore.world;

import com.ascensore.lift.Layout;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Paints the corridors. Every theme has its own materials and things lying around, and every seed its own colours, broken lamps, cobwebs: two floors with
 * the same theme never look the same. The blood is not here: it is drawn by the clients on top of everything.
 */
public final class Corridor {
    private Corridor() {
    }

    private static final int TOP = Layout.HALL_HIGH;
    private static final int HALF = Layout.HALL_HALF;
    private static final int FROM = Layout.HALL_FROM;
    private static final int TO = Layout.HALL_TO;

    /** The materials of a theme, as {@link Mix} texts. */
    private record Look(String middle, String floor, String low, String high, String top, String beam, String door, String lamp, int webs) {
    }

    private static <T> T any(RandomSource r, T[] of) {
        return of[r.nextInt(of.length)];
    }

    public static Canvas paint(Theme theme, long seed, double dread) {
        Canvas c = new Canvas(seed);
        RandomSource r = c.random;
        if (theme == Theme.HALL) {
            Lobby.paint(c);
            return c;
        }
        Look k = look(theme, r);
        shell(c, k);
        switch (theme) {
            case ALBERGO -> hotel(c, r);
            case OSPEDALE -> hospital(c, r);
            case PIETRA -> dungeon(c, r);
            case UFFICI -> offices(c, r);
            case SCUOLA -> school(c, r);
            case CANTINE -> cellar(c, r);
            case CONDOMINIO -> flats(c, r);
            case ASILO -> nursery(c, r);
            case PARCHEGGIO -> parking(c, r);
            case BIBLIOTECA -> library(c, r);
            case PRIGIONE -> prison(c, r);
            case METRO -> metro(c, r);
            case CARNE -> flesh(c, r);
            default -> {
            }
        }
        lamps(c, r, k.lamp, dread);
        webs(c, r, (int) Math.round(k.webs * (0.6 + 0.8 * dread)));
        return c;
    }

    // ------------------------------------------------------------------ materials

    private static Look look(Theme theme, RandomSource r) {
        return switch (theme) {
            case ALBERGO -> {
                String carpet = any(r, new String[]{"red_wool*6 red_concrete_powder", "red_wool*6 red_concrete_powder", "green_wool", "blue_wool", "purple_wool"});
                String paper = any(r, new String[]{"yellow_terracotta", "yellow_terracotta", "bamboo_planks", "red_terracotta", "green_terracotta", "orange_terracotta"});
                yield new Look(carpet, "dark_oak_planks", "dark_oak_planks", paper, "spruce_planks", "stripped_dark_oak_log[axis=y]", "dark_oak_door", "weathered_copper_bulb", 9);
            }
            case OSPEDALE -> new Look("ascensore:piastrella_pietra", "ascensore:piastrella_pietra", any(r, new String[]{"green_terracotta", "cyan_terracotta", "green_terracotta"}),
                    "white_terracotta", "white_terracotta*6 diorite", "white_concrete", "iron_door", "oxidized_copper_bulb", 7);
            case PIETRA -> new Look("polished_tuff*4 tuff_bricks*3 tuff", "tuff_bricks*4 tuff", "polished_deepslate*3 deepslate_bricks",
                    "tuff_bricks*6 tuff polished_tuff", "deepslate_tiles*4 tuff_bricks", "chiseled_tuff_bricks", "dark_oak_door", "weathered_copper_bulb", 11);
            case UFFICI -> new Look(any(r, new String[]{"gray_wool", "blue_wool", "cyan_wool", "brown_wool"}), "gray_wool", "gray_concrete", "light_gray_concrete", "smooth_quartz*5 calcite",
                    "gray_concrete", "birch_door", "exposed_copper_bulb", 3);
            case SCUOLA -> new Look("ascensore:piastrella_bianca", "ascensore:piastrella_bianca", any(r, new String[]{"light_blue_terracotta", "blue_terracotta", "lime_terracotta"}),
                    "white_terracotta*5 calcite", "smooth_quartz*4 diorite", "light_blue_concrete", "birch_door", "weathered_copper_bulb", 5);
            case CANTINE -> new Look("stone_bricks*4 mossy_stone_bricks*2 cracked_stone_bricks*2", "cobblestone*3 mossy_cobblestone*2", "bricks*4 mossy_stone_bricks",
                    "bricks*7 packed_mud", "stone_bricks*3 cracked_stone_bricks", "polished_andesite", "spruce_door", "oxidized_copper_bulb", 12);
            case CONDOMINIO -> new Look("ascensore:piastrella_scura", "ascensore:piastrella_scura", "brown_terracotta", any(r, new String[]{"terracotta", "white_terracotta", "pink_terracotta"}),
                    "light_gray_terracotta*5 white_terracotta", "brown_concrete", "oak_door", "weathered_copper_bulb", 6);
            case ASILO -> new Look("ascensore:piastrella_bianca", "ascensore:piastrella_bianca", any(r, new String[]{"light_blue_concrete", "pink_concrete", "lime_concrete", "yellow_concrete"}),
                    "white_concrete*7 white_terracotta", "white_concrete", any(r, new String[]{"yellow_concrete", "orange_concrete", "magenta_concrete"}), "cherry_door", "weathered_copper_bulb", 4);
            case PARCHEGGIO -> new Look("gray_concrete*6 gray_concrete_powder", "gray_concrete*6 gray_concrete_powder", "light_gray_concrete*5 gray_concrete", "light_gray_concrete*6 andesite",
                    "gray_concrete", "light_gray_concrete", "iron_door", "exposed_copper_bulb", 5);
            case BIBLIOTECA -> new Look(any(r, new String[]{"green_wool", "red_wool", "brown_wool"}), "spruce_planks", "dark_oak_planks", "bookshelf*7 dark_oak_planks", "dark_oak_planks",
                    "stripped_spruce_log[axis=y]", "spruce_door", "weathered_copper_bulb", 12);
            case PRIGIONE -> new Look("smooth_stone*5 stone", "smooth_stone", "gray_concrete*4 stone", "light_gray_concrete*3 gray_concrete", "stone*3 andesite", "iron_block",
                    "iron_door", "oxidized_copper_bulb", 6);
            case METRO -> new Look("polished_andesite", "polished_diorite*5 diorite", any(r, new String[]{"blue_concrete", "red_concrete", "green_concrete"}), "quartz_bricks*9 smooth_quartz",
                    "smooth_quartz", "quartz_pillar", "iron_door", "exposed_copper_bulb", 5);
            case CARNE -> new Look("nether_wart_block*4 netherrack", "netherrack*2 nether_wart_block*3 crimson_nylium", "crimson_hyphae*3 nether_wart_block", "nether_wart_block*4 crimson_hyphae red_nether_bricks",
                    "nether_wart_block*3 crimson_hyphae", "bone_block[axis=y]", "crimson_door", "weathered_copper_bulb", 8);
            default -> new Look("stone", "stone", "stone", "stone", "stone", "stone", "oak_door", "oxidized_copper_bulb", 0);
        };
    }

    // ------------------------------------------------------------------ the shell

    private static BlockState put(Mix m, RandomSource r, int x, int z) {
        BlockState s = m.pick(r);
        return s.getBlock() instanceof TileBlock t ? t.at(x, z) : s;
    }

    private static void shell(Canvas c, Look k) {
        RandomSource r = c.random;
        Mix middle = Mix.of(k.middle);
        Mix floor = Mix.of(k.floor);
        Mix low = Mix.of(k.low);
        Mix high = Mix.of(k.high);
        Mix top = Mix.of(k.top);
        Mix beam = Mix.of(k.beam);
        BlockState black = Mix.state("black_concrete");
        for (int z = FROM; z <= TO; z++) {
            for (int x = -HALF; x <= HALF; x++) {
                c.set(x, -1, z, put(Math.abs(x) <= 1 ? middle : floor, r, x, z));
                c.set(x, TOP, z, put(top, r, x, z));
            }
            for (int s = -1; s <= 1; s += 2) {
                int x = s * (HALF + 1);
                c.set(x, -1, z, black);
                c.set(x, 0, z, low.pick(r));
                for (int y = 1; y < TOP; y++) {
                    c.set(x, y, z, high.pick(r));
                }
                c.set(x, TOP, z, black);
            }
        }
        // the far end: nobody has ever seen it
        c.fill(-HALF - 1, -1, TO + 1, HALF + 1, TOP, TO + 1, black.getBlock());
        for (int i = 0; i < Layout.SIDES; i++) {
            int z = Layout.sideZ(i);
            for (int s = -1; s <= 1; s += 2) {
                int x = s * (HALF + 1);
                c.set(x, 0, z - 1, beam.pick(r));
                c.set(x, 1, z - 1, beam.pick(r));
                c.set(x, 0, z + 1, beam.pick(r));
                c.set(x, 1, z + 1, beam.pick(r));
                c.set(x, 2, z, beam.pick(r));
                door(c, k.door, s, z, false);
                closet(c, s, z);
            }
        }
    }

    /** A dark closet behind a side door: somebody can come out of it. */
    private static void closet(Canvas c, int s, int z) {
        BlockState black = Mix.state("black_concrete");
        for (int d = 1; d <= Layout.CLOSET; d++) {
            int x = s * (HALF + 1 + d);
            c.set(x, -1, z, black);
            c.set(x, 2, z, black);
            c.set(x, 0, z, Mix.state(d == Layout.CLOSET ? "black_concrete" : "air"));
            c.set(x, 1, z, Mix.state(d == Layout.CLOSET ? "black_concrete" : "air"));
            for (int y = 0; y < 2; y++) {
                c.set(x, y, z - 1, black);
                c.set(x, y, z + 1, black);
            }
        }
    }

    private static void door(Canvas c, String door, int s, int z, boolean open) {
        int x = s * (HALF + 1);
        // it opens towards the closet, hinge on the far side
        String p = "[facing=" + (s > 0 ? "east" : "west") + ",hinge=" + (s > 0 ? "right" : "left") + ",open=" + open + ",half=";
        c.set(x, 0, z, Mix.state(door + p + "lower]"));
        c.set(x, 1, z, Mix.state(door + p + "upper]"));
    }

    /** Opens or shuts a side door in the world. */
    public static void swing(ServerLevel level, int side, int i, boolean open) {
        BlockPos p = new BlockPos(side * (HALF + 1), Layout.FLOOR, Layout.sideZ(i));
        for (int y = 0; y < 2; y++) {
            BlockState s = level.getBlockState(p.above(y));
            if (s.getBlock() instanceof DoorBlock && s.getValue(BlockStateProperties.OPEN) != open) {
                level.setBlock(p.above(y), s.setValue(BlockStateProperties.OPEN, open), Canvas.QUIET);
            }
        }
    }

    // ------------------------------------------------------------------ light and dirt

    private static void lamps(Canvas c, RandomSource r, String bulb, double dread) {
        for (int i = 0; i < Layout.LAMPS; i++) {
            int z = Layout.lampZ(i);
            // the first two always work; further down some are broken, more and more towards the ground floor
            boolean lit = i < 2 || r.nextDouble() > 0.12 + 0.3 * dread;
            // the nearest ones are a little cleaner: who comes must be seen in time
            String b = i < 3 ? brighter(bulb) : bulb;
            for (int x = -1; x <= 1; x++) {
                c.set(x, TOP, z, Mix.state(b + "[lit=" + lit + "]"));
            }
        }
    }

    private static String brighter(String bulb) {
        return switch (bulb) {
            case "oxidized_copper_bulb" -> "weathered_copper_bulb";
            case "weathered_copper_bulb" -> "exposed_copper_bulb";
            default -> "copper_bulb";
        };
    }

    /** All the lamps of the corridor, new and bright (the thirteenth floor). */
    public static void bright(ServerLevel level) {
        for (int i = 0; i < Layout.LAMPS; i++) {
            for (int x = -1; x <= 1; x++) {
                level.setBlock(new BlockPos(x, Layout.FLOOR + TOP, Layout.lampZ(i)), Mix.state("copper_bulb[lit=true]"), Canvas.QUIET);
            }
        }
    }

    /** The lamp number i of the corridor, on or off. */
    public static void lamp(ServerLevel level, int i, boolean on) {
        for (int x = -1; x <= 1; x++) {
            BlockPos p = new BlockPos(x, Layout.FLOOR + TOP, Layout.lampZ(i));
            BlockState s = level.getBlockState(p);
            if (s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT) != on) {
                level.setBlock(p, s.setValue(BlockStateProperties.LIT, on), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    public static boolean lit(ServerLevel level, int i) {
        BlockState s = level.getBlockState(new BlockPos(0, Layout.FLOOR + TOP, Layout.lampZ(i)));
        return s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT);
    }

    /** Cobwebs in the upper corners, never where somebody walks. */
    private static void webs(Canvas c, RandomSource r, int n) {
        BlockState web = Mix.state("cobweb");
        for (int i = 0; i < n * 3 && n > 0; i++) {
            int z = FROM + 1 + r.nextInt(TO - FROM - 2);
            int x = r.nextBoolean() ? HALF : -HALF;
            if (c.free(x, TOP - 1, z)) {
                c.set(x, TOP - 1, z, web);
                n--;
            }
        }
    }

    /** Something against a wall, where nobody walks; side -1 or 1. Never in front of a side door. */
    private static boolean spot(Canvas c, int side, int z) {
        for (int i = 0; i < Layout.SIDES; i++) {
            if (Math.abs(z - Layout.sideZ(i)) <= 1) {
                return false;
            }
        }
        return z > FROM + 1 && z < TO && c.free(side * HALF, 0, z);
    }

    private static String face(int side) {
        return side > 0 ? "west" : "east";
    }

    /** One thing chosen from a few, along both walls. "@" is replaced by the direction that looks at the corridor. */
    private static void along(Canvas c, RandomSource r, double chance, String... things) {
        for (int z = FROM + 2; z < TO; z++) {
            for (int s = -1; s <= 1; s += 2) {
                if (r.nextDouble() < chance && spot(c, s, z)) {
                    String[] stack = any(r, things).replace("@", face(s)).split("\\|");
                    for (int y = 0; y < stack.length && y < TOP - 1; y++) {
                        if (!stack[y].isEmpty()) {
                            c.set(s * HALF, y, z, Mix.state(stack[y]));
                        }
                    }
                }
            }
        }
    }

    /** Something on the wall itself (a whole column of the wall), between two side doors. */
    private static void wall(Canvas c, RandomSource r, double chance, int y0, String... columns) {
        for (int z = FROM + 2; z < TO; z++) {
            for (int s = -1; s <= 1; s += 2) {
                if (r.nextDouble() < chance && spot(c, s, z)) {
                    String[] stack = any(r, columns).replace("@", face(s)).split("\\|");
                    for (int y = 0; y < stack.length && y0 + y < TOP; y++) {
                        if (!stack[y].isEmpty()) {
                            c.set(s * (HALF + 1), y0 + y, z, Mix.state(stack[y]));
                        }
                    }
                }
            }
        }
    }

    /** A rib across the corridor: posts against the walls and a beam under the ceiling, every few blocks. */
    private static void ribs(Canvas c, int first, int step, String post, String beam) {
        for (int z = first; z < TO; z += step) {
            if (spot(c, 1, z) && spot(c, -1, z)) {
                for (int s = -1; s <= 1; s += 2) {
                    for (int y = 0; y < TOP - 1; y++) {
                        c.set(s * HALF, y, z, Mix.state(post));
                    }
                }
                for (int x = -HALF; x <= HALF; x++) {
                    c.set(x, TOP - 1, z, Mix.state(beam));
                }
            }
        }
    }

    // ------------------------------------------------------------------ one by one

    private static void hotel(Canvas c, RandomSource r) {
        along(c, r, 0.08, "spruce_fence|spruce_pressure_plate", "potted_dead_bush", "spruce_stairs[facing=@]", "barrel[facing=@]|potted_fern", "spruce_fence|potted_red_mushroom", "red_wool");
        wall(c, r, 0.10, 1, "dark_oak_planks", "stripped_dark_oak_log[axis=y]|stripped_dark_oak_log[axis=y]|stripped_dark_oak_log[axis=y]", "chiseled_bookshelf[facing=@]");
        // the room numbers: a lantern next to some doors
        for (int i = 0; i < Layout.SIDES; i++) {
            for (int s = -1; s <= 1; s += 2) {
                if (r.nextInt(4) == 0) {
                    c.set(s * HALF, 2, Layout.sideZ(i) + 1, Mix.state("tripwire_hook[facing=" + face(s) + "]"));
                }
            }
        }
    }

    private static void hospital(Canvas c, RandomSource r) {
        along(c, r, 0.07, "cauldron", "iron_bars[north=true,south=true]|iron_bars[north=true,south=true]", "white_concrete|brewing_stand", "iron_chain|iron_chain|iron_chain", "quartz_stairs[facing=@]", "white_wool",
                "white_shulker_box");
        wall(c, r, 0.08, 1, "glass", "glass|glass", "light_gray_terracotta", "green_terracotta|");
        // the white frames of the doors and a skirting of tiles
        for (int z = FROM + 3; z < TO; z += 6) {
            for (int s = -1; s <= 1; s += 2) {
                if (spot(c, s, z)) {
                    for (int y = 0; y < TOP; y++) {
                        c.set(s * (HALF + 1), y, z, Mix.state("white_concrete"));
                    }
                }
            }
        }
        // a stretcher left across the side
        for (int n = r.nextInt(3); n > 0; n--) {
            int z = FROM + 6 + r.nextInt(TO - FROM - 14);
            int s = r.nextBoolean() ? 1 : -1;
            if (spot(c, s, z) && spot(c, s, z + 1)) {
                c.set(s * HALF, 0, z, Mix.state("white_bed[part=foot,facing=south]"));
                c.set(s * HALF, 0, z + 1, Mix.state("white_bed[part=head,facing=south]"));
            }
        }
    }

    private static void dungeon(Canvas c, RandomSource r) {
        ribs(c, FROM + 3, 6, "deepslate_brick_wall[up=true]", "deepslate_brick_slab[type=top]");
        along(c, r, 0.08, "cobbled_deepslate_slab", "skeleton_skull[rotation=3]", "iron_chain|iron_chain|iron_chain", "bone_block", "decorated_pot", "cobbled_deepslate|cobbled_deepslate_slab", "candle[candles=3,lit=false]");
        wall(c, r, 0.07, 1, "iron_bars[north=true,south=true]|iron_bars[north=true,south=true]", "chiseled_deepslate", "cobbled_deepslate|sculk");
    }

    private static void offices(Canvas c, RandomSource r) {
        along(c, r, 0.10, "barrel[facing=up]", "light_gray_shulker_box", "iron_block|light_blue_stained_glass", "potted_fern", "potted_dead_bush", "birch_stairs[facing=@]", "cartography_table", "chest[facing=@]",
                "lectern[facing=@]");
        wall(c, r, 0.13, 1, "light_gray_stained_glass|light_gray_stained_glass", "gray_stained_glass", "chiseled_bookshelf[facing=@]");
        // panels of the ceiling
        for (int z = FROM; z <= TO; z++) {
            for (int x = -HALF; x <= HALF; x++) {
                if ((z + 1) % 3 == 0 || Math.abs(x) == 2) {
                    c.set(x, TOP, z, Mix.state("light_gray_concrete"));
                } else if (r.nextInt(40) == 0) {
                    c.set(x, TOP, z, Mix.state("black_concrete"));
                }
            }
        }
    }

    private static void school(Canvas c, RandomSource r) {
        // lockers
        String colour = any(r, new String[]{"light_blue", "gray", "green", "red"});
        for (int i = 0; i < Layout.SIDES; i++) {
            for (int s = -1; s <= 1; s += 2) {
                int z = Layout.sideZ(i) + 3;
                if (r.nextInt(3) > 0) {
                    for (int d = -1; d <= 1; d++) {
                        if (spot(c, s, z + d)) {
                            boolean open = r.nextInt(9) == 0;
                            c.set(s * (HALF + 1), 0, z + d, Mix.state(open ? "black_concrete" : colour + "_shulker_box[facing=" + face(s) + "]"));
                            c.set(s * (HALF + 1), 1, z + d, Mix.state(open ? "black_concrete" : colour + "_shulker_box[facing=" + face(s) + "]"));
                        }
                    }
                } else if (spot(c, s, z)) {
                    c.set(s * (HALF + 1), 1, z - 1, Mix.state("green_concrete"));
                    c.set(s * (HALF + 1), 1, z, Mix.state("green_concrete"));
                    c.set(s * (HALF + 1), 2, z - 1, Mix.state("green_concrete"));
                    c.set(s * (HALF + 1), 2, z, Mix.state("green_concrete"));
                }
            }
        }
        along(c, r, 0.05, "birch_stairs[facing=@]", "oak_fence|oak_pressure_plate", "lectern[facing=@]", "composter", "potted_azalea_bush");
    }

    private static void cellar(Canvas c, RandomSource r) {
        // pipes under the ceiling
        for (int z = FROM; z <= TO; z++) {
            if (c.free(HALF, TOP - 1, z)) {
                c.set(HALF, TOP - 1, z, Mix.state("waxed_exposed_copper"));
            }
            if (r.nextInt(5) > 0 && c.free(-HALF, TOP - 1, z)) {
                c.set(-HALF, TOP - 1, z, Mix.state("iron_chain[axis=z]"));
            }
        }
        along(c, r, 0.12, "barrel[facing=up]|barrel[facing=@]", "barrel[facing=@]", "cobblestone_wall[up=true]", "waxed_weathered_copper_grate", "cauldron", "coal_block", "spruce_planks|spruce_slab", "blast_furnace[facing=@]",
                "waxed_oxidized_copper|waxed_oxidized_copper|waxed_oxidized_copper");
        wall(c, r, 0.07, 0, "waxed_weathered_copper_grate|", "iron_bars[north=true,south=true]|iron_bars[north=true,south=true]", "mossy_cobblestone|mossy_cobblestone|mossy_stone_bricks");
    }

    private static void flats(Canvas c, RandomSource r) {
        // a doormat and the plants of the neighbours
        String[] mats = {"brown_carpet", "green_carpet", "gray_carpet", "red_carpet", "cyan_carpet"};
        for (int i = 0; i < Layout.SIDES; i++) {
            for (int s = -1; s <= 1; s += 2) {
                int z = Layout.sideZ(i);
                if (r.nextInt(4) > 0) {
                    c.set(s * HALF, 0, z, Mix.state(any(r, mats)));
                }
                if (r.nextInt(3) == 0) {
                    c.set(s * HALF, 0, z + 1, Mix.state(any(r, new String[]{"potted_dead_bush", "potted_cactus", "potted_bamboo", "potted_fern", "flower_pot", "decorated_pot"})));
                }
            }
        }
        along(c, r, 0.05, "oak_stairs[facing=@]", "chest[facing=@]", "iron_bars[north=true,south=true]", "oak_trapdoor[facing=@,open=true]");
        wall(c, r, 0.06, 1, "iron_block", "light_gray_concrete|light_gray_concrete", "barrel[facing=@]");
    }

    private static void nursery(Canvas c, RandomSource r) {
        String[] paint = {"yellow_concrete", "light_blue_concrete", "pink_concrete", "lime_concrete", "orange_concrete", "magenta_concrete"};
        // patches of colour on the floor, a coloured stripe along the walls
        for (int n = 0; n < 16; n++) {
            int z = FROM + 1 + r.nextInt(TO - FROM - 2);
            int x = -HALF + r.nextInt(2 * HALF);
            BlockState s = Mix.state(any(r, paint));
            for (int a = 0; a < 2; a++) {
                for (int b = 0; b < 2; b++) {
                    c.set(x + a, -1, z + b, s);
                }
            }
        }
        for (int z = FROM; z <= TO; z++) {
            BlockState s = Mix.state(paint[z / 3 % paint.length]);
            for (int side = -1; side <= 1; side += 2) {
                if (!(c.get(side * (HALF + 1), 2, z).getBlock() instanceof DoorBlock)) {
                    c.set(side * (HALF + 1), 2, z, s);
                }
            }
        }
        along(c, r, 0.12, "red_wool", "blue_wool|yellow_wool", "lime_wool", "orange_wool|light_blue_wool|pink_wool", "slime_block", "note_block", "jukebox", "cherry_stairs[facing=@]", "cake[bites=3]", "honey_block",
                "carved_pumpkin[facing=@]", "pink_bed[part=head,facing=south]");
    }

    private static void parking(Canvas c, RandomSource r) {
        for (int z = FROM; z <= TO; z++) {
            if (z % 4 < 2) {
                c.set(0, -1, z, Mix.state("white_concrete"));
            }
            for (int s = -1; s <= 1; s += 2) {
                if (z % 6 == 4) {
                    c.set(s * HALF, -1, z, Mix.state("yellow_concrete"));
                    c.set(s * 2, -1, z, Mix.state("yellow_concrete"));
                }
                c.set(s * (HALF + 1), 0, z, Mix.state((z / 2) % 2 == 0 ? "yellow_concrete" : "black_concrete"));
            }
        }
        for (int i = 0; i < Layout.SIDES; i++) {
            for (int s = -1; s <= 1; s += 2) {
                door(c, "iron_door", s, Layout.sideZ(i), false);
            }
        }
        ribs(c, FROM + 3, 6, "light_gray_concrete", "gray_concrete");
        // the lamps hang between the beams: pipes along the ceiling
        for (int z = FROM; z <= TO; z++) {
            if (c.free(2, TOP - 1, z)) {
                c.set(2, TOP - 1, z, Mix.state("lightning_rod[facing=north]"));
            }
        }
        along(c, r, 0.07, "orange_concrete_powder", "barrel[facing=up]", "scaffolding[distance=0]|scaffolding[distance=0]", "tnt", "red_concrete|white_concrete", "hopper", "coal_block");
    }

    private static void library(Canvas c, RandomSource r) {
        ribs(c, FROM + 3, 6, "stripped_spruce_log[axis=y]", "spruce_slab[type=top]");
        along(c, r, 0.12, "bookshelf|bookshelf|bookshelf", "bookshelf|bookshelf", "lectern[facing=@]", "spruce_stairs[facing=@]", "bookshelf", "spruce_fence|candle[candles=3,lit=false]", "chiseled_bookshelf[facing=@]|chiseled_bookshelf[facing=@]",
                "ladder[facing=@]|ladder[facing=@]|ladder[facing=@]");
    }

    private static void prison(Canvas c, RandomSource r) {
        // cells between the doors: bars, and the dark behind them
        for (int i = 0; i < Layout.SIDES; i++) {
            for (int s = -1; s <= 1; s += 2) {
                int z = Layout.sideZ(i) + 3;
                for (int d = -1; d <= 1; d++) {
                    if (spot(c, s, z + d)) {
                        for (int y = 0; y < 3; y++) {
                            c.set(s * (HALF + 1), y, z + d, Mix.state("iron_bars[north=true,south=true]"));
                            c.set(s * (HALF + 2), y, z + d, Mix.state("air"));
                            c.set(s * (HALF + 3), y, z + d, Mix.state("air"));
                            c.set(s * (HALF + 4), y, z + d, Mix.state("black_concrete"));
                        }
                        c.set(s * (HALF + 2), -1, z + d, Mix.state("stone"));
                        c.set(s * (HALF + 3), -1, z + d, Mix.state("stone"));
                        c.set(s * (HALF + 2), 3, z + d, Mix.state("stone"));
                        c.set(s * (HALF + 3), 3, z + d, Mix.state("stone"));
                    }
                }
                for (int y = 0; y < 3; y++) {
                    for (int x = HALF + 2; x <= HALF + 3; x++) {
                        c.set(s * x, y, z - 2, Mix.state("gray_concrete"));
                        c.set(s * x, y, z + 2, Mix.state("gray_concrete"));
                    }
                }
                if (r.nextBoolean()) {
                    c.set(s * (HALF + 3), 0, z, Mix.state(any(r, new String[]{"gray_bed[part=head,facing=south]", "skeleton_skull[rotation=12]", "cauldron", "bone_block", "iron_chain"})));
                }
            }
        }
        along(c, r, 0.03, "iron_chain|iron_chain|iron_chain", "barrel[facing=@]", "stone_brick_stairs[facing=@]");
        for (int z = FROM; z <= TO; z++) {
            c.set(2, -1, z, Mix.state("yellow_concrete"));
            c.set(-2, -1, z, Mix.state("yellow_concrete"));
        }
    }

    private static void metro(Canvas c, RandomSource r) {
        for (int z = FROM; z <= TO; z++) {
            c.set(2, -1, z, Mix.state("yellow_concrete"));
            c.set(-2, -1, z, Mix.state("yellow_concrete"));
        }
        ribs(c, FROM + 3, 12, "quartz_pillar[axis=y]", "smooth_quartz");
        along(c, r, 0.07, "polished_andesite_stairs[facing=@]", "composter", "dropper[facing=@]|observer[facing=@]", "iron_bars[north=true,south=true]", "quartz_stairs[facing=@]");
        wall(c, r, 0.12, 1, "black_stained_glass|black_stained_glass", "orange_glazed_terracotta|orange_glazed_terracotta", "cyan_glazed_terracotta|cyan_glazed_terracotta", "cracked_stone_bricks|stone_bricks");
    }

    private static void flesh(Canvas c, RandomSource r) {
        // ribs of bone, things hanging, lumps in the walls
        for (int z = FROM + 4; z < TO; z += 6) {
            for (int s = -1; s <= 1; s += 2) {
                if (spot(c, s, z)) {
                    for (int y = 0; y < TOP - 1; y++) {
                        c.set(s * HALF, y, z, Mix.state("bone_block[axis=y]"));
                    }
                    c.set(s * HALF, TOP - 1, z, Mix.state("bone_block[axis=x]"));
                    c.set(s * (HALF - 1), TOP - 1, z, Mix.state("bone_block[axis=x]"));
                }
            }
        }
        for (int n = 0; n < 34; n++) {
            int z = FROM + 1 + r.nextInt(TO - FROM - 2);
            int x = (r.nextBoolean() ? 1 : -1) * (2 + r.nextInt(2));
            if (c.free(x, TOP - 1, z)) {
                c.set(x, TOP - 1, z, Mix.state("weeping_vines"));
            }
        }
        along(c, r, 0.10, "nether_wart_block", "crimson_roots", "red_nether_brick_wall[up=true]", "bone_block", "shroomlight", "crimson_fungus", "nether_wart_block|nether_wart_block");
        wall(c, r, 0.10, 1, "shroomlight", "netherrack|netherrack", "magma_block", "bone_block[axis=x]");
    }

    /** Puts a whole canvas in the world now (only for commands and for the first corridor). */
    public static void applyAll(ServerLevel level, Canvas canvas) {
        canvas.apply(level, 0, Canvas.slices());
    }
}
