package com.prigioni.prison;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.prigioni.Prigioni;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import org.jspecify.annotations.Nullable;

/**
 * The special places of a prison level (or of the market), read from
 * {@code data/prigioni/prison_layout/<name>.json}, in the template's own frame (x across the plot, y up with
 * the ground at {@code groundY}, z from the road inwards). {@link Complex} turns them into world positions.
 */
public final class Layout {
    public record Cell(BlockPos stand, @Nullable BlockPos bed, BlockPos door, Box box, @Nullable BlockPos nameSpot) {
    }

    public record Spot(BlockPos pos, Direction facing) {
    }

    /** An inclusive box of blocks. */
    public record Box(int x1, int y1, int z1, int x2, int y2, int z2) {
        public boolean contains(BlockPos p) {
            return p.getX() >= this.x1 && p.getX() <= this.x2 && p.getY() >= this.y1 && p.getY() <= this.y2 && p.getZ() >= this.z1
                    && p.getZ() <= this.z2;
        }

        public BlockPos centre() {
            return new BlockPos((this.x1 + this.x2) / 2, this.y1, (this.z1 + this.z2) / 2);
        }
    }

    public record Runway(BlockPos start, BlockPos end, BlockPos stop, int width) {
    }

    public final String name;
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    public final int groundY;
    public BlockPos busStop = BlockPos.ZERO;
    public BlockPos gate = BlockPos.ZERO;
    public @Nullable BlockPos terminal;
    public @Nullable BlockPos mugshot;
    public final List<BlockPos> lineup = new ArrayList<>();
    public final List<Cell> cells = new ArrayList<>();
    public final List<Cell> superCells = new ArrayList<>();
    public final List<BlockPos> guardPosts = new ArrayList<>();
    public final List<BlockPos> armedPosts = new ArrayList<>();
    public final List<BlockPos> turretMounts = new ArrayList<>();
    public final List<Spot> cameras = new ArrayList<>();
    public @Nullable BlockPos canteen;
    public @Nullable Box yard;
    public final List<Spot> equipment = new ArrayList<>();
    public @Nullable Box boundary;
    public final List<BlockPos> wall = new ArrayList<>();
    public final List<BlockPos> exits = new ArrayList<>();
    public BlockPos spawn = BlockPos.ZERO;
    public @Nullable BlockPos nameSpot;
    public @Nullable Runway runway;
    // the market
    public @Nullable BlockPos entrance;
    public @Nullable BlockPos seller;
    public final List<BlockPos> pedestals = new ArrayList<>();

    private Layout(String name, int sx, int sy, int sz, int groundY) {
        this.name = name;
        this.sizeX = sx;
        this.sizeY = sy;
        this.sizeZ = sz;
        this.groundY = groundY;
    }

    private static final Map<String, Layout> CACHE = new HashMap<>();

    /** Forgets what was read (the data packs were reloaded). */
    public static void clear() {
        CACHE.clear();
    }

    /** The layout {@code name} (tier1..tier6, market), or null if the file is missing or broken. */
    public static @Nullable Layout get(MinecraftServer server, String name) {
        Layout cached = CACHE.get(name);
        if (cached != null) {
            return cached;
        }
        Identifier file = Prigioni.id("prison_layout/" + name + ".json");
        Optional<Resource> res = server.getResourceManager().getResource(file);
        if (res.isEmpty()) {
            Prigioni.LOG.error("Missing prison layout {}", file);
            return null;
        }
        try (Reader reader = res.get().openAsReader()) {
            Layout l = parse(name, JsonParser.parseReader(reader).getAsJsonObject());
            CACHE.put(name, l);
            return l;
        } catch (Exception e) {
            Prigioni.LOG.error("Broken prison layout {}", file, e);
            return null;
        }
    }

