package com.naufraghi.escape;

import com.mojang.serialization.Codec;
import com.naufraghi.Naufraghi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The way off the islands (2.1), one per world: the diving tank, the relic of the sunken temple, the
 * pirates' hideout and the pirates themselves, then what the wreck needs to sail: the reef blown away,
 * the spare propeller blade, coal for the boiler, steam.
 */
public final class EscapeData extends SavedData {
    public static final Codec<EscapeData> CODEC = CompoundTag.CODEC.xmap(EscapeData::new, EscapeData::save);
    public static final SavedDataType<EscapeData> TYPE = new SavedDataType<>(Naufraghi.id("escape"), EscapeData::new, CODEC, null);
    public static final long NONE = Long.MIN_VALUE;

    /** Somebody has had a diving tank (made one or found one). */
    public boolean tank;
    /** The tide blade has been taken from the temple. */
    public boolean relic;
    /** The pirates' treasure has been found (they come the next morning). */
    public boolean hideout;
    public long hideoutDay;
    // ------------------------------------------------------------------ the pirates
    /** {@link Pirates} phase. */
    public int pirates;
    /** The day they come and the time of day they appear on the horizon. */
    public long pirateDay;
    public int pirateTime = 1500;
    /** When the sails appear (game time), where from, where they drop anchor, the ship's rotation (0-3). */
    public long pirateStart = NONE;
    public long pirateFrom = NONE;
    public long pirateAt = NONE;
    public int pirateRot;
    /** The template's origin once the ship is placed. */
    public long pirateOrigin = NONE;
    public @Nullable UUID captain;
    public final List<UUID> crew = new ArrayList<>();
    /** Game time the fuse reaches the powder (after the captain's death), and when the ship went down. */
    public long fuseAt = NONE;
    public long sunkAt = NONE;
    /** The pirates are beaten (the captain is dead). */
    public boolean piratesBeaten;
    /** How many times they have come (they come back if nobody fights them). */
    public int pirateVisits;
    // ------------------------------------------------------------------ the wreck sets sail
    public boolean reef;
    public boolean blade;
    public int coal;
    public boolean steam;
    public long steamAt = NONE;
    public boolean departed;
    public long departedAt = NONE;
    // ------------------------------------------------------------------ the lighthouse
    /** Where the lamp is (once somebody lit it), until when it burns, and whether it was ever lit. */
    public long lamp = NONE;
    public long lampUntil = NONE;
    public boolean lampEver;

    public EscapeData() {
    }

    private EscapeData(CompoundTag t) {
        this.tank = t.getBooleanOr("tank", false);
        this.relic = t.getBooleanOr("relic", false);
        this.hideout = t.getBooleanOr("hideout", false);
        this.hideoutDay = t.getLongOr("hideout_day", 0);
        this.pirates = t.getIntOr("pirates", 0);
        this.pirateDay = t.getLongOr("pirate_day", 0);
        this.pirateTime = t.getIntOr("pirate_time", 1500);
        this.pirateStart = t.getLongOr("pirate_start", NONE);
        this.pirateFrom = t.getLongOr("pirate_from", NONE);
        this.pirateAt = t.getLongOr("pirate_at", NONE);
        this.pirateRot = t.getIntOr("pirate_rot", 0);
        this.pirateOrigin = t.getLongOr("pirate_origin", NONE);
        this.captain = t.read("captain", UUIDUtil.CODEC).orElse(null);
        t.read("crew", UUIDUtil.CODEC.listOf()).ifPresent(this.crew::addAll);
        this.fuseAt = t.getLongOr("fuse_at", NONE);
        this.sunkAt = t.getLongOr("sunk_at", NONE);
        this.piratesBeaten = t.getBooleanOr("pirates_beaten", false);
        this.pirateVisits = t.getIntOr("pirate_visits", 0);
        this.reef = t.getBooleanOr("reef", false);
        this.blade = t.getBooleanOr("blade", false);
        this.coal = t.getIntOr("coal", 0);
        this.steam = t.getBooleanOr("steam", false);
        this.steamAt = t.getLongOr("steam_at", NONE);
        this.departed = t.getBooleanOr("departed", false);
        this.departedAt = t.getLongOr("departed_at", NONE);
        this.lamp = t.getLongOr("lamp", NONE);
        this.lampUntil = t.getLongOr("lamp_until", NONE);
        this.lampEver = t.getBooleanOr("lamp_ever", false);
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("tank", this.tank);
        t.putBoolean("relic", this.relic);
        t.putBoolean("hideout", this.hideout);
        t.putLong("hideout_day", this.hideoutDay);
        t.putInt("pirates", this.pirates);
        t.putLong("pirate_day", this.pirateDay);
        t.putInt("pirate_time", this.pirateTime);
        t.putLong("pirate_start", this.pirateStart);
        t.putLong("pirate_from", this.pirateFrom);
        t.putLong("pirate_at", this.pirateAt);
        t.putInt("pirate_rot", this.pirateRot);
        t.putLong("pirate_origin", this.pirateOrigin);
        if (this.captain != null) {
            t.store("captain", UUIDUtil.CODEC, this.captain);
        }
        t.store("crew", UUIDUtil.CODEC.listOf(), List.copyOf(this.crew));
        t.putLong("fuse_at", this.fuseAt);
        t.putLong("sunk_at", this.sunkAt);
        t.putBoolean("pirates_beaten", this.piratesBeaten);
        t.putInt("pirate_visits", this.pirateVisits);
        t.putBoolean("reef", this.reef);
        t.putBoolean("blade", this.blade);
        t.putInt("coal", this.coal);
        t.putBoolean("steam", this.steam);
        t.putLong("steam_at", this.steamAt);
        t.putBoolean("departed", this.departed);
        t.putLong("departed_at", this.departedAt);
        t.putLong("lamp", this.lamp);
        t.putLong("lamp_until", this.lampUntil);
        t.putBoolean("lamp_ever", this.lampEver);
        return t;
    }

    public static EscapeData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static @Nullable BlockPos pos(long l) {
        return l == NONE ? null : BlockPos.of(l);
    }
}
