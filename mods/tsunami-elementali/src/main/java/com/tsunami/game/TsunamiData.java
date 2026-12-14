package com.tsunami.game;

import com.mojang.serialization.Codec;
import com.tsunami.Tsunami;
import com.tsunami.bunker.Upgrade;
import com.tsunami.element.Element;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The whole game, one for the world (saved on the overworld): where the bunker is and what it has, the
 * team's essences, which element comes next and how far its tsunami got.
 */
public final class TsunamiData extends SavedData {
    public static final Codec<TsunamiData> CODEC = CompoundTag.CODEC.xmap(TsunamiData::new, TsunamiData::save);
    public static final SavedDataType<TsunamiData> TYPE = new SavedDataType<>(Tsunami.id("game"), TsunamiData::new, CODEC, null);

    // ------------------------------------------------------------------ the bunker
    public boolean bunker;
    public int cx;
    /** Y of the dome's floor (the top of the platform). */
    public int base;
    public int cz;
    /** Where the door looks (horizontal). */
    public Direction facing = Direction.SOUTH;
    public long upgrades;
    /** The side of the town (yaw from the bunker), NaN if the world did not plan one. */
    public float townYaw = Float.NaN;
    /** The side the last titan came from. */
    public float lastYaw;
    /** Rooms being built right now are finished from the saved list when the server starts again. */
    public final List<String> building = new ArrayList<>();

    // ------------------------------------------------------------------ the team
    public final int[] bank = new int[Element.values().length];
    /** Essences taken in all (for the end titles). */
    public final int[] earned = new int[Element.values().length];
    public int defeated;
    /** The gauntlet's powers the team has unlocked (bit = Power.ordinal()). */
    public int powers;

    // ------------------------------------------------------------------ the round
    public int element;
    public Phase phase = Phase.IDLE;
    public long phaseStart;
    public long phaseEnd;
    public double tx;
    public double ty;
    public double tz;
    public float tyaw;
    /** When the titan started to rise. */
    public long titanStart;
    public double ox;
    public double oz;
    public float dx;
    public float dz;
    public long waveStart;
    public float speed;
    public float height;
    public float floodTop;
    public long recedeStart;
    public int recedeTicks;
    public long breachStart;
    public float integrity = 100.0F;
    public boolean doorOpen;
    public boolean frontHit;
    /** Glass blown out by a breach, put back when the flood is gone. */
    public final List<BlockPos> holes = new ArrayList<>();
    public int siegeLeft;
    public int siegeWaves;
    public UUID boss;
    public int tsunamis;
    public int deaths;
    public long wonAt;

    public TsunamiData() {
    }

