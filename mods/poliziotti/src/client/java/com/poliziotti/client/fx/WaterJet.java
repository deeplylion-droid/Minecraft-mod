package com.poliziotti.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.poliziotti.ModParticles;
import com.poliziotti.Poliziotti;
import com.poliziotti.item.ModItems;
import com.poliziotti.item.WaterPistolItem;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The water pistol's jet, drawn by every client for every player that is shooting (the server only decides what
 * gets wet). It is a ribbon of flowing water from the front of the barrel to the point the server aims at (the
 * same straight line from the eyes, 9 blocks), with a little arc; its front travels out when the trigger is
 * pulled and its tail flies after it when it is let go. Where it hits it sprays, where it hits nothing it breaks
 * up into falling drops, and along the way it drips.
 */
public final class WaterJet {
    private WaterJet() {
    }

    private static final double RANGE_SQ = 64.0 * 64.0;
    /** How fast the front (and, after letting go, the tail) of the jet moves, blocks per tick. */
    private static final double FRONT_SPEED = 1.8;
    private static final int SEGMENTS = 30;
    /** Ribbon width at the barrel and at the far end (blocks). */
    private static final double WIDTH_START = 0.065;
    private static final double WIDTH_END = 0.24;
    /** The arc: how much the middle of the jet rises above the straight line, per block of jet. */
    private static final double ARC = 0.03;
    /** Blocks of jet per repeat of the texture. */
    private static final double TEXTURE_REPEAT = 0.8;

    private static final RenderType TYPE = RenderTypes.entityTranslucent(Poliziotti.id("textures/entity/water_jet.png"));

    /** A jet: when it started and (once the trigger is let go) when it stopped, in game ticks. */
    private static final class Jet {
        long start;
        long stop = -1L;
        /** The last shape drawn, for the drops of the tail after letting go. */
        Vec3 from;
        Vec3 to;
        boolean hit;
    }

    private static final Map<Integer, Jet> JETS = new HashMap<>();

