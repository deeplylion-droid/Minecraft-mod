package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tsunami.Tsunami;
import com.tsunami.entity.ElementalBoss;
import com.tsunami.entity.VoidGod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A boss: rises out of the ground when it arrives (playing the first part of its titan animation), then
 * walks, hits and plays its specials. The Void God also spins the portal in its belly (a window on the
 * stars) and fires the beam from its eyes.
 */
public class BossRenderer<T extends ElementalBoss> extends CreatureRenderer<T> {
    public static final Identifier BEAM = Tsunami.id("textures/entity/beam.png");
    /** Ticks of the arrival spent coming out of the ground (then it roars). */
    public static final float RISE_TICKS = 40.0F;
    /** Radius of the Void God's portal disk, in model pixels. */
    public static final float PORTAL_RADIUS = 9.0F;

    private final boolean voidGod;

    public BossRenderer(EntityRendererProvider.Context context, AnimModel.Spec spec, float shadow) {
        super(context, spec, shadow);
        this.voidGod = spec == Specs.VOID_GOD;
        if (this.voidGod) {
            java.util.function.BiConsumer<AnimModel, AnimState> spin = (m, s) -> {
                var portal = m.bb.find("portal");
                if (portal != null) {
                    portal.zRot += s.ageInTicks * 0.04F;
                }
            };
            this.model.poser = spin;
            if (this.gel != null) {
                this.gel.poser = spin;
            }
            if (this.glow != null) {
                this.glow.poser = spin;
            }
            // the starfield of the end portal in the belly
            this.addLayer(new RenderLayer<>(this) {
                @Override
                public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AnimState s, float yRot, float xRot) {
                    poseStack.pushPose();
                    if (BossRenderer.this.model.transformTo(poseStack, "portal")) {
                        disk(poseStack, collector, PORTAL_RADIUS / 16.0F, s.ageInTicks);
                    }
                    poseStack.popPose();
                }
            });
        }
    }

    /**
     * Where the disk is drawn, in blocks along the bone's z: the model's violet face is 1.4 px in front of the
     * pivot (z -11.4 against -10), so the starfield goes 0.2 px in front of it (at z +-0.01 it was hidden
     * behind the violet face).
     */
    static final float DISK_Z = -1.6F / 16.0F;

    /** A flat disk (both windings on one plane) in the XY plane of the pose, drawn with the end portal's starfield. */
    static void disk(PoseStack poseStack, SubmitNodeCollector collector, float r, float age) {
        collector.submitCustomGeometry(poseStack, RenderTypes.endPortal(), (pose, buffer) -> {
            int n = 16;
            for (int i = 0; i < n; i++) {
                float a0 = (float) (i * Math.PI * 2 / n);
                float a1 = (float) ((i + 1) * Math.PI * 2 / n);
                float wob0 = 1.0F + 0.04F * Mth.sin(age * 0.2F + i);
                float wob1 = 1.0F + 0.04F * Mth.sin(age * 0.2F + i + 1);
                // front and back, as two quads with a degenerate corner at the centre
                buffer.addVertex(pose, 0.0F, 0.0F, DISK_Z);
                buffer.addVertex(pose, Mth.cos(a1) * r * wob1, Mth.sin(a1) * r * wob1, DISK_Z);
                buffer.addVertex(pose, Mth.cos(a0) * r * wob0, Mth.sin(a0) * r * wob0, DISK_Z);
                buffer.addVertex(pose, 0.0F, 0.0F, DISK_Z);
                buffer.addVertex(pose, 0.0F, 0.0F, DISK_Z);
                buffer.addVertex(pose, Mth.cos(a0) * r * wob0, Mth.sin(a0) * r * wob0, DISK_Z);
                buffer.addVertex(pose, Mth.cos(a1) * r * wob1, Mth.sin(a1) * r * wob1, DISK_Z);
                buffer.addVertex(pose, 0.0F, 0.0F, DISK_Z);
            }
        });
    }

    @Override
    public void extractRenderState(T e, AnimState s, float partial) {
        super.extractRenderState(e, s, partial);
        s.arrive = 1.0F;
        if (s.action == ElementalBoss.ARRIVE) {
            float t = s.actionTicks;
            // out of the ground with the first three seconds of the titan, then part of the roar in real time
            s.forced = "titan";
            s.forcedTime = t < RISE_TICKS ? t / RISE_TICKS * 3.0F : 3.0F + (t - RISE_TICKS) / 20.0F;
            float k = Mth.clamp(t / RISE_TICKS, 0.0F, 1.0F);
            s.arrive = k * k * (3.0F - 2.0F * k);
        }
        s.beamFrom = null;
        s.beamTo = null;
        if (e instanceof VoidGod god && s.action == VoidGod.BEAM && s.actionTicks >= VoidGod.BEAM_FROM && s.actionTicks <= VoidGod.BEAM_TO + 1) {
            Vec3 end = god.beamEnd();
            if (end.lengthSqr() > 0.0) {
                double x = Mth.lerp(partial, e.xo, e.getX());
                double y = Mth.lerp(partial, e.yo, e.getY());
                double z = Mth.lerp(partial, e.zo, e.getZ());
                Vec3 look = Vec3.directionFromRotation(0.0F, s.bodyRot);
                s.beamFrom = new Vec3(look.x * 0.9, e.getEyeHeight() + 0.1, look.z * 0.9);
                s.beamTo = end.subtract(x, y, z);
            }
        }
    }

    @Override
    protected void setupRotations(AnimState s, PoseStack poseStack, float bodyRot, float entityScale) {
        if (s.arrive < 1.0F) {
            // still coming out of the ground
            poseStack.translate(0.0F, -(1.0F - s.arrive) * s.height * 1.05F / Math.max(0.01F, entityScale), 0.0F);
        }
        super.setupRotations(s, poseStack, bodyRot, entityScale);
    }

    @Override
    public void submit(AnimState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(s, poseStack, collector, camera);
        if (s.beamFrom != null && s.beamTo != null) {
            Vec3 cam = camera.pos.subtract(s.x, s.y, s.z);
            float k = Mth.clamp((s.actionTicks - VoidGod.BEAM_FROM) / 4.0F, 0.0F, 1.0F) * Mth.clamp((VoidGod.BEAM_TO + 1 - s.actionTicks) / 3.0F, 0.0F, 1.0F);
            Beams.ribbon(poseStack, collector, BEAM, s.beamFrom, s.beamTo, cam, 0.7F * k + 0.08F * Mth.sin(s.ageInTicks * 1.7F), 0xB070FF,
                    s.ageInTicks * 0.15F);
            Beams.ribbon(poseStack, collector, BEAM, s.beamFrom, s.beamTo, cam, 0.25F * k, 0xFFFFFF, s.ageInTicks * 0.3F);
        }
    }

    @Override
    protected AABB getBoundingBoxForCulling(T e, float partial) {
        AABB box = super.getBoundingBoxForCulling(e, partial);
        if (e instanceof VoidGod god && e.action() == VoidGod.BEAM) {
            box = box.minmax(new AABB(god.beamEnd(), god.beamEnd()).inflate(1.0));
        }
        return box;
    }
}
