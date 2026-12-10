package com.naufraghi.wreck;

import com.mojang.serialization.Codec;
import com.naufraghi.Naufraghi;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The stranded steamer (one per world, on the overworld): where it lies and what the group has done
 * aboard. Its blocks come from the template {@code naufraghi:wreck}; {@link WreckMask} knows which of
 * them belong to the ship.
 */
public final class WreckData extends SavedData {
    public static final Codec<WreckData> CODEC = CompoundTag.CODEC.xmap(WreckData::new, WreckData::save);
    public static final SavedDataType<WreckData> TYPE = new SavedDataType<>(Naufraghi.id("wreck"), WreckData::new, CODEC, null);

    /** Things that are stuck until somebody uses the crowbar on them (bit = index in {@link Wreck#JAMS}). */
    public static final int ALL_JAMMED = (1 << Wreck.JAMS.length) - 1;

    public boolean placed;
    private long origin;
    /** {@link Rotation#ordinal()} of the template (its bow is at +x). */
    public int rotation;
    public long placedAt;
    public long placedDay;
    /** Somebody has set foot on it. */
    public boolean boarded;
    /** The lights still burning from the crash went out on the first night. */
    public boolean lightsOff;
    /** The lockers have been stocked (key, handle, the captain's chest) and the frames, cat and hens put aboard. */
    public boolean stocked;
    public boolean cabinOpen;
    public int jammed = ALL_JAMMED;
    /** The holes in the bow that have been patched (bit = index in WreckLayout.BREACH). */
    public int patched;
    public boolean handleFitted;
    /** Strokes of the pump in the layer being drained, and how many layers of water are gone (0-3). */
    public int strokes;
    public int drained;
    /**
     * Where the ship that saw the signal is going to run aground (the middle of the hull, x and z) and
     * which way its bow will point ({@link Rotation#ordinal()}, -1 = none): kept so that a server that
     * stops while the ship is on its way still has its wreck when it starts again.
     */
    public long crashAt;
    public int crashRot = -1;

    public WreckData() {
    }

    private WreckData(CompoundTag t) {
        this.placed = t.getBooleanOr("placed", false);
        this.origin = t.getLongOr("origin", 0L);
        this.rotation = t.getIntOr("rotation", 0);
        this.placedAt = t.getLongOr("placed_at", 0L);
        this.placedDay = t.getLongOr("placed_day", 0L);
        this.boarded = t.getBooleanOr("boarded", false);
        this.lightsOff = t.getBooleanOr("lights_off", false);
        this.stocked = t.getBooleanOr("stocked", false);
        this.cabinOpen = t.getBooleanOr("cabin_open", false);
        this.jammed = t.getIntOr("jammed", ALL_JAMMED);
        this.patched = t.getIntOr("patched", 0);
        this.handleFitted = t.getBooleanOr("handle_fitted", false);
        this.strokes = t.getIntOr("strokes", 0);
        this.drained = t.getIntOr("drained", 0);
        this.crashAt = t.getLongOr("crash_at", 0L);
        this.crashRot = t.getIntOr("crash_rot", -1);
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("placed", this.placed);
        t.putLong("origin", this.origin);
        t.putInt("rotation", this.rotation);
        t.putLong("placed_at", this.placedAt);
        t.putLong("placed_day", this.placedDay);
        t.putBoolean("boarded", this.boarded);
        t.putBoolean("lights_off", this.lightsOff);
        t.putBoolean("stocked", this.stocked);
        t.putBoolean("cabin_open", this.cabinOpen);
        t.putInt("jammed", this.jammed);
        t.putInt("patched", this.patched);
        t.putBoolean("handle_fitted", this.handleFitted);
        t.putInt("strokes", this.strokes);
        t.putInt("drained", this.drained);
        t.putLong("crash_at", this.crashAt);
        t.putInt("crash_rot", this.crashRot);
        return t;
    }

    public static WreckData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public BlockPos origin() {
        return BlockPos.of(this.origin);
    }

    public Rotation rot() {
        return Rotation.values()[Math.floorMod(this.rotation, 4)];
    }

    /**
     * The wreck lies here now. Everything done aboard starts again: the first time nothing was done yet; a
     * wreck put again by command ({@code /place structure naufraghi:relitto}) is a new one, with its doors
     * stuck, its bow holed and its hold flooded.
     */
    public void place(BlockPos origin, Rotation rotation, long now, long day) {
        this.placed = true;
        this.origin = origin.asLong();
        this.rotation = rotation.ordinal();
        this.placedAt = now;
        this.placedDay = day;
        this.crashRot = -1;
        this.boarded = false;
        this.lightsOff = false;
        this.stocked = false;
        this.cabinOpen = false;
        this.jammed = ALL_JAMMED;
        this.patched = 0;
        this.handleFitted = false;
        this.strokes = 0;
        this.drained = 0;
        this.setDirty();
    }

    public int patchedCount() {
        return Integer.bitCount(this.patched);
    }

    public boolean breachSealed() {
        return this.patchedCount() >= WreckLayout.BREACH.length;
    }
}
