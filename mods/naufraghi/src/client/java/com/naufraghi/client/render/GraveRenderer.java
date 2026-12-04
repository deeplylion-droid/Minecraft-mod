package com.naufraghi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.entity.Grave;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * A castaway's grave: the mound and the crooked driftwood cross with the name carved on the plank
 * (and their straw hat hung on it, if they wore one); at sea, a barrel bobbing with the cross on it.
 */
public class GraveRenderer extends EntityRenderer<Grave, GraveRenderer.State> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/grave.png");
    private static final float PX = 1.0F / 16.0F;
    /** The plank on the cross (model pixels): its middle, and how far its face is in front of the middle of the cross. */
    public static final float PLANK_X = -0.7F;
    public static final float PLANK_Y = 10.6F;
    public static final float PLANK_FRONT = 2.0F;
    public static final float PLANK_WIDTH = 10.4F;
    private static final int CARVED = 0xFF241708;

    public static class State extends EntityRenderState {
        public float yaw;
        public float time;
        public String name = "";
        public boolean hat;
        public boolean afloat;
    }

    private final Model model;

    public GraveRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/grave.bbmodel")));
        this.shadowRadius = 0.35F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Grave e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot();
        s.time = e.tickCount + partial + e.getId() * 13;
        s.name = e.ownerName();
        s.hat = e.hat();
        s.afloat = e.afloat();
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        float bob = 0.0F, roll = 0.0F, pitch = 0.0F;
        if (s.afloat) {
            // the barrel rides the swell
            bob = Mth.sin(s.time * 0.07F) * 0.045F;
            roll = Mth.sin(s.time * 0.05F + 1.3F) * 5.5F;
            pitch = Mth.sin(s.time * 0.061F) * 4.0F;
        }
        poseStack.translate(0.0F, bob, 0.0F);
        poseStack.rotateDegrees(Axis.YP, -s.yaw);
        poseStack.rotateDegrees(Axis.ZP, roll);
        poseStack.rotateDegrees(Axis.XP, pitch);
        // the model (its front, -Z, towards where the entity faces)
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180.0F);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, s, poseStack, RenderTypes.entityCutout(TEXTURE), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null,
                s.outlineColor);
        poseStack.popPose();
        if (!s.name.isEmpty()) {
            // the name carved on the plank: x to the viewer's right, y up, z out of the plank
            Font font = Minecraft.getInstance().font;
            poseStack.pushPose();
            // (the model's +x is the grave's right, the reader's left)
            poseStack.translate(-PLANK_X * PX, PLANK_Y * PX, (PLANK_FRONT + 0.05F) * PX);
            float ts = PX * Math.min(0.32F, PLANK_WIDTH / Math.max(1, font.width(s.name)));
            poseStack.scale(ts, -ts, ts);
            collector.submitText(poseStack, -font.width(s.name) / 2.0F, -3.5F, net.minecraft.network.chat.Component.literal(s.name).getVisualOrderText(),
                    false, Font.DisplayMode.NORMAL, LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 2), CARVED, 0, 0);
            poseStack.popPose();
        }
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    static final class Model extends EntityModel<State> {
        /** The hat hung on the cross, against the model's own size. */
        private static final float HAT_SCALE = 0.62F;
        private final @Nullable ModelPart mound, afloat, hat;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.mound = bb.find("mound");
            this.afloat = bb.find("float");
            this.hat = bb.find("hat");
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            if (this.mound != null) {
                this.mound.visible = !s.afloat;
            }
            if (this.afloat != null) {
                this.afloat.visible = s.afloat;
            }
            if (this.hat != null) {
                this.hat.visible = s.hat;
                // a hat on a cross, not a parasol
                this.hat.xScale = HAT_SCALE;
                this.hat.yScale = HAT_SCALE;
                this.hat.zScale = HAT_SCALE;
                this.hat.zRot += Mth.sin(s.time * 0.045F) * 0.05F;
            }
        }
    }
}
