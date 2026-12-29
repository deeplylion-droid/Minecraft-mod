package com.catena.client.rope;

import com.catena.Catena;
import com.catena.ModParticles;
import com.catena.client.ChainPhysics;
import com.catena.client.ClientGame;
import com.catena.client.render.BbModel;
import com.catena.net.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Every chain on screen: moved with {@link ChainRope}, drawn link by link, with the couple's padlock in the middle. */
public final class ChainRopes {
    private ChainRopes() {
    }

    private static final int FULL_BRIGHT = 0xF000F0;
    /** A painted link every this many. */
    private static final int PAINT_EVERY = 6;
    private static final double SEE = 96.0;
    /** How much of the length two arms stretched towards each other take. */
    private static final double ARMS = 1.4;
    private static final RenderType LOCK = RenderTypes.entityCutout(Catena.id("textures/entity/lucchetto.png"));

    /** What goes with a rope between frames: the first link's side, the swing of the padlock, a zap. */
    static final class Extra {
        double ux = 1.0, uy, uz;
        double lx, ly, lz, swing, swingSpeed;
        boolean had;
        long zap = Long.MIN_VALUE / 2;
        int[] lights = new int[0];
        long lightTick = Long.MIN_VALUE;
    }

    private record Key(UUID a, UUID b) {
    }

    private static final Map<Key, ChainRope> ROPES = new HashMap<>();
    private static final Map<Key, Extra> EXTRAS = new HashMap<>();
    private static final Random RANDOM = new Random();
    private static @Nullable ModelPart lock;
    private static @Nullable ModelPart lockColour;

    public static void load(ResourceManager manager) {
        BbModel model = BbModel.load(manager, Catena.id("geometry/lucchetto.bbmodel"));
        lock = part(model, "lucchetto");
        lockColour = part(model, "lucchetto_colore");
    }

    private static @Nullable ModelPart part(BbModel model, String name) {
        ModelPart p = model.find(name);
        if (p != null) {
            p.setInitialPose(PartPose.ZERO);
            p.resetPose();
        }
        return p;
    }

    public static void reset() {
        ROPES.clear();
        EXTRAS.clear();
        Wrists.reset();
    }

    public static @Nullable ChainRope rope(ClientGame.Link l) {
        return ROPES.get(new Key(l.a().getUUID(), l.b().getUUID()));
    }

    /** A yank by the player with entity id {@code by}: a wave runs down the chain. */
    public static void yank(int by, int mate) {
        for (ClientGame.Link l : ClientGame.links()) {
            boolean fromA = l.a().getId() == by && l.b().getId() == mate;
            if (!fromA && !(l.b().getId() == by && l.a().getId() == mate)) {
                continue;
            }
            ChainRope r = rope(l);
            if (r != null) {
                r.kick(fromA, (RANDOM.nextDouble() - 0.5) * 4.0, 9.0, (RANDOM.nextDouble() - 0.5) * 4.0);
            }
        }
    }

    public static void zap(int a, int b, long now) {
        for (ClientGame.Link l : ClientGame.links()) {
            if (l.a().getId() == a && l.b().getId() == b || l.a().getId() == b && l.b().getId() == a) {
                EXTRAS.computeIfAbsent(new Key(l.a().getUUID(), l.b().getUUID()), k -> new Extra()).zap = now;
            }
        }
    }

    /** The links of a chain that breaks fly away. */
    public static void shatter(Player p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (Map.Entry<Key, ChainRope> e : ROPES.entrySet()) {
            if (!e.getKey().a.equals(p.getUUID()) && !e.getKey().b.equals(p.getUUID())) {
                continue;
            }
            ChainRope r = e.getValue();
            for (int i = 0; i < r.nodes; i++) {
                level.addParticle(ModParticles.LINK, r.rx[i], r.ry[i] + 0.05, r.rz[i], (RANDOM.nextDouble() - 0.5) * 0.35, 0.15 + RANDOM.nextDouble() * 0.3,
                        (RANDOM.nextDouble() - 0.5) * 0.35);
            }
        }
    }

