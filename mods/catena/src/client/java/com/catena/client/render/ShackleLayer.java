package com.catena.client.render;

import com.catena.Catena;
import com.catena.client.rope.Balls;
import com.catena.client.rope.Wrists;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The iron cuffs on the wrists, with the couple's colour, and the one on the ankle of who drags the ball. */
public class ShackleLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final RenderType CUFF = RenderTypes.entityCutout(Catena.id("textures/entity/manetta.png"));
    public static final RenderType BALL = RenderTypes.entityCutout(Catena.id("textures/entity/palla.png"));

    /** The centre of the hole of the ring, in the arm's own space (model pixels), for a 4 and a 3 pixel arm. */
    private static final float RING_X = 4.95F;
    private static final float RING_X_SLIM = 3.95F;
    private static final float RING_Y = 7.3F;
    /** The ring at the back of the ankle cuff, in the right leg's space. */
    private static final Vector3f ANKLE = new Vector3f(0.0F, 9.25F / 16.0F, 4.0F / 16.0F);

    private static final @Nullable ModelPart[] IRON = new ModelPart[4];
    private static final @Nullable ModelPart[] BAND = new ModelPart[4];
    private static @Nullable ModelPart ankle;

    private final AvatarRenderer<?> renderer;

    public ShackleLayer(AvatarRenderer<?> renderer, ResourceManager manager) {
        super(renderer);
        this.renderer = renderer;
        BbModel cuff = BbModel.load(manager, Catena.id("geometry/manetta.bbmodel"));
        String[] names = {"sinistra", "sinistra_slim", "destra", "destra_slim"};
        for (int i = 0; i < 4; i++) {
            IRON[i] = part(cuff, names[i]);
            BAND[i] = part(cuff, names[i] + "_banda");
        }
        BbModel ball = BbModel.load(manager, Catena.id("geometry/palla.bbmodel"));
        ankle = part(ball, "cavigliera");
        Balls.model = part(ball, "palla");
    }

    private static @Nullable ModelPart part(BbModel bb, String name) {
        ModelPart p = bb.find(name);
        if (p != null) {
            p.setInitialPose(PartPose.ZERO);
            p.resetPose();
        }
        return p;
    }

    /** The ring of the cuff in the space of that arm, in blocks. */
    public static Vector3f ring(HumanoidArm arm, boolean slim) {
        float x = slim ? RING_X_SLIM : RING_X;
        return new Vector3f((arm == HumanoidArm.LEFT ? x : -x) / 16.0F, RING_Y / 16.0F, 0.0F);
    }

    /** The cuff, where the pose stack is already on the arm. */
    public static void cuff(PoseStack poseStack, SubmitNodeCollector collector, HumanoidArm arm, boolean slim, int rgb, int light, int overlay) {
        int i = (arm == HumanoidArm.LEFT ? 0 : 2) + (slim ? 1 : 0);
        ModelPart iron = IRON[i];
        ModelPart band = BAND[i];
        if (iron != null) {
            collector.submitModelPart(iron, poseStack, CUFF, light, overlay, null);
        }
        if (band != null) {
            collector.submitModelPart(band, poseStack, CUFF, light, overlay, null, 0xFF000000 | rgb);
        }
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        ChainVisual v = state.getData(ChainVisual.KEY);
        if (v == null || state.isInvisible) {
            return;
        }
        PlayerModel model = this.getParentModel();
        boolean slim = state.skin.model() == PlayerModelType.SLIM;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        boolean world = !v.gui && v.hasEntityPose;
        Matrix4f toEntity = world ? new Matrix4f(v.entityPose).invert() : null;
        Vec3 origin = world ? new Vec3(state.x, state.y, state.z).add(this.renderer.getRenderOffset(state)) : Vec3.ZERO;
        for (HumanoidArm arm : HumanoidArm.values()) {
            if (arm == HumanoidArm.LEFT ? !v.left : !v.right) {
                continue;
            }
            poseStack.pushPose();
            model.root().translateAndRotate(poseStack);
            (arm == HumanoidArm.LEFT ? model.leftArm : model.rightArm).translateAndRotate(poseStack);
            cuff(poseStack, collector, arm, slim, v.rgb, light, overlay);
            if (world) {
                Vector3f r = new Matrix4f(toEntity).mul(poseStack.last().pose()).transformPosition(ring(arm, slim));
                Wrists.put(v.id, arm, origin.add(r.x, r.y, r.z));
            }
            poseStack.popPose();
        }
        if (v.ball) {
            poseStack.pushPose();
            model.root().translateAndRotate(poseStack);
            model.rightLeg.translateAndRotate(poseStack);
            if (ankle != null) {
                collector.submitModelPart(ankle, poseStack, BALL, light, overlay, null);
            }
            if (world) {
                Vector3f r = new Matrix4f(toEntity).mul(poseStack.last().pose()).transformPosition(new Vector3f(ANKLE));
                Balls.ankle(v.id, origin.add(r.x, r.y, r.z));
            }
            poseStack.popPose();
        }
    }
}
