package com.catena.game;

import com.catena.config.Settings;
import com.catena.guide.Journey;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.jspecify.annotations.Nullable;

/** Two players chained together (three when they are an odd number), in the order of the chain. */
public final class Couple {
    /** Its number: also its colour. */
    public final int id;
    public final List<Member> members = new ArrayList<>();
    /** How far it is on the way to the dragon. */
    public Journey journey = Journey.EMPTY;
    public int deaths;
    public boolean winner;
    /** Put together by hand (/catena coppia), not drawn. */
    public boolean chosen;
    /** What the race panel shows (worked out every second, not saved). */
    public int current;
    public int progress;
    public int max = 1;

    public Couple(int id) {
        this.id = id;
    }

    Couple(CompoundTag t) {
        this(t.getIntOr("id", 0));
        for (Tag e : t.getListOrEmpty("members")) {
            if (e instanceof CompoundTag m) {
                UUID id = MatchData.uuid(m.getStringOr("id", ""));
                if (id != null) {
                    this.members.add(new Member(m, id));
                }
            }
        }
        this.deaths = t.getIntOr("deaths", 0);
        this.winner = t.getBooleanOr("winner", false);
        this.chosen = t.getBooleanOr("chosen", false);
        Tag j = t.get("journey");
        if (j != null) {
            this.journey = Journey.CODEC.parse(NbtOps.INSTANCE, j).result().orElse(Journey.EMPTY);
        }
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("id", this.id);
        ListTag list = new ListTag();
        for (Member m : this.members) {
            list.add(m.save());
        }
        t.put("members", list);
        t.putInt("deaths", this.deaths);
        t.putBoolean("winner", this.winner);
        t.putBoolean("chosen", this.chosen);
        Journey.CODEC.encodeStart(NbtOps.INSTANCE, this.journey).result().ifPresent(j -> t.put("journey", j));
        return t;
    }

    public Colour colour() {
        return Colour.of(this.id);
    }

    public @Nullable Member member(UUID id) {
        for (Member m : this.members) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return null;
    }

    public boolean has(UUID id) {
        return this.member(id) != null;
    }

    public List<String> names() {
        List<String> out = new ArrayList<>();
        for (Member m : this.members) {
            out.add(m.name);
        }
        return out;
    }

    /** "Marigi", or "" when the couples are called by their colour. */
    public String ship() {
        return Settings.get().shipNames ? Names.of(this.names()) : "";
    }

    /** "Mario e Luigi". */
    public String people() {
        List<String> n = this.names();
        if (n.size() < 2) {
            return n.isEmpty() ? "?" : n.get(0);
        }
        return String.join(", ", n.subList(0, n.size() - 1)) + " e " + n.get(n.size() - 1);
    }
}
