package com.limiti.client;

import com.limiti.client.guide.GuideClient;
import com.limiti.limit.Limit;
import com.limiti.net.Net;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * "Look there!": what a player points at gets a short coloured column of light (in the colour of
 * their limit) and, if it is a creature, a glowing outline, for a few seconds.
 */
public final class Pings {
    private Pings() {
    }

    public static final int TICKS = 120;

    private record Ping(int target, Vec3 at, int color, long start) {
    }

    /** By pointing player: one ping each. */
    private static final Map<Integer, Ping> PINGS = new HashMap<>();

    public static void receive(Net.Ping p) {
        Vec3 at = new Vec3(p.pos().getX() + 0.5, p.pos().getY() + 1.0, p.pos().getZ() + 0.5);
        PINGS.put(p.entityId(), new Ping(p.target(), at, p.color(), Me.now()));
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            PINGS.clear();
            return;
        }
        long now = level.getGameTime();
        Iterator<Ping> it = PINGS.values().iterator();
        while (it.hasNext()) {
            Ping p = it.next();
            long age = now - p.start;
            if (age > TICKS || age < 0) {
                it.remove();
                continue;
            }
            if (age % 4 == 0 && !Me.has(Limit.BLIND)) {
                Vec3 at = where(level, p, 1.0F);
                DustParticleOptions dust = new DustParticleOptions(p.color, 1.6F);
                for (int i = 0; i < 6; i++) {
                    double a = (age * 0.35 + i * Math.PI / 3.0);
                    level.addParticle(dust, at.x + Math.cos(a) * 0.8, at.y + 0.1, at.z + Math.sin(a) * 0.8, 0.0, 0.05, 0.0);
                }
            }
        }
    }

    private static Vec3 where(ClientLevel level, Ping p, float partial) {
        if (p.target >= 0) {
            Entity e = level.getEntity(p.target);
            if (e != null) {
                return e.getPosition(partial);
            }
        }
        return p.at;
    }

    /** True if someone pointed at this creature a moment ago. */
    public static boolean pinged(Entity entity) {
        for (Ping p : PINGS.values()) {
            if (p.target == entity.getId()) {
                return true;
            }
        }
        return false;
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || PINGS.isEmpty() || Me.has(Limit.BLIND)) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        float time = level.getGameTime() + partial;
        for (Ping p : PINGS.values()) {
            float age = time - p.start;
            float grow = Math.min(1.0F, age / 5.0F) * Math.min(1.0F, Math.max(0.0F, (TICKS - age) / 15.0F));
            Vec3 at = where(level, p, partial);
            double dx = at.x - camera.x;
            double dz = at.z - camera.z;
            if (dx * dx + dz * dz < 1.5 * 1.5) {
                // someone points at you: from inside, the column would be a strange box over your head
                continue;
            }
            GuideClient.beam(context.poseStack(), context, camera, at, 0xFF000000 | p.color, time, 0.8F * grow,
                    (int) Math.floor(at.y) + Math.max(1, Math.round(28 * grow)));
        }
    }

    public static void clear() {
        PINGS.clear();
    }
}
