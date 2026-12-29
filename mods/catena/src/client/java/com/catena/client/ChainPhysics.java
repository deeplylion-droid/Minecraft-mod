package com.catena.client;

import com.catena.ModSounds;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The chain on this client: keeps the local player within reach of whoever is on the other end. Every client moves only
 * its own player (movement is the client's in Minecraft), by its share of the correction: who holds on (crouching on
 * the ground) does not move, who is in the air swings from the other, who walks away drags the other along.
 */
public final class ChainPhysics {
    private ChainPhysics() {
    }

    /** Beyond the length by this much, the correction is immediate. */
    private static final double HARD = 0.8;
    /** Stretched further than this (a pearl, lag): no yanking, the server brings the two together. */
    private static final double GIVE_UP = 4.0;
    /** How much of his speed who drags the other loses at every tick (0.25 = walks at a bit more than half his speed). */
    private static final double DRAG = 0.25;
    /** Climbing up the chain against a wall (blocks a tick). */
    private static final double CLIMB = 0.15;
    /** Most a correction or a drag may move a player in one tick (blocks). */
    private static final double MAX_STEP = 0.9;
    /** After a teleport (yours or the other's) the chain waits a moment: positions are still arriving. */
    private static final int SETTLE_TICKS = 10;

    private static long lastTight;
    private static Vec3 lastMine;
    private static final Map<Integer, Vec3> LAST_OTHER = new HashMap<>();
    private static int settle;
    /** The reach as it is now: a chain that gets shorter is reeled in this much at every tick. */
    private static double shownReach;
    private static final double SHRINK = 0.2;
    /** Ticks the other has not come along while this player walks away: he is stuck against something. */
    private static int stuck;
    /** How fast the other has been coming along lately (blocks a tick), and whether this player is dragging him. */
    private static double coming;
    private static boolean drags;
    /** Whoever has just yanked this player, and for how long he keeps reeling him in (up from a hole, over the edge). */
    private static int reelBy;
    private static int reel;
    /** The local player hangs from the chain. */
    public static boolean hanging;
    /** Somebody hangs from the local player. */
    public static boolean holding;
    /** 0 = slack, 1 = as tight as it gets. */
    public static float tension;

    public static void reset() {
        lastMine = null;
        LAST_OTHER.clear();
        settle = 0;
        stuck = 0;
        coming = 0.0;
        drags = false;
        reel = 0;
        hanging = holding = false;
        tension = 0.0F;
    }