    private TsunamiData(CompoundTag t) {
        this.bunker = t.getBooleanOr("bunker", false);
        this.cx = t.getIntOr("cx", 0);
        this.base = t.getIntOr("base", 64);
        this.cz = t.getIntOr("cz", 0);
        this.facing = Direction.from2DDataValue(t.getIntOr("facing", 0));
        this.upgrades = t.getLongOr("upgrades", 0L);
        this.townYaw = t.getFloatOr("town_yaw", Float.NaN);
        this.lastYaw = t.getFloatOr("last_yaw", 0.0F);
        for (Tag e : t.getListOrEmpty("building")) {
            e.asString().ifPresent(this.building::add);
        }
        int[] b = t.getIntArray("bank").orElse(new int[0]);
        System.arraycopy(b, 0, this.bank, 0, Math.min(b.length, this.bank.length));
        int[] e = t.getIntArray("earned").orElse(new int[0]);
        System.arraycopy(e, 0, this.earned, 0, Math.min(e.length, this.earned.length));
        this.defeated = t.getIntOr("defeated", 0);
        this.powers = t.getIntOr("powers", 0);
        this.element = t.getIntOr("element", 0);
        this.phase = Phase.byId(t.getIntOr("phase", 0));
        this.phaseStart = t.getLongOr("phase_start", 0L);
        this.phaseEnd = t.getLongOr("phase_end", 0L);
        this.tx = t.getDoubleOr("tx", 0);
        this.ty = t.getDoubleOr("ty", 0);
        this.tz = t.getDoubleOr("tz", 0);
        this.tyaw = t.getFloatOr("tyaw", 0);
        this.titanStart = t.getLongOr("titan_start", 0L);
        this.ox = t.getDoubleOr("ox", 0);
        this.oz = t.getDoubleOr("oz", 0);
        this.dx = t.getFloatOr("dx", 0);
        this.dz = t.getFloatOr("dz", 1);
        this.waveStart = t.getLongOr("wave_start", 0L);
        this.speed = t.getFloatOr("speed", 0);
        this.height = t.getFloatOr("height", 0);
        this.floodTop = t.getFloatOr("flood_top", 0);
        this.recedeStart = t.getLongOr("recede_start", 0L);
        this.recedeTicks = t.getIntOr("recede_ticks", 0);
        this.breachStart = t.getLongOr("breach_start", 0L);
        this.integrity = t.getFloatOr("integrity", 100.0F);
        this.doorOpen = t.getBooleanOr("door_open", false);
        this.frontHit = t.getBooleanOr("front_hit", false);
        for (Tag h : t.getListOrEmpty("holes")) {
            if (h instanceof LongTag l) {
                this.holes.add(BlockPos.of(l.longValue()));
            }
        }
        this.siegeLeft = t.getIntOr("siege_left", 0);
        this.siegeWaves = t.getIntOr("siege_waves", 0);
        String boss = t.getStringOr("boss", "");
        if (!boss.isEmpty()) {
            try {
                this.boss = UUID.fromString(boss);
            } catch (IllegalArgumentException ignored) {
                this.boss = null;
            }
        }
        this.tsunamis = t.getIntOr("tsunamis", 0);
        this.deaths = t.getIntOr("deaths", 0);
        this.wonAt = t.getLongOr("won_at", 0L);
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("bunker", this.bunker);
        t.putInt("cx", this.cx);
        t.putInt("base", this.base);
        t.putInt("cz", this.cz);
        t.putInt("facing", this.facing.get2DDataValue());
        t.putLong("upgrades", this.upgrades);
        t.putFloat("town_yaw", this.townYaw);
        t.putFloat("last_yaw", this.lastYaw);
        ListTag building = new ListTag();
        for (String s : this.building) {
            building.add(net.minecraft.nbt.StringTag.valueOf(s));
        }
        t.put("building", building);
        t.putIntArray("bank", this.bank.clone());
        t.putIntArray("earned", this.earned.clone());
        t.putInt("defeated", this.defeated);
        t.putInt("powers", this.powers);
        t.putInt("element", this.element);
        t.putInt("phase", this.phase.ordinal());
        t.putLong("phase_start", this.phaseStart);
        t.putLong("phase_end", this.phaseEnd);
        t.putDouble("tx", this.tx);
        t.putDouble("ty", this.ty);
        t.putDouble("tz", this.tz);
        t.putFloat("tyaw", this.tyaw);
        t.putLong("titan_start", this.titanStart);
        t.putDouble("ox", this.ox);
        t.putDouble("oz", this.oz);
        t.putFloat("dx", this.dx);
        t.putFloat("dz", this.dz);
        t.putLong("wave_start", this.waveStart);
        t.putFloat("speed", this.speed);
        t.putFloat("height", this.height);
        t.putFloat("flood_top", this.floodTop);
        t.putLong("recede_start", this.recedeStart);
        t.putInt("recede_ticks", this.recedeTicks);
        t.putLong("breach_start", this.breachStart);
        t.putFloat("integrity", this.integrity);
        t.putBoolean("door_open", this.doorOpen);
        t.putBoolean("front_hit", this.frontHit);
        ListTag holes = new ListTag();
        for (BlockPos p : this.holes) {
            holes.add(LongTag.valueOf(p.asLong()));
        }
        t.put("holes", holes);
        t.putInt("siege_left", this.siegeLeft);
        t.putInt("siege_waves", this.siegeWaves);
        t.putString("boss", this.boss == null ? "" : this.boss.toString());
        t.putInt("tsunamis", this.tsunamis);
        t.putInt("deaths", this.deaths);
        t.putLong("won_at", this.wonAt);
        return t;
    }

    public static TsunamiData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public void changed() {
        this.setDirty();
    }

    public Element element() {
        return Element.byIndex(this.element);
    }

    public boolean has(Upgrade u) {
        return (this.upgrades & u.bit()) != 0;
    }

    public boolean beaten(Element e) {
        return (this.defeated & (1 << e.ordinal())) != 0;
    }

    public BlockPos centre() {
        return new BlockPos(this.cx, this.base, this.cz);
    }

    public boolean canPay(int[] cost) {
        for (int i = 0; i < cost.length; i++) {
            if (this.bank[i] < cost[i]) {
                return false;
            }
        }
        return true;
    }

    public void pay(int[] cost) {
        for (int i = 0; i < cost.length; i++) {
            this.bank[i] -= cost[i];
        }
        this.setDirty();
    }

    /** Forgets the round in progress (a new bunker, or starting again). */
    public void clearRound() {
        this.phase = Phase.IDLE;
        this.phaseStart = 0;
        this.phaseEnd = 0;
        this.waveStart = 0;
        this.recedeStart = 0;
        this.breachStart = 0;
        this.integrity = 100.0F;
        this.frontHit = false;
        this.siegeLeft = 0;
        this.siegeWaves = 0;
        this.boss = null;
        this.setDirty();
    }
}
