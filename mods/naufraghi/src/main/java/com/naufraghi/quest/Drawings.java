package com.naufraghi.quest;

import com.naufraghi.Naufraghi;
import java.io.InputStream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jspecify.annotations.Nullable;

/**
 * Tobia's drawings (2.0, instead of the stories he used to tell): charcoal pictures on old paper that he
 * draws by the fire in the evening and gives away, one an evening, as locked maps. No words: each one
 * is a clue the castaways read as they like. Which one comes next follows where they are: first a
 * drawing the chapter of the moment calls for, else the next whose time has come.
 */
public final class Drawings {
    /** The pictures (resources {@code naufraghi_drawings/<id>.bin}: 128 x 128 map colours, row by row). */
    public static final String[] IDS = {"fin", "storm", "clam", "islands", "wreck", "mangrove", "cave", "breach", "volcano", "moon",
            "temple", "hideout", "graveyard", "lighthouse"};
    /** From which chapter on each can be drawn: "" from the start; a chapter this version lacks keeps it back. */
    private static final String[] FROM = {"", "", "", "pyre", "rescue", "aboard", "aboard", "aboard", "breach", "steam",
            "pump", "relic", "pirates", "reef"};
    /** The chapters that call for each one first. */
    private static final String[][] WANTED_BY = {
            {"raft", "shark"},          // fin
            {"pyre"},                    // storm
            {"pearls"},                  // clam
            {"cabin"},                   // islands
            {"rescue", "aboard"},        // wreck
            {"breach", "anaconda"},      // mangrove: the tar, and what lives there
            {"pump"},                    // cave
            {"breach"},                  // breach
            {},                          // volcano
            {"depart"},                  // moon: leaving at night
            {"tank", "relic"},           // temple: the blue hole of the atoll and what shines at its bottom
            {"hideout"},                 // hideout: behind the waterfall
            {"blade"},                   // graveyard: the steamer that lost its propeller blade
            {"coal", "steam"},           // lighthouse: its coal, and its light to leave by
    };
    private static final int PIXELS = 128 * 128;

    private Drawings() {
    }

    public static int count() {
        return IDS.length;
    }

    public static boolean given(QuestBook book, int i) {
        return (book.drawings & 1 << i) != 0;
    }

    public static int givenCount(QuestBook book) {
        return Integer.bitCount(book.drawings & (1 << IDS.length) - 1);
    }

    private static boolean ready(QuestBook book, int i) {
        if (FROM[i].isEmpty()) {
            return true;
        }
        int from = Chapters.indexOf(FROM[i]);
        return from >= 0 && book.chapter >= from;
    }

    /** The drawing he makes next, or -1 if there is none for now. */
    public static int next(QuestBook book) {
        Chapters.Chapter now = Chapters.current(book);
        if (now != null) {
            for (int i = 0; i < IDS.length; i++) {
                if (!given(book, i) && ready(book, i)) {
                    for (String c : WANTED_BY[i]) {
                        if (c.equals(now.id())) {
                            return i;
                        }
                    }
                }
            }
        }
        for (int i = 0; i < IDS.length; i++) {
            if (!given(book, i) && ready(book, i)) {
                return i;
            }
        }
        return -1;
    }

    public static int byId(String id) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i].equals(id)) {
                return i;
            }
        }
        return -1;
    }

    /** Marks it as given (it is not drawn again). */
    public static void give(QuestBook book, int i) {
        book.drawings |= 1 << i;
        book.setDirty();
    }

    /** The drawing as a map in hand ("Tobia's drawing"); empty if the picture is missing from the jar. */
    public static ItemStack item(ServerLevel level, QuestBook book, int i) {
        MapId id = map(level.getServer().overworld(), book, i);
        if (id == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(Items.FILLED_MAP);
        stack.set(DataComponents.MAP_ID, id);
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.naufraghi.drawing"));
        return stack;
    }

    /** Pictures that are not Tobia's drawings (they hang on walls): their maps are kept in these slots of the book. */
    public static final String WANTED = "wanted", CREW = "crew";
    private static final int WANTED_SLOT = 30, CREW_SLOT = 31;

    /** One of the pictures that hang on walls (the WANTED poster, the crew's portrait) as a map; empty if missing. */
    public static ItemStack poster(ServerLevel level, String id) {
        QuestBook book = QuestBook.get(level.getServer());
        int slot = WANTED.equals(id) ? WANTED_SLOT : CREW_SLOT;
        MapId map = map(level.getServer().overworld(), book, slot, id);
        if (map == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(Items.FILLED_MAP);
        stack.set(DataComponents.MAP_ID, map);
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.naufraghi.poster." + id));
        return stack;
    }

    /** The map of a drawing: made once per world (copies of the same map are the same picture). */
    private static @Nullable MapId map(ServerLevel overworld, QuestBook book, int i) {
        return map(overworld, book, i, IDS[i]);
    }

    private static @Nullable MapId map(ServerLevel overworld, QuestBook book, int i, String name) {
        int saved = book.drawingMaps[i] - 1;
        if (saved >= 0 && overworld.getMapData(new MapId(saved)) != null) {
            return new MapId(saved);
        }
        byte[] colours = picture(name);
        if (colours == null) {
            return null;
        }
        CompoundTag t = new CompoundTag();
        t.putString("dimension", "minecraft:overworld");
        // far from anything: nobody ever stands "on" a drawing
        t.putInt("xCenter", 29_000_000 + i * 128);
        t.putInt("zCenter", 29_000_000);
        t.putByte("scale", (byte) 0);
        t.putByteArray("colors", colours);
        t.putBoolean("trackingPosition", false);
        t.putBoolean("unlimitedTracking", false);
        t.putBoolean("locked", true);
        MapItemSavedData data = MapItemSavedData.CODEC.parse(NbtOps.INSTANCE, t).getOrThrow();
        MapId id = overworld.getFreeMapId();
        overworld.setMapData(id, data);
        book.drawingMaps[i] = id.id() + 1;
        book.setDirty();
        return id;
    }

    private static byte @Nullable [] picture(String id) {
        try (InputStream in = Drawings.class.getResourceAsStream("/naufraghi_drawings/" + id + ".bin")) {
            if (in == null) {
                Naufraghi.LOGGER.error("Tobia's drawing {} is missing", id);
                return null;
            }
            byte[] b = in.readAllBytes();
            if (b.length != PIXELS) {
                Naufraghi.LOGGER.error("Tobia's drawing {} has {} bytes instead of {}", id, b.length, PIXELS);
                return null;
            }
            return b;
        } catch (java.io.IOException e) {
            Naufraghi.LOGGER.error("Cannot read Tobia's drawing {}", id, e);
            return null;
        }
    }
}