    private static boolean shooting(Player p) {
        if (!p.isUsingItem()) {
            return false;
        }
        ItemStack stack = p.getUseItem();
        return stack.is(ModItems.WATER_PISTOL) && WaterPistolItem.water(stack) > 0;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            JETS.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        long now = level.getGameTime();
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        for (Player p : level.players()) {
            Jet jet = JETS.get(p.getId());
            boolean on = shooting(p) && p.distanceToSqr(cam) < RANGE_SQ;
            if (on && (jet == null || jet.stop >= 0L)) {
                jet = new Jet();
                jet.start = now;
                JETS.put(p.getId(), jet);
            } else if (!on && jet != null && jet.stop < 0L) {
                jet.stop = now;
            }
        }
        RandomSource random = level.getRandom();
        Iterator<Map.Entry<Integer, Jet>> it = JETS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Jet> e = it.next();
            Jet jet = e.getValue();
            Entity entity = level.getEntity(e.getKey());
            if (!(entity instanceof Player p) || jet.stop >= 0L && now - jet.stop > 20L) {
                it.remove();
                continue;
            }
            if (jet.from == null) {
                continue;
            }
            Vec3 from = jet.from;
            Vec3 to = jet.to;
            double length = to.distanceTo(from);
            double front = (now - jet.start) * FRONT_SPEED / Math.max(0.5, length);
            double tail = jet.stop < 0L ? 0.0 : (now - jet.stop) * FRONT_SPEED / Math.max(0.5, length);
            if (tail >= 1.0) {
                continue;
            }
            double reached = Math.min(1.0, front);
            // a drop or two falling off the jet along the way
            if (reached - tail > 0.2 && random.nextInt(2) == 0) {
                double t = tail + (reached - tail) * (0.25 + random.nextDouble() * 0.75);
                Vec3 at = point(from, to, length, t, now, 0.0F);
                Vec3 v = tangent(from, to, length, t).scale(0.25);
                level.addParticle(ModParticles.WATER_DROP, at.x, at.y, at.z, v.x + (random.nextDouble() - 0.5) * 0.04, v.y - 0.02,
                        v.z + (random.nextDouble() - 0.5) * 0.04);
            }
            if (front < 1.0) {
                continue;
            }
            Vec3 dir = tangent(from, to, length, 1.0);
            if (jet.hit) {
                // spray where it hits
                for (int i = 0; i < 3; i++) {
                    Vec3 v = dir.scale(-0.12).add((random.nextDouble() - 0.5) * 0.22, 0.06 + random.nextDouble() * 0.12, (random.nextDouble() - 0.5) * 0.22);
                    Vec3 at = to.subtract(dir.scale(0.08));
                    level.addParticle(ModParticles.WATER_DROP, at.x, at.y, at.z, v.x, v.y, v.z);
                }
                if (random.nextInt(2) == 0) {
                    level.addParticle(ParticleTypes.SPLASH, to.x, to.y, to.z, (random.nextDouble() - 0.5) * 0.2, 0.1, (random.nextDouble() - 0.5) * 0.2);
                }
            } else {
                // nothing in the way: the jet breaks up into drops that fly on and fall
                for (int i = 0; i < 3; i++) {
                    Vec3 v = dir.scale(0.42 + random.nextDouble() * 0.2).add((random.nextDouble() - 0.5) * 0.08, (random.nextDouble() - 0.5) * 0.06,
                            (random.nextDouble() - 0.5) * 0.08);
                    level.addParticle(ModParticles.WATER_DROP, to.x, to.y, to.z, v.x, v.y, v.z);
                }
            }
        }
    }

    /** Where the jet goes for this player now: from the front of the barrel to what the eyes aim at. */
    private static Vec3[] shape(Minecraft mc, Player p, float partial, CameraRenderState camera) {
        Vec3 muzzle;
        if (Muzzle.firstPerson(mc, p) && p instanceof LocalPlayer local) {
            muzzle = Muzzle.firstPerson(mc, local, Muzzle.arm(p, p.getUsedItemHand()), true, Muzzle.WATER_USING, Muzzle.WATER_TIP, partial, camera);
        } else {
            muzzle = Muzzle.thirdPerson(p, Muzzle.arm(p, p.getUsedItemHand()), partial, 1.05);
        }
        Vec3 eye = p.getEyePosition(partial);
        Vec3 look = p.getViewVector(partial);
        Vec3 end = eye.add(look.scale(WaterPistolItem.RANGE));
        BlockHitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        boolean hit = block.getType() != HitResult.Type.MISS;
        // the nearest creature (or graffiti) on the line, as the server picks it
        double best = stop.distanceToSqr(eye);
        AABB box = p.getBoundingBox().expandTowards(look.scale(WaterPistolItem.RANGE)).inflate(1.0);
        for (Entity e : p.level().getEntities(p, box, e -> !e.isSpectator() && e.isPickable())) {
            Optional<Vec3> on = e.getBoundingBox().inflate(Math.max(0.3, e.getPickRadius())).clip(eye, end);
            if (on.isPresent() && on.get().distanceToSqr(eye) < best) {
                best = on.get().distanceToSqr(eye);
                stop = on.get();
                hit = true;
            }
        }
        return new Vec3[]{muzzle, stop, hit ? Vec3.ZERO : null};
    }

    /** A point of the jet: t from 0 (barrel) to 1 (end), with the arc and a little wobble. */
    private static Vec3 point(Vec3 from, Vec3 to, double length, double t, long now, float partial) {
        Vec3 p = from.lerp(to, t).add(0.0, ARC * length * 4.0 * t * (1.0 - t), 0.0);
        double time = now + partial;
        double wobble = 0.018 * t;
        return p.add(Math.sin(t * 13.0 - time * 1.9) * wobble, Math.cos(t * 9.0 - time * 1.4) * wobble, Math.sin(t * 11.0 - time * 1.6 + 1.0) * wobble);
    }

    private static Vec3 tangent(Vec3 from, Vec3 to, double length, double t) {
        Vec3 d = to.subtract(from).add(0.0, ARC * length * 4.0 * (1.0 - 2.0 * t), 0.0);
        double l = d.length();
        return l < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : d.scale(1.0 / l);
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || JETS.isEmpty()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        CameraRenderState camera = context.levelState().cameraRenderState;
        Vec3 cam = camera.pos;
        long now = level.getGameTime();
        for (Map.Entry<Integer, Jet> e : JETS.entrySet()) {
            Jet jet = e.getValue();
            if (!(level.getEntity(e.getKey()) instanceof Player p)) {
                continue;
            }
            if (jet.stop < 0L || jet.from == null) {
                // while shooting the jet follows the gun; after letting go it flies on from where it was
                Vec3[] s = shape(mc, p, partial, camera);
                jet.from = s[0];
                jet.to = s[1];
                jet.hit = s[2] != null;
            }
            Vec3 from = jet.from;
            Vec3 to = jet.to;
            double length = to.distanceTo(from);
            if (length < 0.2) {
                continue;
            }
            double front = Math.min(1.0, (now - jet.start + partial) * FRONT_SPEED / length);
            double tail = jet.stop < 0L ? 0.0 : (now - jet.stop + partial) * FRONT_SPEED / length;
            if (tail >= front) {
                continue;
            }
            List<Double> ts = new ArrayList<>();
            ts.add(tail);
            for (int i = 1; i < SEGMENTS; i++) {
                double t = i / (double) SEGMENTS;
                if (t > tail + 1.0E-4 && t < front - 1.0E-4) {
                    ts.add(t);
                }
            }
            ts.add(front);
            BlockPos lp = BlockPos.containing(from.lerp(to, 0.5));
            int light = LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, lp), level.getBrightness(LightLayer.SKY, lp));
            double flow = (now + partial) * 0.42;
            boolean hit = jet.hit;
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) -> {
                Vec3 prev = null;
                Vec3 prevSide = null;
                float prevV = 0.0F;
                int prevColor = 0;
                for (double t : ts) {
                    Vec3 at = point(from, to, length, t, now, partial);
                    Vec3 dir = tangent(from, to, length, t);
                    Vec3 toCam = cam.subtract(at);
                    Vec3 side = dir.cross(toCam);
                    double sl = side.length();
                    side = sl < 1.0E-6 ? new Vec3(0.0, 0.0, 0.0) : side.scale(1.0 / sl);
                    double width = WIDTH_START + (WIDTH_END - WIDTH_START) * t;
                    // a rounded front while it travels out, and a thin end where it breaks up in the air
                    if (t > front - 0.05 && front < 1.0) {
                        width *= Math.max(0.35, (front - t) / 0.05);
                    } else if (!hit && t > 0.85) {
                        width *= 1.0 - (t - 0.85) / 0.15 * 0.6;
                    }
                    if (t < tail + 0.04 && tail > 0.0) {
                        width *= Math.max(0.3, (t - tail) / 0.04);
                    }
                    side = side.scale(width * 0.5);
                    float v = (float) (t * length / TEXTURE_REPEAT - flow);
                    float alpha = (float) (1.0 - 0.25 * t);
                    if (!hit && t > 0.8) {
                        alpha *= (float) (1.0 - (t - 0.8) / 0.2 * 0.7);
                    }
                    int color = (Mth.clamp((int) (alpha * 255.0F), 0, 255) << 24) | 0xFFFFFF;
                    if (prev != null) {
                        Vec3 n = toCam.normalize();
                        Vec3 a = prev.subtract(cam);
                        Vec3 b = at.subtract(cam);
                        vertex(buffer, pose, a.subtract(prevSide), 0.0F, prevV, light, prevColor, n);
                        vertex(buffer, pose, b.subtract(side), 0.0F, v, light, color, n);
                        vertex(buffer, pose, b.add(side), 1.0F, v, light, color, n);
                        vertex(buffer, pose, a.add(prevSide), 1.0F, prevV, light, prevColor, n);
                    }
                    prev = at;
                    prevSide = side;
                    prevV = v;
                    prevColor = color;
                }
            });
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 p, float u, float v, int light, int color, Vec3 n) {
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }

    public static void reset() {
        JETS.clear();
    }
}
