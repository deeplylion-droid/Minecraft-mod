package com.vincoli.client;

import com.vincoli.rule.Ties;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The rope on this client: keeps the local player within reach of whoever is on the other end. Every client moves only its
 * own player, by its share of the correction: who holds on (crouching on the ground) does not move, who is in the air
 * swings from the other, who walks away drags the other along. (A light version of the mod Catena.)
 */
public final class RopePhysics {
    private RopePhysics() {
    }

    /** Beyond the length by this much, the correction is immediate. */
    private static final double HARD = 0.8;
    /** Stretched further than this (a pearl, lag): no yanking, the server brings the two together. */
    private static final double GIVE_UP = 4.0;
    /** How much of his speed who drags the other loses at every tick. */
    private static final double DRAG = 0.25;
    /** Climbing up the rope against a wall (blocks a tick). */
    private static final double CLIMB = 0.15;
    private static final double MAX_STEP = 0.9;
    /** After a teleport (yours or the other's) the rope waits a moment: positions are still arriving. */
    private static final int SETTLE_TICKS = 10;

    private static Vec3 lastMine;
    private static final Map<Integer, Vec3> LAST_OTHER = new HashMap<>();
    private static int settle;
    /** Ticks the other has not come along while this player walks away: he is stuck against something. */
    private static int stuck;
    private static double coming;
    private static boolean drags;

    public static void reset() {
        lastMine = null;
        LAST_OTHER.clear();
        settle = 0;
        stuck = 0;
        coming = 0.0;
        drags = false;
    }

    public static void tick(Minecraft mc) {
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null || me.isSpectator() || !me.isAlive() || me.isRemoved()) {
            return;
        }
        List<ClientGame.Tie> ties = ClientGame.ties().stream().filter(t -> t.a() == me || t.b() == me).toList();
        if (ties.isEmpty()) {
            lastMine = null;
            LAST_OTHER.clear();
            return;
        }
        Entity body = me;
        if (me.isPassenger()) {
            body = me.getControlledVehicle();
            if (body == null) {
                return;
            }
        }
        Vec3 here = me.position();
        if (lastMine != null && lastMine.distanceToSqr(here) > 4.5 * 4.5) {
            settle = SETTLE_TICKS;
        }
        lastMine = here;
        for (ClientGame.Tie t : ties) {
            Player other = t.other(me);
            Vec3 before = LAST_OTHER.put(other.getId(), other.position());
            if (before != null && before.distanceToSqr(other.position()) > 4.5 * 4.5) {
                settle = SETTLE_TICKS;
            }
        }
        if (settle > 0) {
            settle--;
            return;
        }
        for (ClientGame.Tie t : ties) {
            Player other = t.other(me);
            if (other.isAlive()) {
                apply(mc, me, body, other);
            }
        }
    }

    private static boolean airborne(Player p) {
        return !p.onGround() && !p.isInWater() && !p.isInLava() && !p.onClimbable();
    }

    private static boolean anchored(Player p) {
        return p.isPassenger() || p.onGround() && p.isShiftKeyDown();
    }

    /** Is the player pressing the keys to go away from the other ({@code n} = towards the other)? */
    private static boolean pulling(LocalPlayer me, Vec3 n) {
        Input in = me.input.keyPresses;
        double f = (in.forward() ? 1.0 : 0.0) - (in.backward() ? 1.0 : 0.0);
        double l = (in.left() ? 1.0 : 0.0) - (in.right() ? 1.0 : 0.0);
        if (f == 0.0 && l == 0.0) {
            return false;
        }
        double yaw = Math.toRadians(me.getYRot());
        double x = -Math.sin(yaw) * f + Math.cos(yaw) * l;
        double z = Math.cos(yaw) * f + Math.sin(yaw) * l;
        return (x * n.x + z * n.z) / Math.sqrt(x * x + z * z) < -0.25;
    }

    /** How much of the stretch this player takes: 0 = holds still, 1 = takes it all. */
    private static double share(LocalPlayer me, Player other, Vec3 n, double theirOut) {
        boolean mine = anchored(me);
        boolean theirs = anchored(other);
        if (mine != theirs) {
            return mine ? 0.0 : 1.0;
        }
        boolean meAir = airborne(me) || me.getAbilities().flying;
        boolean otherAir = airborne(other) || other.getAbilities().flying;
        if (meAir != otherAir) {
            return meAir ? 1.0 : 0.35;
        }
        boolean mineAway = pulling(me, n);
        boolean theirsAway = theirOut > 0.025;
        coming += (Math.max(0.0, -theirOut) - coming) * 0.15;
        stuck = mineAway && !theirsAway && coming < 0.02 ? stuck + 1 : 0;
        drags = mineAway && !theirsAway && stuck < 12;
        return mineAway == theirsAway ? 0.5 : mineAway ? drags ? 0.12 : 0.9 : 0.9;
    }

    private static Vec3 center(Entity e) {
        return e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
    }

    private static void apply(Minecraft mc, LocalPlayer me, Entity body, Player other) {
        Vec3 delta = center(other).subtract(center(me));
        double d = delta.length();
        double limit = ClientGame.rope() + Ties.SLACK;
        if (d < 1.0E-4 || d > limit + GIVE_UP) {
            return;
        }
        Vec3 n = delta.scale(1.0 / d);
        Vec3 v = body.getDeltaMovement();
        double theirOut = other.position().subtract(other.xo, other.yo, other.zo).dot(n);
        drags = false;
        double share = share(me, other, n, theirOut);
        if (d > limit && share > 0.0) {
            double excess = d - limit;
            if (share < 0.5 && !anchored(me)) {
                share = Math.max(share, Math.min(1.0, (excess - 1.1) / 0.6) * 0.9);
            }
            if (!drags || share > 0.2) {
                body.move(MoverType.SELF, n.scale(Math.min(MAX_STEP, excess * share * (excess > HARD ? 1.0 : 0.5))));
            }
            double myOut = -v.dot(n);
            if (myOut > 0.0) {
                v = v.add(n.scale(myOut * Math.max(DRAG, Math.min(1.0, share * 2.0))));
            }
            double toward = v.dot(n);
            double follow = Math.min(MAX_STEP, theirOut * Math.min(1.0, share * 2.0));
            if (follow > toward) {
                v = v.add(n.scale(follow - toward));
            }
            if (body == me && me.onGround() && me.horizontalCollision && share >= 0.5 && (theirOut > 0.02 || excess > 0.25)) {
                // dragged against a step: up and over it
                v = new Vec3(v.x, Math.max(v.y, 0.42), v.z);
            }
            if (airborne(me)) {
                v = new Vec3(v.x * 0.98, v.y, v.z * 0.98);
            }
        }
        // hanging below the other: hold jump to climb up the rope
        boolean above = other.getY() - me.getY() > 1.0;
        boolean wall = me.horizontalCollision && other.getY() - me.getY() > -0.7;
        if ((above || wall) && airborne(me) && !airborne(other) && d > 1.2 && mc.options.keyJump.isDown()) {
            v = new Vec3(v.x * 0.7, Math.max(v.y, 0.0), v.z * 0.7);
            body.move(MoverType.SELF, wall ? new Vec3(n.x * 0.16, CLIMB, n.z * 0.16) : n.scale(0.16));
            me.resetFallDistance();
        }
        body.setDeltaMovement(v);
    }
}