    static Layout parse(String name, JsonObject j) {
        int[] size = ints(j.get("size"), 56, 40, 64);
        Layout l = new Layout(name, size[0], size[1], size[2], j.has("ground_y") ? j.get("ground_y").getAsInt() : 3);
        l.busStop = pos(j.get("bus_stop"), new BlockPos(l.sizeX / 2, l.groundY + 1, 1));
        l.gate = pos(j.get("gate"), l.busStop);
        l.terminal = pos(j.get("terminal"), null);
        l.mugshot = pos(j.get("mugshot"), null);
        list(j.get("lineup"), l.lineup);
        cells(j.get("cells"), l.cells);
        cells(j.get("super_cells"), l.superCells);
        list(j.get("guard_posts"), l.guardPosts);
        list(j.get("armed_posts"), l.armedPosts);
        list(j.get("turret_mounts"), l.turretMounts);
        spots(j.get("camera_spots"), l.cameras);
        l.canteen = pos(j.get("canteen"), null);
        l.yard = box(j.get("yard"));
        spots(j.get("equipment_spots"), l.equipment);
        l.boundary = box(j.get("boundary"));
        list(j.get("wall"), l.wall);
        list(j.get("exits"), l.exits);
        l.spawn = pos(j.get("spawn"), l.busStop);
        l.nameSpot = pos(j.get("name_spot"), null);
        JsonElement rw = j.get("runway");
        if (rw != null && rw.isJsonObject()) {
            JsonObject r = rw.getAsJsonObject();
            BlockPos start = pos(r.get("start"), null);
            BlockPos end = pos(r.get("end"), null);
            if (start != null && end != null) {
                l.runway = new Runway(start, end, pos(r.get("stop"), end), r.has("width") ? r.get("width").getAsInt() : 7);
            }
        }
        l.entrance = pos(j.get("entrance"), null);
        l.seller = pos(j.get("seller"), null);
        list(j.get("pedestals"), l.pedestals);
        return l;
    }

    private static int[] ints(@Nullable JsonElement e, int... fallback) {
        if (e == null || !e.isJsonArray()) {
            return fallback;
        }
        JsonArray a = e.getAsJsonArray();
        int[] out = new int[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsInt();
        }
        return out.length >= fallback.length ? out : fallback;
    }

    private static @Nullable BlockPos pos(@Nullable JsonElement e, @Nullable BlockPos fallback) {
        if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() < 3) {
            return fallback;
        }
        JsonArray a = e.getAsJsonArray();
        return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }

    private static @Nullable Box box(@Nullable JsonElement e) {
        if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() < 6) {
            return null;
        }
        JsonArray a = e.getAsJsonArray();
        int x1 = a.get(0).getAsInt();
        int y1 = a.get(1).getAsInt();
        int z1 = a.get(2).getAsInt();
        int x2 = a.get(3).getAsInt();
        int y2 = a.get(4).getAsInt();
        int z2 = a.get(5).getAsInt();
        return new Box(Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2), Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2));
    }

    private static void list(@Nullable JsonElement e, List<BlockPos> out) {
        if (e == null || !e.isJsonArray()) {
            return;
        }
        for (JsonElement p : e.getAsJsonArray()) {
            BlockPos b = pos(p, null);
            if (b != null) {
                out.add(b);
            }
        }
    }

    private static void spots(@Nullable JsonElement e, List<Spot> out) {
        if (e == null || !e.isJsonArray()) {
            return;
        }
        for (JsonElement p : e.getAsJsonArray()) {
            BlockPos b = pos(p, null);
            if (b == null) {
                continue;
            }
            Direction d = Direction.NORTH;
            JsonArray a = p.getAsJsonArray();
            if (a.size() > 3 && a.get(3).isJsonPrimitive()) {
                Direction parsed = Direction.byName(a.get(3).getAsString());
                if (parsed != null && parsed.getAxis().isHorizontal()) {
                    d = parsed;
                }
            }
            out.add(new Spot(b, d));
        }
    }

    private static void cells(@Nullable JsonElement e, List<Cell> out) {
        if (e == null || !e.isJsonArray()) {
            return;
        }
        for (JsonElement c : e.getAsJsonArray()) {
            if (!c.isJsonObject()) {
                continue;
            }
            JsonObject o = c.getAsJsonObject();
            BlockPos stand = pos(o.get("stand"), null);
            BlockPos door = pos(o.get("door"), null);
            Box box = box(o.get("box"));
            if (stand == null || door == null) {
                continue;
            }
            if (box == null) {
                box = new Box(stand.getX(), stand.getY(), stand.getZ(), stand.getX(), stand.getY() + 1, stand.getZ());
            }
            out.add(new Cell(stand, pos(o.get("bed"), null), door, box, pos(o.get("name_spot"), null)));
        }
    }
}
