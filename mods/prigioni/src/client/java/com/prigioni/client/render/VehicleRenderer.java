package com.prigioni.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.prigioni.Prigioni;
import com.prigioni.vehicle.Ladder;
import com.prigioni.vehicle.Vehicle;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The bus, the black van, the fire truck and the cargo plane, each from its Blockbench model: wheels turning
 * with the road, the doors (folding, sliding, the plane's ramp), the propellers, the fire truck's ladder
 * turning to the fire.
 */
public class VehicleRenderer extends EntityRenderer<Vehicle, AnimState> {
    /** Moving parts (in model units and radians: the agent's manifest gives the axes). */
    // the numbers of the models (pixels and radians, ModelPart rotations)
    /** Wheel radius of each kind (blocks): bus 9.5 px, van 6.5, plane 5.4, fire truck 9. */
    private static final float[] WHEEL_RADIUS = {9.5F / 16.0F, 6.5F / 16.0F, 5.4F / 16.0F, 9.0F / 16.0F};
    /** The bus door swings out to the right and stands square to the side. */
    public static final float BUS_DOOR_OPEN = -Mth.HALF_PI;
    /** The van's door slides back along the rails. */
    public static final float VAN_DOOR_SLIDE = 23.0F;
    /** The plane's ramp: open, its foot on the ground. */
    public static final float RAMP_OPEN = -1.9282F;
    /** The roof lights flash: one colour, then the other, this many ticks each. */
    private static final float FLASH = 6.0F;

    private record Look(AnimModel model, @Nullable AnimModel glow, Identifier texture, @Nullable Identifier glowTexture) {
    }

    private final Map<Vehicle.Kind, Look> looks = new EnumMap<>(Vehicle.Kind.class);

    public VehicleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.4F;
        for (Vehicle.Kind k : Vehicle.Kind.values()) {
            String name = switch (k) {
                case BUS -> "bus";
                case VAN -> "van";
                case PLANE -> "plane";
                case FIRE_TRUCK -> "fire_truck";
            };
            AnimModel.Spec spec = new AnimModel.Spec(name, Map.of());
            AnimModel model = AnimModel.load(context.getResourceManager(), spec, AnimModel.Pass.OPAQUE);
            Identifier tex = Prigioni.id("textures/entity/" + name + ".png");
            Identifier glowId = Prigioni.id("textures/entity/" + name + "_glow.png");
            boolean hasGlow = context.getResourceManager().getResource(glowId).isPresent();
            AnimModel glow = hasGlow ? AnimModel.load(context.getResourceManager(), spec, AnimModel.Pass.ALL) : null;
            model.poser = VehicleRenderer::pose;
            if (glow != null) {
                glow.poser = VehicleRenderer::pose;
            }
            this.looks.put(k, new Look(model, glow, tex, hasGlow ? glowId : null));
        }
    }

    private static void pose(AnimModel m, AnimState s) {
        // rolling forward (towards the model's -Z) turns the wheels forward: xRot grows
        for (String w : new String[]{"wheel_fl", "wheel_fr", "wheel_ml", "wheel_mr", "wheel_rl", "wheel_rr"}) {
            ModelPart p = m.bb.find(w);
            if (p != null) {
                p.xRot += s.wheel;
            }
        }
        boolean red = ((int) (s.ageInTicks / FLASH) & 1) == 0;
        ModelPart lr = m.bb.find("light_red");
        ModelPart lb = m.bb.find("light_blue");
        if (lr != null && lb != null) {
            lr.visible = red;
            lb.visible = !red;
        }
        ModelPart door = m.bb.find("door");
        if (door != null) {
            door.yRot += BUS_DOOR_OPEN * s.door;
        }
        ModelPart slide = m.bb.find("side_door");
        if (slide != null) {
            slide.z += VAN_DOOR_SLIDE * s.door;
        }
        ModelPart ramp = m.bb.find("ramp");
        if (ramp != null) {
            ramp.xRot += RAMP_OPEN * s.door;
        }
        for (String prop : new String[]{"propeller_left", "propeller_right"}) {
            ModelPart p = m.bb.find(prop);
            if (p != null) {
                p.zRot += s.spin;
            }
        }
        ModelPart base = m.bb.find("ladder_base");
        if (base != null) {
            base.yRot += s.yRot * Mth.DEG_TO_RAD;
        }
        ModelPart ladder = m.bb.find("ladder");
        if (ladder != null) {
            ladder.xRot -= Ladder.RAISE * s.tilt;
        }
        ModelPart nozzle = m.bb.find("nozzle");
        if (nozzle != null) {
            nozzle.xRot += Ladder.AIM * s.tilt;
        }
    }

    @Override
    public AnimState createRenderState() {
        return new AnimState();
    }

    @Override
    public void extractRenderState(Vehicle e, AnimState s, float partial) {
        super.extractRenderState(e, s, partial);
        s.bodyRot = e.getYRot(partial);
        s.variant = e.kind().ordinal();
        s.wheel = Mth.lerp(partial, e.rolledO, e.rolled) / WHEEL_RADIUS[e.kind().ordinal()];
        s.door = Mth.lerp(partial, e.doorOpenO, e.doorOpen);
        s.spin = e.kind() == Vehicle.Kind.PLANE ? s.ageInTicks * 1.3F : 0.0F;
        s.xRot = e.bodyPitch();
        s.yRot = Mth.rotLerp(partial, e.turntableO, e.turntable);
        s.tilt = Mth.lerp(partial, e.ladderO, e.ladder);
        s.dying = -1.0F;
        s.action = 0;
        s.forced = null;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Vehicle e, float partial) {
        return super.getBoundingBoxForCulling(e, partial).inflate(e.kind() == Vehicle.Kind.PLANE ? 8.0 : 6.0);
    }

    @Override
    public void submit(AnimState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Look look = this.looks.get(Vehicle.Kind.values()[Math.max(0, Math.min(3, s.variant))]);
        if (look == null || look.model.empty) {
            super.submit(s, poseStack, collector, camera);
            return;
        }
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(180.0F - s.bodyRot));
        if (s.xRot != 0.0F) {
            poseStack.rotate(Axis.XP.rotationDegrees(s.xRot));
        }
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(look.model, s, poseStack, RenderTypes.entityCutout(look.texture), s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        if (look.glow != null && look.glowTexture != null) {
            collector.order(1).submitModel(look.glow, s, poseStack, RenderTypes.eyes(look.glowTexture), s.lightCoords, OverlayTexture.NO_OVERLAY,
                    s.outlineColor);
        }
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }
}
