package com.prigioni.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.prigioni.Prigioni;
import com.prigioni.defense.Turret;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The sentry turret: the head turns to its aim, the guns tilt, kick back and flash at every shot. */
public class TurretRenderer extends PropRenderer<Turret> {
    public static final Identifier FLASH = Prigioni.id("textures/entity/glow.png");
    public static final float KICK = 1.5F;
    public static final float KICK_TICKS = 4.0F;

    public TurretRenderer(EntityRendererProvider.Context context) {
        super(context, new AnimModel.Spec("turret", Map.of()), 0.45F);
        this.setPoser((m, s) -> {
            var head = m.bb.find("head");
            var gun = m.bb.find("gun");
            if (head != null) {
                head.yRot += s.yRot * Mth.DEG_TO_RAD;
            }
            if (gun != null) {
                gun.xRot += s.xRot * Mth.DEG_TO_RAD;
                gun.z += KICK * Math.max(0.0F, 1.0F - s.actionTicks / KICK_TICKS);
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
            s.beamFrom = new Vec3(0.0, Turret.MUZZLE_Y, 0.0).add(f.scale(Turret.MUZZLE_FORWARD + 0.12));
        }
    }

    @Override
    protected void extra(AnimState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.beamFrom != null) {
            float k = 1.0F - s.actionTicks / 3.0F;
            poseStack.pushPose();
            poseStack.translate(s.beamFrom.x, s.beamFrom.y, s.beamFrom.z);
            Beams.billboard(poseStack, collector, FLASH, camera.orientation, 0.25F + 0.2F * k, ((int) (k * 255) << 24) | 0xFFE080, s.ageInTicks, false);
            poseStack.popPose();
        }
    }
}
