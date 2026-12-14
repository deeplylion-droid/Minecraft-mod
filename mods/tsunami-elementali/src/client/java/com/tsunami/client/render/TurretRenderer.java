package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsunami.Tsunami;
import com.tsunami.entity.Turret;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The dome's turret: the head turns to its aim, the barrel tilts, kicks back and flashes at every shot. */
public class TurretRenderer extends PropRenderer<Turret> {
    public static final Identifier FLASH = Tsunami.id("textures/entity/glow.png");
    /** How far the barrel kicks back, in model pixels, and for how many ticks. */
    public static final float KICK = 1.5F;
    public static final float KICK_TICKS = 4.0F;

    public TurretRenderer(EntityRendererProvider.Context context) {
        super(context, new AnimModel.Spec("torretta", Map.of()), 0.5F);
        this.setPoser((m, s) -> {
            var head = m.bb.find("head");
            var barrel = m.bb.find("barrel");
            if (head != null) {
                head.yRot += s.yRot * Mth.DEG_TO_RAD;
            }
            if (barrel != null) {
                barrel.xRot += s.xRot * Mth.DEG_TO_RAD;
                barrel.z += KICK * Math.max(0.0F, 1.0F - s.actionTicks / KICK_TICKS);
            }
        });
    }

    @Override
    public void extractRenderState(Turret e, AnimState s, float partial) {
        super.extractRenderState(e, s, partial);
        float yaw = Mth.rotLerp(partial, e.headYawO, e.headYaw);
        float pitch = Mth.lerp(partial, e.headPitchO, e.headPitch);
        s.yRot = Mth.wrapDegrees(yaw - s.bodyRot);
        s.xRot = pitch;
        s.actionTicks = e.sinceShot(partial);
        s.beamFrom = null;
        if (s.actionTicks < 3.0F) {
            Vec3 f = Vec3.directionFromRotation(pitch, yaw);
            // the flash in front of the two mouths: beamTo holds the step from one barrel to the other
            Vec3 side = Vec3.directionFromRotation(0.0F, yaw + 90.0F).scale(Turret.MUZZLE_SIDE);
            s.beamFrom = new Vec3(0.0, Turret.MUZZLE_Y, 0.0).add(f.scale(Turret.MUZZLE_FORWARD + 0.12)).add(side);
            s.beamTo = side.scale(-2.0);
        }
    }

    @Override
    protected void extra(AnimState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.beamFrom != null) {
            float k = 1.0F - s.actionTicks / 3.0F;
            for (int barrel = 0; barrel < 2; barrel++) {
                poseStack.pushPose();
                poseStack.translate(s.beamFrom.x + s.beamTo.x * barrel, s.beamFrom.y + s.beamTo.y * barrel, s.beamFrom.z + s.beamTo.z * barrel);
                Beams.billboard(poseStack, collector, FLASH, camera.orientation, 0.22F + 0.18F * k, ((int) (k * 255) << 24) | 0x7FF8FF,
                        s.ageInTicks + barrel * 7.0F, false);
                poseStack.popPose();
            }
        }
    }
}
