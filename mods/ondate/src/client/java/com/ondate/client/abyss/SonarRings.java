package com.ondate.client.abyss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ondate.Ondate;
import com.ondate.client.fx.Shake;
import com.ondate.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The shot of the sonar cannon: rings of sound that leave the muzzle one after the other, grow and fade. */
final class SonarRings {
    private SonarRings() {
    }

    private static final RenderType RING = RenderTypes.beaconBeam(Ondate.id("textures/misc/onda_sonar.png"), true);

    private static final int RINGS = 5;
    /** Ticks between a ring and the next. */
    private static final float GAP = 1.6F;
    /** Blocks a tick. */
    private static final float SPEED = 2.3F;

    /** The middle of the cannon's dish from the eyes of who fires, in first person (right, up, forward), as the hand is drawn: with a view of 70 degrees. */
    private static final Vec3 DISH = new Vec3(0.50, -0.315, 1.16);

    private record Shot(Vec3 from, Vec3 dir, float length, long at) {
    }

    private static final List<Shot> SHOTS = new ArrayList<>();

    static void add(Net.Sonar s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 dir = new Vec3(s.dx(), s.dy(), s.dz()).normalize();
        Vec3 from = new Vec3(s.x(), s.y(), s.z());
        if (mc.player != null && s.who() == mc.player.getId() && mc.options.getCameraType().isFirstPerson()) {
            // out of the dish one sees in the hand, towards the same point
            Vec3 aim = mc.player.getEyePosition().add(dir.scale(s.length()));
            Vec3 right = Math.abs(dir.y) > 0.98 ? Vec3.directionFromRotation(0.0F, mc.player.getYRot() + 90.0F) : dir.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
            Vec3 up = right.cross(dir);
            double wide = Math.tan(Math.toRadians(mc.options.fov().get() * 0.5)) / Math.tan(Math.toRadians(35.0));
            double hand = mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? -1.0 : 1.0;
            from = mc.player.getEyePosition().add(right.scale(DISH.x * wide * hand)).add(up.scale(DISH.y * wide)).add(dir.scale(DISH.z));
            dir = aim.subtract(from).normalize();
        }
        SHOTS.add(new Shot(from, dir, s.length(), mc.level.getGameTime()));
        // bubbles along the way (only where there is water)
        for (float a = 1.5F; a < s.length(); a += 0.9F) {
            Vec3 p = from.add(dir.scale(a));
            if (mc.level.isWaterAt(net.minecraft.core.BlockPos.containing(p))) {
                mc.level.addParticle(ParticleTypes.BUBBLE, p.x + mc.level.getRandom().nextGaussian() * 0.25, p.y + mc.level.getRandom().nextGaussian() * 0.25,
                        p.z + mc.level.getRandom().nextGaussian() * 0.25, dir.x * 0.4, dir.y * 0.4 + 0.05, dir.z * 0.4);
            }
        }
        if (mc.player != null && s.who() == mc.player.getId()) {
            Shake.start(0.35F, 7);
        }
    }

    static void clear() {
        SHOTS.clear();
    }

    static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (SHOTS.isEmpty() || mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        SHOTS.removeIf(s -> now - s.at() > s.length() / SPEED + RINGS * GAP + 6 || now < s.at());
        Vec3 cam = context.levelState().cameraRenderState.pos;
        PoseStack ps = context.poseStack();
        for (Shot s : SHOTS) {
            float age = now - s.at() + partial;
            Vec3 side = (Math.abs(s.dir().y) > 0.98 ? new Vec3(1.0, 0.0, 0.0) : s.dir().cross(new Vec3(0.0, 1.0, 0.0)).normalize());
            Vec3 up = side.cross(s.dir());
            context.submitNodeCollector().submitCustomGeometry(ps, RING, (pose, buffer) -> {
                for (int i = 0; i < RINGS; i++) {
                    float t = age - i * GAP;
                    float along = 0.5F + t * SPEED;
                    if (t < 0.0F || along > s.length()) {
                        continue;
                    }
                    float k = along / Math.max(1.0F, s.length());
                    float half = 0.16F + 0.085F * along;
                    float al = 0.9F * Mth.clamp(1.0F - k * k, 0.0F, 1.0F) * (1.0F - 0.12F * i);
                    Vec3 c = s.from().add(s.dir().scale(along)).subtract(cam);
                    // a ring that goes through the camera would fill the screen
                    if (c.length() < half * 0.9 + 0.1) {
                        continue;
                    }
                    Vec3 a = side.scale(half);
                    Vec3 b = up.scale(half);
                    Scenery.both(buffer, pose, c.x - a.x + b.x, c.y - a.y + b.y, c.z - a.z + b.z, c.x + a.x + b.x, c.y + a.y + b.y, c.z + a.z + b.z,
                            c.x + a.x - b.x, c.y + a.y - b.y, c.z + a.z - b.z, c.x - a.x - b.x, c.y - a.y - b.y, c.z - a.z - b.z,
                            0.55F, 0.97F, 1.0F, al, 0.0F, 1.0F);
                }
            });
        }
    }
}
