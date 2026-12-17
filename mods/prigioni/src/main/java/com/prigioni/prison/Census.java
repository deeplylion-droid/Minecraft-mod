package com.prigioni.prison;

import com.prigioni.block.ModBlocks;
import com.prigioni.data.Side;
import com.prigioni.defense.Turret;
import com.prigioni.npc.Guard;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;

/**
 * What each prison has right now, counted every second (guards, armed guards, turrets) or every few seconds
 * (cameras, fires, gym equipment) by looking at the plot. Read by the escapes, the riots, the HUD and the phone.
 */
public final class Census {
    private Census() {
    }

    private static final int[] GUARDS = new int[2];
    private static final int[] ARMED = new int[2];
    private static final int[] TURRETS = new int[2];
    @SuppressWarnings("unchecked")
    private static final List<BlockPos>[] CAMERAS = new List[] {new ArrayList<>(), new ArrayList<>()};
    @SuppressWarnings("unchecked")
    private static final List<BlockPos>[] FIRES = new List[] {new ArrayList<>(), new ArrayList<>()};
    @SuppressWarnings("unchecked")
    private static final List<BlockPos>[] EQUIPMENT = new List[] {new ArrayList<>(), new ArrayList<>()};
    private static int timer;

    public static int guards(Side side) {
        return GUARDS[side.ordinal()];
    }

    public static int armed(Side side) {
        return ARMED[side.ordinal()];
    }

    public static int turrets(Side side) {
        return TURRETS[side.ordinal()];
    }

    public static int cameras(Side side) {
        return CAMERAS[side.ordinal()].size();
    }

    public static List<BlockPos> cameraList(Side side) {
        return CAMERAS[side.ordinal()];
    }

    public static int fires(Side side) {
        return FIRES[side.ordinal()].size();
    }

    public static List<BlockPos> fireList(Side side) {
        return FIRES[side.ordinal()];
    }

    public static List<BlockPos> equipment(Side side) {
        return EQUIPMENT[side.ordinal()];
    }

    public static void tick(MinecraftServer server) {
        timer++;
        if (timer % 20 != 0) {
            return;
        }
        Complex c = Places.complex(server);
        ServerLevel level = server.overworld();
        for (Side side : Side.ALL) {
            int i = side.ordinal();
            if (c == null) {
                GUARDS[i] = ARMED[i] = TURRETS[i] = 0;
                CAMERAS[i].clear();
                FIRES[i].clear();
                EQUIPMENT[i].clear();
                continue;
            }
            AABB plot = c.plot(side);
            int g = 0;
            int a = 0;
            for (Guard guard : level.getEntitiesOfClass(Guard.class, plot.inflate(24.0), e -> e.isAlive() && e.side() == side)) {
                if (guard.armed()) {
                    a++;
                } else {
                    g++;
                }
            }
            GUARDS[i] = g;
            ARMED[i] = a;
            TURRETS[i] = level.getEntitiesOfClass(Turret.class, plot, e -> e.isAlive() && e.side() == side).size();
            if (timer % 40 == 0) {
                FIRES[i].clear();
                scan(level, plot, s -> s.is(BlockTags.FIRE), FIRES[i], 96);
            }
            if (timer % 100 == 0) {
                CAMERAS[i].clear();
                scan(level, plot, s -> s.is(ModBlocks.SECURITY_CAMERA), CAMERAS[i], 64);
                EQUIPMENT[i].clear();
                scan(level, plot, s -> s.is(ModBlocks.BENCH_PRESS) || s.is(ModBlocks.TREADMILL), EQUIPMENT[i], 64);
            }
        }
    }

    /** Recounts at once (after a rebuild or a purchase). */
    public static void refresh(MinecraftServer server) {
        timer = 99;
        tick(server);
    }

    /** Finds the blocks matching {@code what} in an area, looking only into the chunk sections that may have them. */
    public static void scan(ServerLevel level, AABB area, Predicate<BlockState> what, List<BlockPos> out, int max) {
        int x0 = (int) Math.floor(area.minX);
        int x1 = (int) Math.floor(area.maxX);
        int y0 = Math.max(level.getMinY(), (int) Math.floor(area.minY));
        int y1 = Math.min(level.getMaxY(), (int) Math.floor(area.maxY));
        int z0 = (int) Math.floor(area.minZ);
        int z1 = (int) Math.floor(area.maxZ);
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (int sy = y0 >> 4; sy <= y1 >> 4; sy++) {
                    int idx = chunk.getSectionIndexFromSectionY(sy);
                    if (idx < 0 || idx >= chunk.getSections().length) {
                        continue;
                    }
                    LevelChunkSection sec = chunk.getSection(idx);
                    if (sec.hasOnlyAir() || !sec.maybeHas(what)) {
                        continue;
                    }
                    for (int ly = 0; ly < 16; ly++) {
                        int y = (sy << 4) + ly;
                        if (y < y0 || y > y1) {
                            continue;
                        }
                        for (int lz = 0; lz < 16; lz++) {
                            int z = (cz << 4) + lz;
                            if (z < z0 || z > z1) {
                                continue;
                            }
                            for (int lx = 0; lx < 16; lx++) {
                                int x = (cx << 4) + lx;
                                if (x < x0 || x > x1) {
                                    continue;
                                }
                                if (what.test(sec.getBlockState(lx, ly, lz))) {
                                    out.add(new BlockPos(x, y, z));
                                    if (out.size() >= max) {
                                        return;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
