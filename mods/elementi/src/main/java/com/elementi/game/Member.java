package com.elementi.game;

import com.elementi.element.Element;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.jspecify.annotations.Nullable;

/** One player of the match: his element and what he did (for the final panel). */
public final class Member {
    public final UUID id;
    public String name;
    public @Nullable Element element;
    /** Powers used, times he tried what he could not do, half hearts lost because of his price, damage to the dragon, deaths. */
    public int powers;
    public int denied;
    public float pain;
    public float dragon;
    public int deaths;
    /** Things only he could do that he did (portal, eyes, crystals, deep blocks, water). */
    public int exclusives;
    /** Ticks since he left the server (0 = he is here). */
    public int away;

    public Member(UUID id, String name) {
        this.id = id;
        this.name = name;
    }

    Member(UUID id, CompoundTag t) {
        this.id = id;
        this.name = t.getStringOr("name", "?");
        this.element = Element.byId(t.getStringOr("element", ""));
        this.powers = t.getIntOr("powers", 0);
        this.denied = t.getIntOr("denied", 0);
        this.pain = t.getFloatOr("pain", 0.0F);
        this.dragon = t.getFloatOr("dragon", 0.0F);
        this.deaths = t.getIntOr("deaths", 0);
        this.exclusives = t.getIntOr("exclusives", 0);
        this.away = t.getIntOr("away", 0);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("id", this.id.toString());
        t.putString("name", this.name);
        t.putString("element", this.element == null ? "" : this.element.id);
        t.putInt("powers", this.powers);
        t.putInt("denied", this.denied);
        t.putFloat("pain", this.pain);
        t.putFloat("dragon", this.dragon);
        t.putInt("deaths", this.deaths);
        t.putInt("exclusives", this.exclusives);
        t.putInt("away", this.away);
        return t;
    }
}
