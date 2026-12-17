package com.tsunami.util;

import com.tsunami.element.Element;
import com.tsunami.game.TsunamiData;
import com.tsunami.game.WaveMath;
import com.tsunami.net.Net;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

/** Effects drawn by the clients (the server says what and where; see the client's FxClient). */
public final class Fx {
    private Fx() {
    }

    public static final int RING = 0;
    public static final int SHAKE = 1;
    public static final int SPLASH = 2;
    public static final int ESSENCE = 3;
    public static final int BLAST = 4;
    public static final int BEAM = 5;
    public static final int BLACK_HOLE = 6;
    public static final int STEP = 7;
    public static final int ROOTS = 8;
    public static final int SPIKES = 9;
    public static final int CLOUD = 10;
    public static final int ERUPTION = 11;
    public static final int SHOCKWAVE = 12;
    public static final int HEAL = 13;
    public static final int ARRIVAL = 14;
    public static final int TREE = 15;
    // version 1.1
    /** A jagged lightning arc from (x, y, z) to (x2, y2, z2). */
    public static final int ARC = 16;
    /** Where a lightning will strike: a ring that pulses until it falls (zone). */
    public static final int STRIKE = 17;
    /** A tornado travelling from (x, y, z) to the zone's end (zone: x2 radius, y2 delay, z2 duration, value = yaw). */
    public static final int TORNADO = 18;
    /** Quicksand swirling on the ground (zone). */
    public static final int QUICKSAND = 19;
    /** A pool of molten gold (zone). */
    public static final int GOLD_POOL = 20;
    /** A cube of glitch that deletes what is inside (zone). */
    public static final int DELETE = 21;
    /** The sandworm bursting out of the ground (zone). */
    public static final int WORM = 22;
    /** The golden beam of the Midas touch, from (x, y, z) to (x2, y2, z2). */
    public static final int MIDAS = 23;
    /** The lag of the glitch on this player's screen ({@code other} = ticks). */
    public static final int LAG = 24;
    /** A black hole collapsing (zone end). */
    public static final int COLLAPSE = 25;
    /** A blinding white flash for who sees it ({@code value} = strength). */
    public static final int FLASH = 26;
    /** A puff of glitch pixels (a clone gone, a jump of the glitch). */
    public static final int GLITCH_PUFF = 27;

    public static Net.Fx fx(int kind, int entity, int other, double x, double y, double z, double x2, double y2, double z2, float value) {
        return new Net.Fx(kind, entity, other, (float) x, (float) y, (float) z, (float) x2, (float) y2, (float) z2, value);
    }

    /** Sends to every player within {@code range} blocks of the point. */
    public static void near(ServerLevel level, double x, double y, double z, double range, Net.Fx fx) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(x, y, z) <= range * range) {
                Net.send(p, fx);
            }
        }
    }

    public static void ring(ServerLevel level, double x, double y, double z, float radius) {
        near(level, x, y, z, 96, fx(RING, -1, -1, x, y, z, 0, 0, 0, radius));
    }

    public static void shake(ServerPlayer p, float strength, int ticks) {
        Net.send(p, fx(SHAKE, -1, ticks, p.getX(), p.getY(), p.getZ(), 0, 0, 0, strength));
    }

    /** Everybody near the bunker feels it. */
    public static void shakeAll(ServerLevel level, TsunamiData d, float strength, int ticks) {
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - d.cx;
            double dz = p.getZ() - d.cz;
            if (dx * dx + dz * dz < (WaveMath.ZONE + 60) * (WaveMath.ZONE + 60)) {
                shake(p, strength, ticks);
            }
        }
    }

    public static void splash(ServerLevel level, double x, double y, double z, Element e) {
        near(level, x, y, z, 128, fx(SPLASH, -1, e.ordinal(), x, y, z, 0, 0, 0, 1.0F));
    }

    /** A sound heard from far away (the titans): loud enough to reach every player near the bunker. */
    public static void farSound(ServerLevel level, double x, double y, double z, SoundEvent sound, float pitch) {
        level.playSound(null, x, y, z, sound, SoundSource.HOSTILE, 18.0F, pitch);
    }

    public static void essence(ServerPlayer p, Element e, int amount) {
        Net.send(p, fx(ESSENCE, p.getId(), e.ordinal(), p.getX(), p.getY(), p.getZ(), 0, 0, 0, amount));
    }

    /** A lightning arc between two points (chain lightning, the storm spirits, the spear). */
    public static void arc(ServerLevel level, double x, double y, double z, double x2, double y2, double z2) {
        near(level, x, y, z, 160, fx(ARC, -1, Element.TEMPESTA.ordinal(), x, y, z, x2, y2, z2, 1.0F));
    }

    /** An effect seen by everybody near (powers, bosses). */
    public static void show(ServerLevel level, int kind, Entity source, Element e, double x, double y, double z, double x2, double y2, double z2,
            float value) {
        near(level, x, y, z, 160, fx(kind, source == null ? -1 : source.getId(), e == null ? -1 : e.ordinal(), x, y, z, x2, y2, z2, value));
    }

    /** The end of the game: fireworks round the bunker. */
    public static void fireworks(ServerLevel level, TsunamiData d, long now) {
        if (now % 8 != 0) {
            return;
        }
        RandomSource r = level.getRandom();
        double a = r.nextDouble() * Math.PI * 2;
        double x = d.cx + 0.5 + Math.cos(a) * 12;
        double z = d.cz + 0.5 + Math.sin(a) * 12;
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        IntArrayList colours = new IntArrayList();
        for (Element e : Element.ALL) {
            if (r.nextInt(3) == 0 || colours.isEmpty()) {
                colours.add(e.colour);
            }
        }
        FireworkExplosion.Shape[] shapes = FireworkExplosion.Shape.values();
        FireworkExplosion boom = new FireworkExplosion(shapes[r.nextInt(shapes.length)], colours, new IntArrayList(), r.nextBoolean(), r.nextBoolean());
        rocket.set(DataComponents.FIREWORKS, new Fireworks(1 + r.nextInt(2), List.of(boom)));
        level.addFreshEntity(new FireworkRocketEntity(level, x, d.base + 1, z, rocket));
    }
}
