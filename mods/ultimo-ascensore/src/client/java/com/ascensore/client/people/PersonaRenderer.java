package com.ascensore.client.people;

import com.ascensore.Ascensore;
import com.ascensore.client.hud.Cards;
import com.ascensore.client.lift.ClientLift;
import com.ascensore.lift.Layout;
import com.ascensore.people.Persona;
import com.ascensore.people.Tell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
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
import net.minecraft.world.phys.Vec3;

/** Draws who comes: people with the player's model, monsters with their own. */
public class PersonaRenderer extends EntityRenderer<Persona, PersonaState> {
    private static final float SIZE = 0.9375F;
    private final PersonModel wide = PersonModel.create(false);
    private final PersonModel slim = PersonModel.create(true);

    public PersonaRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
    }

    @Override
    public PersonaState createRenderState() {
        return new PersonaState();
    }

    /** Nobody is seen from the inside: somebody who brushes past the eyes of a player is not drawn for that instant. */
    @Override
    public boolean shouldRender(Persona e, Frustum frustum, double x, double y, double z, float partial) {
        double dx = Mth.lerp(partial, e.xo, e.getX()) - x;
        double dz = Mth.lerp(partial, e.zo, e.getZ()) - z;
        if (e.kind().isEmpty() && dx * dx + dz * dz < 0.15 && y > e.getY() && y < e.getY() + 2.1) {
            return false;
        }
        return super.shouldRender(e, frustum, x, y, z, partial);
    }

    @Override
    protected AABB getBoundingBoxForCulling(Persona e, float partial) {
        return super.getBoundingBoxForCulling(e, partial).inflate(7.0, 3.0, 7.0);
    }

    @Override
    public void extractRenderState(Persona e, PersonaState s, float partial) {
        super.extractRenderState(e, s, partial);
        s.act = e.act();
        s.actAge = e.actAge(partial);
        s.stride = e.stride(partial);
        s.tells = e.tells();
        s.seed = Math.floorMod(e.getId() * 31 + 7, 9973);
        s.bodyRot = Mth.rotLerp(partial, e.yRotO, e.getYRot());
        s.yRot = Mth.lerp(partial, e.headYawOld, e.headYaw);
        s.xRot = Mth.lerp(partial, e.headPitchOld, e.headPitch);
        s.walkAnimationPos = e.walk.position(partial);
        s.walkAnimationSpeed = e.walk.speed(partial);
        if (ClientLift.travelling() && s.z > 0.05 && s.y > Layout.FLOOR - 1.0) {
            // the lift leaves: who is outside goes up (or down) with the corridor
            double gone = Math.min(ClientLift.travelled(partial), 8.0);
            s.y -= ClientLift.direction() * gone;
        }
        Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
        double dx = eye.x - s.x;
        double dz = eye.z - s.z;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        s.toCameraYaw = Mth.wrapDegrees(yaw - s.bodyRot);
        s.toCameraPitch = (float) -(Mth.atan2(eye.y - s.y - 1.5, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
        dress(s, e.kind(), e.skin());
        if (Tell.OMBRA.in(s.tells) && !s.revealed()) {
            s.shadowRadius = 0.0F;
            s.shadowPieces.clear();
        }
    }

    /** Chooses the textures. */
    public static void dress(PersonaState s, String kind, String skin) {
        s.monster = s.revealed() && !kind.isEmpty() ? Monster.of(kind) : null;
        if (s.monster != null) {
            s.body = Looks.body(kind, skin, s.tells);
            s.own = Looks.own(kind, skin);
            s.bodyGlow = Looks.exists("textures/mostri/" + kind + "_pelle_glow.png") ? Ascensore.id("textures/mostri/" + kind + "_pelle_glow.png") : null;
            s.ownGlow = Looks.exists("textures/mostri/" + kind + "_glow.png") ? Ascensore.id("textures/mostri/" + kind + "_glow.png") : null;
        } else {
            s.skin = Looks.skin(skin, s.tells);
        }
    }

    @Override
    public void submit(PersonaState s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        float yaw = s.bodyRot;
        if (s.monster == null && Tell.INDIETRO.in(s.tells) && s.act != Persona.STAND) {
            yaw += 180.0F;
        }
        pose.rotateDegrees(Axis.YP, 180.0F - yaw);
        if (s.monster != null && s.monster.kind.hangs()) {
            pose.scale(Persona.ARM, Persona.ARM, Persona.ARM);
        }
        if (s.monster == null) {
            if (s.is(Persona.PEEK)) {
                // leaning sideways out of the door
                pose.rotateDegrees(Axis.ZP, s.x > 0.5 ? 9.0F : -9.0F);
            }
            if (Tell.FLUTTUA.in(s.tells)) {
                pose.translate(0.0F, 0.13F + 0.03F * Mth.sin(s.ageInTicks * 0.09F), 0.0F);
            }
            if (s.is(Persona.CHEER)) {
                pose.translate(0.0F, Math.abs(Mth.sin(s.ageInTicks * 0.35F + s.seed)) * 0.28F, 0.0F);
            }
        }
        draw(s, pose, collector, s.lightCoords, s.outlineColor, s.skin != null && s.skin.slim() ? this.slim : this.wide);
        pose.popPose();
        super.submit(s, pose, collector, camera);
    }

    /** Draws it standing at the origin of the pose, its front towards -z. */
    public static void draw(PersonaState s, PoseStack pose, SubmitNodeCollector collector, int light, int outline, PersonModel person) {
        pose.pushPose();
        pose.scale(-SIZE, -SIZE, SIZE);
        pose.translate(0.0F, -1.501F, 0.0F);
        int overlay = OverlayTexture.NO_OVERLAY;
        if (s.monster != null) {
            Monster m = s.monster;
            if (m.kind.hangs() && Cards.hurts()) {
                overlay = OverlayTexture.pack(0.0F, true);
            }
            collector.submitModel(m.skin, s, pose, RenderTypes.entityCutout(s.body), light, overlay, outline);
            collector.submitModel(m.flesh, s, pose, RenderTypes.entityCutout(s.own), light, overlay, outline);
            glow(m.skin, s, pose, collector, s.bodyGlow);
            glow(m.flesh, s, pose, collector, s.ownGlow);
        } else if (s.skin != null) {
            collector.submitModel(person, s, pose, RenderTypes.entityTranslucent(s.skin.texture()), light, overlay, outline);
        }
        pose.popPose();
    }

    private static void glow(Monster.Pass pass, PersonaState s, PoseStack pose, SubmitNodeCollector collector, Identifier texture) {
        if (texture != null) {
            collector.order(1).submitModel(pass, s, pose, RenderTypes.eyes(texture), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        }
    }
}