    // ------------------------------------------------------------------ every tick: sparks

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        ROPES.entrySet().removeIf(e -> e.getValue().lastSeen < now - 20);
        for (Iterator<Map.Entry<Key, Extra>> it = EXTRAS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Key, Extra> e = it.next();
            if (!ROPES.containsKey(e.getKey()) && e.getValue().zap < now - 40) {
                it.remove();
            }
        }
        for (ClientGame.Link l : ClientGame.links()) {
            ChainRope r = rope(l);
            if (r == null) {
                continue;
            }
            float tight = ChainPhysics.tension(l);
            boolean scrape = r.lying > 0.12 && r.sliding > 2.8;
            if (tight > 0.93F && RANDOM.nextInt(7) == 0 || scrape && RANDOM.nextInt(4) == 0) {
                int i = 1 + RANDOM.nextInt(r.nodes - 2);
                if (scrape) {
                    // where it touches the ground
                    int low = i;
                    for (int k = 1; k < r.nodes - 1; k++) {
                        if (r.ry[k] < r.ry[low]) {
                            low = k;
                        }
                    }
                    i = low;
                }
                for (int k = 0; k < 2; k++) {
                    level.addParticle(ModParticles.SPARK, r.rx[i], r.ry[i] + 0.03, r.rz[i], (RANDOM.nextDouble() - 0.5) * 0.12, 0.04 + RANDOM.nextDouble() * 0.1,
                            (RANDOM.nextDouble() - 0.5) * 0.12);
                }
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            Wrists.nextFrame();
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        CameraRenderState camera = context.levelState().cameraRenderState;
        Vec3 cam = camera.pos;
        long now = level.getGameTime();
        Net.Chains chains = ClientGame.chains();
        int leader = ClientGame.leader();
        for (ClientGame.Link l : ClientGame.links()) {
            Player a = l.a();
            Player b = l.b();
            if (!a.isAlive() || !b.isAlive() || a.isInvisible() && b.isInvisible() || Math.min(a.position().distanceToSqr(cam), b.position().distanceToSqr(cam)) > SEE * SEE) {
                continue;
            }
            if (a.position().distanceTo(b.position()) > chains.reach() + 12.0) {
                // one of them is about to be taken to the other
                continue;
            }
            Vec3 wa = Wrists.of(mc, a, Wrists.arm(a, l), partial, camera);
            Vec3 wb = Wrists.of(mc, b, Wrists.arm(b, l), partial, camera);
            Key key = new Key(a.getUUID(), b.getUUID());
            ChainRope rope = ROPES.get(key);
            // the arms reach out when it is tight: from wrist to wrist it is shorter than from one body to the other
            double visible = Math.max(0.7, chains.length() - ARMS);
            if (rope == null || Math.abs(rope.length - visible) > 0.01) {
                rope = new ChainRope(visible);
                ROPES.put(key, rope);
            }
            rope.update(level, now + (double) partial, now, wa.x, wa.y, wa.z, wb.x, wb.y, wb.z);
            draw(context.submitNodeCollector(), context.poseStack(), cam, level, l, rope, EXTRAS.computeIfAbsent(key, k -> new Extra()), chains, leader, now, partial);
        }
        Wrists.nextFrame();
    }

    private static void draw(SubmitNodeCollector collector, PoseStack poseStack, Vec3 cam, ClientLevel level, ClientGame.Link l, ChainRope rope, Extra x,
                             Net.Chains chains, int leader, long now, float partial) {
        double total = rope.measure();
        if (total < 0.05) {
            return;
        }
        lights(level, rope, x, now);
        boolean rubber = chains.rubber();
        boolean electric = chains.electric();
        boolean gold = l.colour() >= 0 && l.colour() == leader && !l.temporary();
        double loose = Math.min(rope.length, total);
        float stretch = (float) Math.max(1.0, total / Math.max(0.1, loose));
        double pitch = ChainMesh.PITCH * stretch;
        int n = (int) Math.ceil(total / pitch);
        // the links are worked out now (the buffer is filled later)
        float[] c = new float[n * 9];
        int[] meta = new int[n * 3];
        double[] p = new double[3];
        double[] q = new double[3];
        double ux = x.ux, uy = x.uy, uz = x.uz;
        int used = 0;
        int zapAge = (int) (now - x.zap);
        for (int i = 0; i < n; i++) {
            double s = (i + 0.5) * pitch;
            if (s > total - 0.03) {
                break;
            }
            rope.at(Math.max(0.0, s - pitch * 0.5), p);
            rope.at(Math.min(total, s + pitch * 0.5), q);
            double tx = q[0] - p[0], ty = q[1] - p[1], tz = q[2] - p[2];
            double tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
            if (tl < 1.0E-6) {
                continue;
            }
            tx /= tl;
            ty /= tl;
            tz /= tl;
            // the side goes along with the chain, without twisting
            double dot = ux * tx + uy * ty + uz * tz;
            double nx = ux - tx * dot, ny = uy - ty * dot, nz = uz - tz * dot;
            double nl = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (nl < 0.05) {
                nx = Math.abs(ty) < 0.9 ? tz : 1.0;
                ny = 0.0;
                nz = Math.abs(ty) < 0.9 ? -tx : 0.0;
                nl = Math.sqrt(nx * nx + nz * nz);
            }
            ux = nx / nl;
            uy = ny / nl;
            uz = nz / nl;
            if (i == 0) {
                x.ux = ux;
                x.uy = uy;
                x.uz = uz;
            }
            // eighth of a turn, then a quarter more every other link
            double angle = Math.PI * 0.25 + (i & 1) * Math.PI * 0.5;
            double wx = ty * uz - tz * uy, wy = tz * ux - tx * uz, wz = tx * uy - ty * ux;
            double ca = Math.cos(angle), sa = Math.sin(angle);
            int k = used * 9;
            c[k] = (float) ((p[0] + q[0]) * 0.5 - cam.x);
            c[k + 1] = (float) ((p[1] + q[1]) * 0.5 - cam.y);
            c[k + 2] = (float) ((p[2] + q[2]) * 0.5 - cam.z);
            c[k + 3] = (float) tx;
            c[k + 4] = (float) ty;
            c[k + 5] = (float) tz;
            c[k + 6] = (float) (ux * ca + wx * sa);
            c[k + 7] = (float) (uy * ca + wy * sa);
            c[k + 8] = (float) (uz * ca + wz * sa);
            boolean painted = i % PAINT_EVERY == 2;
            int tile;
            int colour = -1;
            int light = x.lights[Math.min(x.lights.length - 1, (int) (s / total * x.lights.length))];
            if (painted) {
                tile = ChainMesh.PAINTED;
                colour = 0xFF000000 | (l.colour() < 0 ? ClientGame.rgb(i / PAINT_EVERY % Math.max(2, teams())) : ClientGame.rgb(l.colour()));
            } else if (rubber) {
                tile = ChainMesh.RUBBER;
            } else if (gold) {
                tile = ChainMesh.GOLD;
            } else {
                tile = ChainMesh.IRON + (int) (ChainMesh.hash(i, 7) * 3.99F);
            }
            if (electric && (zapAge < 8 || ChainMesh.hash(i, (int) (now / 2)) < 0.3F)) {
                tile = ChainMesh.ELECTRIC;
                colour = -1;
                light = FULL_BRIGHT;
            }
            meta[used * 3] = tile;
            meta[used * 3 + 1] = colour;
            meta[used * 3 + 2] = light;
            used++;
        }
        int count = used;
        collector.submitCustomGeometry(poseStack, ChainMesh.TYPE, (pose, buffer) -> {
            for (int i = 0; i < count; i++) {
                int k = i * 9;
                ChainMesh.link(buffer, pose, c[k], c[k + 1], c[k + 2], c[k + 3], c[k + 4], c[k + 5], c[k + 6], c[k + 7], c[k + 8], stretch, meta[i * 3],
                        meta[i * 3 + 1], meta[i * 3 + 2]);
            }
        });
        padlock(collector, poseStack, cam, l, rope, x, total, now + partial);
        if (electric) {
            arcs(collector, poseStack, cam, rope, total, now, zapAge);
        }
    }

    private static int teams() {
        return ClientGame.state() == null ? 1 : ClientGame.state().teams().size();
    }

    /** The light along the chain, once a tick. */
    private static void lights(ClientLevel level, ChainRope r, Extra x, long now) {
        if (x.lightTick == now && x.lights.length == r.nodes) {
            return;
        }
        x.lightTick = now;
        if (x.lights.length != r.nodes) {
            x.lights = new int[r.nodes];
        }
        for (int i = 0; i < r.nodes; i++) {
            int here = LightCoordsUtil.getLightCoords(level, BlockPos.containing(r.rx[i], r.ry[i] + 0.1, r.rz[i]));
            if (here == 0) {
                here = LightCoordsUtil.getLightCoords(level, BlockPos.containing(r.rx[i], r.ry[i] + 0.7, r.rz[i]));
            }
            x.lights[i] = here;
        }
    }

    /** The couple's padlock hangs from the middle and swings. */
    private static void padlock(SubmitNodeCollector collector, PoseStack poseStack, Vec3 cam, ClientGame.Link l, ChainRope rope, Extra x, double total, double time) {
        if (lock == null) {
            return;
        }
        double[] p = new double[3];
        double[] q = new double[3];
        rope.at(total * 0.5, p);
        rope.at(Math.min(total, total * 0.5 + 0.12), q);
        double dx = q[0] - p[0];
        double dz = q[2] - p[2];
        float yaw = (float) (Mth.atan2(dx, dz) * Mth.RAD_TO_DEG);
        // a pendulum, pushed by the chain that moves
        double along = x.had ? (p[0] - x.lx) * Math.cos(yaw * Mth.DEG_TO_RAD) - (p[2] - x.lz) * Math.sin(yaw * Mth.DEG_TO_RAD) : 0.0;
        double drop = x.had ? p[1] - x.ly : 0.0;
        x.swingSpeed += Mth.clamp(along, -0.3, 0.3) * 60.0 + drop * 12.0 * (x.swing >= 0.0 ? 1.0 : -1.0) - x.swing * 0.09;
        x.swingSpeed *= 0.9;
        x.swing = Mth.clamp(x.swing + x.swingSpeed * 0.35, -70.0, 70.0);
        x.lx = p[0];
        x.ly = p[1];
        x.lz = p[2];
        x.had = true;
        int light = x.lights[x.lights.length / 2];
        // lying on the ground it lies down too
        float flat = (float) Mth.clamp(rope.lying * 2.0 - 0.6, 0.0, 1.0);
        poseStack.pushPose();
        poseStack.translate(p[0] - cam.x, p[1] - cam.y - 0.02 + flat * 0.08, p[2] - cam.z);
        poseStack.rotateDegrees(Axis.YP, yaw + 90.0F);
        poseStack.rotateDegrees(Axis.XP, (float) x.swing * (1.0F - flat) + 82.0F * flat);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        collector.submitModelPart(lock, poseStack, LOCK, light, OverlayTexture.NO_OVERLAY, null);
        if (lockColour != null) {
            collector.submitModelPart(lockColour, poseStack, LOCK, light, OverlayTexture.NO_OVERLAY, null, 0xFF000000 | ClientGame.rgb(l.colour()));
        }
        poseStack.popPose();
    }

    /** Little lightning between one link and the next, new ones every other tick. */
    private static void arcs(SubmitNodeCollector collector, PoseStack poseStack, Vec3 cam, ChainRope rope, double total, long now, int zapAge) {
        int seed = (int) (now / 2);
        boolean zap = zapAge < 10;
        int many = zap ? 9 : 3;
        List<float[]> lines = new ArrayList<>();
        double[] p = new double[3];
        for (int k = 0; k < many; k++) {
            double from = ChainMesh.hash(k, seed) * total * 0.8;
            double len = 0.5 + ChainMesh.hash(k + 31, seed) * (zap ? 1.8 : 0.7);
            float[] pts = new float[7 * 3];
            for (int i = 0; i < 7; i++) {
                rope.at(Math.min(total, from + len * i / 6.0), p);
                double off = i == 0 || i == 6 ? 0.03 : zap ? 0.24 : 0.13;
                pts[i * 3] = (float) (p[0] - cam.x + (ChainMesh.hash(k * 7 + i, seed + 1) - 0.5) * 2.0 * off);
                pts[i * 3 + 1] = (float) (p[1] - cam.y + (ChainMesh.hash(k * 7 + i, seed + 2) - 0.35) * 2.0 * off);
                pts[i * 3 + 2] = (float) (p[2] - cam.z + (ChainMesh.hash(k * 7 + i, seed + 3) - 0.5) * 2.0 * off);
            }
            lines.add(pts);
        }
        float width = zap ? 0.022F : 0.012F;
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, buffer) -> {
            for (float[] pts : lines) {
                for (int i = 0; i < 6; i++) {
                    strip(buffer, pose, pts, i, width * 2.6F, 0x5060A0FF);
                    strip(buffer, pose, pts, i, width, 0xE0E8F4FF);
                }
            }
        });
    }

    /** A piece of lightning, as two crossed ribbons (seen from any side). */
    private static void strip(VertexConsumer buffer, PoseStack.Pose pose, float[] p, int i, float w, int colour) {
        float ax = p[i * 3], ay = p[i * 3 + 1], az = p[i * 3 + 2];
        float bx = p[i * 3 + 3], by = p[i * 3 + 4], bz = p[i * 3 + 5];
        // towards the camera (which is at the origin)
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float sx = dy * az - dz * ay, sy = dz * ax - dx * az, sz = dx * ay - dy * ax;
        float sl = Mth.sqrt(sx * sx + sy * sy + sz * sz);
        if (sl < 1.0E-5F) {
            return;
        }
        sx *= w / sl;
        sy *= w / sl;
        sz *= w / sl;
        buffer.addVertex(pose, ax - sx, ay - sy, az - sz).setColor(colour);
        buffer.addVertex(pose, bx - sx, by - sy, bz - sz).setColor(colour);
        buffer.addVertex(pose, bx + sx, by + sy, bz + sz).setColor(colour);
        buffer.addVertex(pose, ax + sx, ay + sy, az + sz).setColor(colour);
        buffer.addVertex(pose, ax + sx, ay + sy, az + sz).setColor(colour);
        buffer.addVertex(pose, bx + sx, by + sy, bz + sz).setColor(colour);
        buffer.addVertex(pose, bx - sx, by - sy, bz - sz).setColor(colour);
        buffer.addVertex(pose, ax - sx, ay - sy, az - sz).setColor(colour);
    }
}