    public static void tick(Minecraft mc) {
        hanging = false;
        holding = false;
        tension = 0.0F;
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null || me.isSpectator() || !me.isAlive() || me.isRemoved()) {
            return;
        }
        double reach = ClientGame.chains().reach();
        shownReach = shownReach > reach ? Math.max(reach, shownReach - SHRINK) : reach;
        List<ClientGame.Link> links = ClientGame.of(me);
        for (ClientGame.Link l : links) {
            tension = Math.max(tension, tension(l));
        }
        Entity body = me;
        if (me.isPassenger()) {
            body = me.getControlledVehicle();
            if (body == null) {
                // a minecart, somebody else's horse...: it moves us, the server keeps the two together
                return;
            }
        }
        // teleports (commands, pearls, the server bringing the two together) are not movement
        Vec3 here = me.position();
        if (lastMine != null && lastMine.distanceToSqr(here) > 4.5 * 4.5) {
            settle = SETTLE_TICKS;
        }
        lastMine = here;
        for (ClientGame.Link l : links) {
            Player other = l.other(me);
            Vec3 there = other.position();
            Vec3 before = LAST_OTHER.put(other.getId(), there);
            if (before != null && before.distanceToSqr(there) > 4.5 * 4.5) {
                settle = SETTLE_TICKS;
            }
        }
        if (settle > 0) {
            settle--;
            return;
        }
        for (ClientGame.Link l : links) {
            Player other = l.other(me);
            if (other.isAlive()) {
                apply(mc, me, body, other);
            }
        }
        reelIn(me);
        if (me.level().getGameTime() % 200 == 0) {
            LAST_OTHER.keySet().removeIf(id -> me.level().getEntity(id) == null);
        }
    }

    /** Yanked: the push comes from the server; from here the other keeps pulling for a moment. */
    public static void yanked(int by) {
        reelBy = by;
        reel = 34;
    }

    private static void reelIn(LocalPlayer me) {
        if (reel <= 0) {
            return;
        }
        reel--;
        Entity by = me.level().getEntity(reelBy);
        if (by == null || me.isPassenger() || reel < 30 && me.onGround()) {
            reel = 0;
            return;
        }
        double dx = by.getX() - me.getX();
        double dz = by.getZ() - me.getZ();
        double h = Math.sqrt(dx * dx + dz * dz);
        if (h < 1.3) {
            return;
        }
        Vec3 v = me.getDeltaMovement();
        double along = (v.x * dx + v.z * dz) / h;
        double want = Math.min(0.4, 0.12 + 0.07 * h);
        if (along < want) {
            me.setDeltaMovement(v.add(dx / h * (want - along), 0.0, dz / h * (want - along)));
        }
    }

    /** How tight a chain is, for whoever looks at it. */
    public static float tension(ClientGame.Link l) {
        if (!l.a().isAlive() || !l.b().isAlive()) {
            return 0.0F;
        }
        double d = center(l.a()).distanceTo(center(l.b()));
        double reach = ClientGame.chains().reach();
        double from = Math.max(0.6, reach * 0.62);
        return (float) Math.max(0.0, Math.min(1.0, (d - from) / Math.max(0.3, reach - 0.1 - from)));
    }

    private static boolean airborne(Player p) {
        return !p.onGround() && !p.isInWater() && !p.isInLava() && !p.onClimbable();
    }

    /** Holding on: crouching on solid ground (or riding something). */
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
        double len = Math.sqrt(x * x + z * z);
        return (x * n.x + z * n.z) / len < -0.25;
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
        if (meAir && !otherAir) {
            return 1.0;
        }
        if (!meAir && otherAir) {
            return 0.35;
        }
        // on their feet, both: who walks away drags the other (and is slowed down); both away = nobody moves
        boolean mineAway = pulling(me, n);
        boolean theirsAway = theirOut > 0.025;
        coming += (Math.max(0.0, -theirOut) - coming) * 0.15;
        stuck = mineAway && !theirsAway && coming < 0.02 ? stuck + 1 : 0;
        drags = mineAway && !theirsAway && stuck < 12;
        return mineAway == theirsAway ? 0.5 : mineAway ? drags ? 0.12 : 0.9 : 0.9;
    }

    static Vec3 center(Entity e) {
        return e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
    }

    private static void apply(Minecraft mc, LocalPlayer me, Entity body, Player other) {
        Vec3 delta = center(other).subtract(center(me));
        double d = delta.length();
        if (d < 1.0E-4) {
            return;
        }
        double limit = shownReach;
        double length = limit - (ClientGame.chains().reach() - ClientGame.chains().length());
        if (d > limit + GIVE_UP) {
            return;
        }
        Vec3 n = delta.scale(1.0 / d);
        Vec3 v = body.getDeltaMovement();
        Vec3 otherVel = other.position().subtract(other.xo, other.yo, other.zo);
        double theirOut = otherVel.dot(n);
        drags = false;
        double share = share(me, other, n, theirOut);
        if (ClientGame.chains().rubber() && d > length) {
            // rubber: a bungee that wants to bring you back, harder and harder
            double pull = (d - length) * 0.034 * Math.min(1.0, share * 2.0);
            if (me.onGround()) {
                pull *= 1.7;
            }
            v = v.add(n.scale(pull));
        }
        boolean tight = d > limit;
        if (tight && share > 0.0) {
            double excess = d - limit;
            if (share < 0.5 && !anchored(me)) {
                // far beyond the length: the chain holds, whatever the other is doing
                share = Math.max(share, Math.min(1.0, (excess - 1.1) / 0.6) * 0.9);
            }
            // pulled back within reach (with collisions: never through walls); who drags is only slowed down
            double k = excess > HARD ? 1.0 : 0.5;
            if (!drags || share > 0.2) {
                body.move(MoverType.SELF, n.scale(Math.min(MAX_STEP, excess * share * k)));
            }
            // no more moving away (dragging is slow); dragged along by somebody who walks away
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
                me.jumpFromGround();
                v = new Vec3(v.x, Math.max(v.y, me.getDeltaMovement().y), v.z);
            }
            if (airborne(me)) {
                // swinging: a little air drag so it does not go on forever
                v = new Vec3(v.x * 0.98, v.y, v.z * 0.98);
            }
            if ((excess > 0.3 || follow > 0.25) && me.level().getGameTime() - lastTight > 24) {
                lastTight = me.level().getGameTime();
                me.level().playLocalSound(me.getX(), me.getY(), me.getZ(), ModSounds.TIGHT, SoundSource.PLAYERS, 0.3F,
                        0.9F + me.getRandom().nextFloat() * 0.3F, false);
            }
        }
        // hanging below the other: hold jump to climb up the chain
        boolean above = other.getY() - me.getY() > 1.0;
        if (above && airborne(me) && !airborne(other) && d > limit - 0.6) {
            hanging = true;
        }
        boolean wall = me.horizontalCollision && other.getY() - me.getY() > -0.7;
        if ((above || wall) && airborne(me) && !airborne(other) && d > 1.2 && mc.options.keyJump.isDown()) {
            hanging = above;
            v = new Vec3(v.x * 0.7, Math.max(v.y, 0.0), v.z * 0.7);
            // up along the chain; against a wall straight up, and over the edge at the end of it
            body.move(MoverType.SELF, wall ? new Vec3(n.x * 0.16, CLIMB, n.z * 0.16) : n.scale(0.16));
            me.resetFallDistance();
        }
        if (other.getY() - me.getY() < -1.0 && airborne(other) && !airborne(me) && d > limit - 0.6) {
            holding = true;
        }
        body.setDeltaMovement(v);
    }
}
