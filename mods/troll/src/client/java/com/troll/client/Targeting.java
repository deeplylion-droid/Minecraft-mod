package com.troll.client;

import com.troll.client.screen.WheelScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Whom the king is looking at: the player under the crosshair, or the nearest one to it within a few
 * degrees (so nobody has to aim at the pixel while recording), in range and not behind a wall. Only his
 * own client highlights the target.
 */
public final class Targeting {
    private Targeting() {
    }

    private static final double CONE = Math.toRadians(5.0);

    private static int id = -1;
    private static UUID uuid;

    public static void tick(Minecraft mc) {
        LocalPlayer me = mc.player;
        if (me == null || !ClientState.amKing()) {
            clear();
            return;
        }
        if (mc.gui.screen() instanceof WheelScreen) {
            // the wheel is open: keep whoever he was looking at, as long as it is still a valid target
            AbstractClientPlayer kept = current(mc);
            if (kept == null || kept.distanceTo(me) > ClientState.config.range() + 2.0) {
                clear();
            }
            return;
        }
        double range = ClientState.config.range();
        Vec3 eye = me.getEyePosition();
        Vec3 look = me.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(range + 2.0));
        AbstractClientPlayer best = null;
        double bestScore = Double.MAX_VALUE;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p == me || p.isSpectator() || !p.isAlive() || p.isRemoved()) {
                continue;
            }
            AABB box = p.getBoundingBox().inflate(0.3);
            Vec3 center = box.getCenter();
            double dist = center.distanceTo(eye);
            if (dist > range + 1.0) {
                continue;
            }
            double angle;
            if (box.contains(eye) || box.clip(eye, end).isPresent()) {
                angle = 0.0;
            } else {
                Vec3 to = center.subtract(eye).normalize();
                angle = Math.acos(Mth.clamp(to.dot(look), -1.0, 1.0));
                if (angle > CONE) {
                    continue;
                }
            }
            if (!visible(mc, me, eye, p)) {
                continue;
            }
            double score = angle * 1000.0 + dist * 0.01;
            if (score < bestScore) {
                bestScore = score;
                best = p;
            }
        }
        if (best == null) {
            clear();
        } else {
            id = best.getId();
            uuid = best.getUUID();
        }
    }

    private static boolean visible(Minecraft mc, LocalPlayer me, Vec3 eye, AbstractClientPlayer p) {
        Vec3[] points = {p.getEyePosition(), p.position().add(0.0, p.getBbHeight() * 0.5, 0.0), p.position().add(0.0, 0.2, 0.0)};
        for (Vec3 point : points) {
            HitResult r = mc.level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, me));
            if (r.getType() == HitResult.Type.MISS) {
                return true;
            }
        }
        return false;
    }

    public static void clear() {
        id = -1;
        uuid = null;
    }

    public static AbstractClientPlayer current(Minecraft mc) {
        if (id < 0 || mc.level == null || !(mc.level.getEntity(id) instanceof AbstractClientPlayer p) || !p.isAlive() || p.isRemoved()) {
            return null;
        }
        return p;
    }

    public static UUID uuid() {
        return uuid;
    }

    public static boolean isTarget(int entityId) {
        return id >= 0 && id == entityId;
    }
}
