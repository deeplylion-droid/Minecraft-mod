package com.elementi.game;

import com.elementi.Elementi;
import com.elementi.element.Element;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** The match, one for the world (saved on the overworld): who is what, and the swap to come. The clients are told, never asked. */
public final class MatchData extends SavedData {
    public static final Codec<MatchData> CODEC = CompoundTag.CODEC.xmap(MatchData::new, MatchData::save);
    public static final SavedDataType<MatchData> TYPE = new SavedDataType<>(Elementi.id("partita"), MatchData::new, CODEC, null);

    public enum Phase {
        IDLE,
        /** The cards are being dealt on everybody's screen. */
        DEAL,
        RUNNING,
        /** The dragon is dead: everybody keeps his element until /elementi ferma. */
        FINISHED;

        public static Phase byId(int i) {
            return i >= 0 && i < values().length ? values()[i] : IDLE;
        }
    }

    public Phase phase = Phase.IDLE;
    public boolean paused;
    /** Ticks of the match (not in pause). */
    public long elapsed;
    /** Ticks left of the scene of the cards. */
    public int deal;
    public @Nullable UUID starter;
    public final List<Member> members = new ArrayList<>();
    /** /elementi dai before the start. */
    public final Map<UUID, Element> prepared = new LinkedHashMap<>();
    /** Minutes between swaps set by command (less than 0 = the file's). */
    public double swapMinutes = -1.0;
    /** Ticks to the next swap (only when there is one). */
    public int nextSwap;
    public int swaps;
    /** The elements to take at the end of the swap's scene. */
    public final Map<UUID, Element> swapping = new LinkedHashMap<>();
    /** Relics already put in some chest, and chests opened since the last one. */
    public final Set<Element> relics = EnumSet.noneOf(Element.class);
    /** The relics somebody already had in his pockets (everybody was told). */
    public final Set<Element> found = EnumSet.noneOf(Element.class);
    public int chests;
    /** Who came too late and only watches: his game mode comes back at the end. */
    public final Map<UUID, GameType> watchers = new LinkedHashMap<>();

    public MatchData() {
    }

    public static MatchData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private MatchData(CompoundTag t) {
        this.phase = Phase.byId(t.getIntOr("phase", 0));
        this.paused = t.getBooleanOr("paused", false);
        this.elapsed = t.getLongOr("elapsed", 0L);
        this.deal = t.getIntOr("deal", 0);
        this.starter = uuid(t.getStringOr("starter", ""));
        for (Tag e : t.getListOrEmpty("members")) {
            if (e instanceof CompoundTag c && uuid(c.getStringOr("id", "")) instanceof UUID id) {
                this.members.add(new Member(id, c));
            }
        }
        elements(t, "prepared", this.prepared);
        elements(t, "swapping", this.swapping);
        this.swapMinutes = t.getDoubleOr("swap_minutes", -1.0);
        this.nextSwap = t.getIntOr("next_swap", 0);
        this.swaps = t.getIntOr("swaps", 0);
        for (Element e : Element.values()) {
            if ((t.getIntOr("relics", 0) & 1 << e.ordinal()) != 0) {
                this.relics.add(e);
            }
            if ((t.getIntOr("found", 0) & 1 << e.ordinal()) != 0) {
                this.found.add(e);
            }
        }
        this.chests = t.getIntOr("chests", 0);
        CompoundTag w = t.getCompoundOrEmpty("watchers");
        for (String key : w.keySet()) {
            UUID id = uuid(key);
            if (id != null) {
                this.watchers.put(id, GameType.byId(w.getIntOr(key, 0)));
            }
        }
    }

    private static void elements(CompoundTag t, String key, Map<UUID, Element> into) {
        CompoundTag c = t.getCompoundOrEmpty(key);
        for (String k : c.keySet()) {
            UUID id = uuid(k);
            Element e = Element.byId(c.getStringOr(k, ""));
            if (id != null && e != null) {
                into.put(id, e);
            }
        }
    }

    private static CompoundTag elements(Map<UUID, Element> map) {
        CompoundTag c = new CompoundTag();
        map.forEach((id, e) -> c.putString(id.toString(), e.id));
        return c;
    }

    private static int bits(Set<Element> set) {
        int bits = 0;
        for (Element e : set) {
            bits |= 1 << e.ordinal();
        }
        return bits;
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("phase", this.phase.ordinal());
        t.putBoolean("paused", this.paused);
        t.putLong("elapsed", this.elapsed);
        t.putInt("deal", this.deal);
        t.putString("starter", this.starter == null ? "" : this.starter.toString());
        ListTag list = new ListTag();
        for (Member m : this.members) {
            list.add(m.save());
        }
        t.put("members", list);
        t.put("prepared", elements(this.prepared));
        t.put("swapping", elements(this.swapping));
        t.putDouble("swap_minutes", this.swapMinutes);
        t.putInt("next_swap", this.nextSwap);
        t.putInt("swaps", this.swaps);
        t.putInt("relics", bits(this.relics));
        t.putInt("found", bits(this.found));
        t.putInt("chests", this.chests);
        CompoundTag w = new CompoundTag();
        this.watchers.forEach((id, mode) -> w.putInt(id.toString(), mode.getId()));
        t.put("watchers", w);
        return t;
    }

    private static @Nullable UUID uuid(String s) {
        try {
            return s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void changed() {
        this.setDirty();
    }

    public @Nullable Member member(UUID id) {
        for (Member m : this.members) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return null;
    }

    /** The powers work: during the match and after the dragon's death, until it is closed. */
    public boolean playing() {
        return this.phase == Phase.RUNNING || this.phase == Phase.FINISHED;
    }

    /** Is there a player (here or gone for a moment) with this element? */
    public boolean has(Element e) {
        for (Member m : this.members) {
            if (m.element == e) {
                return true;
            }
        }
        return false;
    }

    /** After this long without its player an element counts as missing: its relic can turn up. */
    public static final int GONE = 20 * 60 * 4;

    /** Nobody who is here has it. */
    public boolean missing(Element e) {
        for (Member m : this.members) {
            if (m.element == e && m.away < GONE) {
                return false;
            }
        }
        return true;
    }
}
