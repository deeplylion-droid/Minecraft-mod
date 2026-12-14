package com.tsunami.bunker;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tsunami.Tsunami;
import com.tsunami.block.ModBlocks;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The rooms' furniture, one template per room ({@code data/tsunami/bunker/<room>.json}), made for a pad to
 * the south of the floor's centre and turned to the pad's side when placed. If a template is missing, the
 * room still gets its working block on the pad's side.
 */
public final class RoomTemplates {
    private RoomTemplates() {
    }

    public record Cell(int x, int y, int z, BlockState state) {
    }

    public record Template(String room, List<Cell> cells, Map<String, int[]> markers) {
    }

    private static final Map<String, Optional<Template>> CACHE = new HashMap<>();

    public static void clear() {
        CACHE.clear();
    }

    public static Template get(MinecraftServer server, String room) {
        return CACHE.computeIfAbsent(room, r -> Optional.ofNullable(load(server, r))).orElse(null);
    }

    private static Template load(MinecraftServer server, String room) {
        Identifier id = Tsunami.id("bunker/" + room + ".json");
        Optional<Resource> res = server.getResourceManager().getResource(id);
        if (res.isEmpty()) {
            Tsunami.LOG.warn("No template for the room {}", room);
            return null;
        }
        try (Reader reader = res.get().openAsReader()) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            List<Cell> cells = new ArrayList<>();
            int bad = 0;
            for (JsonElement e : json.getAsJsonArray("blocks")) {
                JsonArray a = e.getAsJsonArray();
                String s = a.get(3).getAsString();
                try {
                    BlockState state = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, s, false).blockState();
                    cells.add(new Cell(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), state));
                } catch (Exception ex) {
                    if (bad++ < 5) {
                        Tsunami.LOG.warn("Room {}: cannot read the block {}: {}", room, s, ex.getMessage());
                    }
                }
            }
            Map<String, int[]> markers = new HashMap<>();
            if (json.has("markers")) {
                for (Map.Entry<String, JsonElement> m : json.getAsJsonObject("markers").entrySet()) {
                    JsonArray a = m.getValue().getAsJsonArray();
                    markers.put(m.getKey(), new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()});
                }
            }
            Tsunami.LOG.info("Room {}: {} blocks{}", room, cells.size(), bad > 0 ? " (" + bad + " not read)" : "");
            return new Template(room, cells, markers);
        } catch (Exception ex) {
            Tsunami.LOG.error("Cannot read the template of the room {}", room, ex);
            return null;
        }
    }

    /** The world position of the pad block of {@code slot} on the upgrade's floor. */
    public static BlockPos padPos(BlockPos centre, Direction facing, int floor, int slot) {
        int[] p = Layout.pad(floor, slot);
        return Layout.world(centre, facing, p[0], p[1], p[2]);
    }

    /** The blocks of the room of {@code u} on pad {@code slot}, turned to its side. */
    public static List<Construction.Place> place(MinecraftServer server, Upgrade u, BlockPos centre, Direction facing, int slot) {
        BlockPos pad = padPos(centre, facing, u.floor, slot);
        Direction out = Layout.dir(facing, slot);
        Rotation rot = Layout.rotationFor(out);
        List<Construction.Place> places = new ArrayList<>();
        Template t = get(server, u.id);
        if (t == null) {
            // no template: at least the room's working block, on the pad's outer side
            BlockState s = fallback(u);
            if (s != null) {
                places.add(new Construction.Place(pad.above().offset(Layout.templateOffset(out, 0, 0, 2)), s.rotate(rot)));
            }
            return places;
        }
        for (Cell c : t.cells()) {
            BlockPos at = pad.above().offset(Layout.templateOffset(out, c.x(), c.y(), c.z()));
            places.add(new Construction.Place(at, c.state().rotate(rot)));
        }
        return places;
    }

    /** The world position of a template marker (null if the room has none). */
    public static BlockPos marker(MinecraftServer server, Upgrade u, BlockPos centre, Direction facing, int slot, String name) {
        Template t = get(server, u.id);
        BlockPos pad = padPos(centre, facing, u.floor, slot);
        Direction out = Layout.dir(facing, slot);
        if (t == null || !t.markers().containsKey(name)) {
            return null;
        }
        int[] m = t.markers().get(name);
        return pad.above().offset(Layout.templateOffset(out, m[0], m[1], m[2]));
    }

    private static BlockState fallback(Upgrade u) {
        BlockState s = switch (u) {
            case INFERMERIA -> ModBlocks.MED_POD.defaultBlockState();
            case CUCINA -> ModBlocks.KITCHEN.defaultBlockState();
            case POZIONI -> ModBlocks.POTIONS.defaultBlockState();
            case RADAR -> ModBlocks.RADAR_TABLE.defaultBlockState();
            case FORGIA -> ModBlocks.FORGE.defaultBlockState();
            case LABORATORIO -> ModBlocks.LAB.defaultBlockState();
            case SERRA -> ModBlocks.PLANTER.defaultBlockState();
            case TERMINALE -> ModBlocks.TERMINAL.defaultBlockState();
            case GENERATORE -> ModBlocks.GENERATOR.defaultBlockState();
            case OFFICINA -> ModBlocks.WORKBENCH.defaultBlockState();
            case MAGAZZINO -> ModBlocks.SAFE.defaultBlockState();
            case PILASTRI -> ModBlocks.CONDENSER.defaultBlockState();
            default -> null;
        };
        // the working blocks look towards the centre (north in the template)
        if (s != null && s.hasProperty(HorizontalDirectionalBlock.FACING)) {
            s = s.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
        }
        return s;
    }
}
