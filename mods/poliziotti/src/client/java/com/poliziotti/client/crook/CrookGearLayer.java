package com.poliziotti.client.crook;

import com.mojang.blaze3d.vertex.PoseStack;
import com.poliziotti.Poliziotti;
import com.poliziotti.client.render.BbModel;
import com.poliziotti.client.render.Piece;
import com.poliziotti.client.render.Sway;
import com.poliziotti.entity.Crook;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * What a crook wears when it is not pretending: the bandit's mask and the beanie, the sack of loot on
 * its back, the handcuffs (string with a red bow, or gold with a gem) on its crossed arms, the stars
 * going round its head when it is stunned. And what it holds in its free right hand (bat, spray can).
 */
public class CrookGearLayer extends RenderLayer<CrookRenderState, CrookModel> {
    private static final RenderType GEAR = RenderTypes.entityCutout(Poliziotti.id("textures/entity/crook_gear.png"));
    private final @Nullable Piece mask, beanie, sack, stars, cuffsString, cuffsGold;

    public CrookGearLayer(RenderLayerParent<CrookRenderState, CrookModel> parent, ResourceManager manager) {
        super(parent);
        BbModel bb = BbModel.load(manager, Poliziotti.id("geometry/crook_gear.bbmodel"));
        this.mask = Piece.of(bb, "mask");
        this.beanie = Piece.of(bb, "beanie");
        this.sack = Piece.of(bb, "sack", "sack_bag");
        this.stars = Piece.of(bb, "stars", "stars", "star_0", "star_1", "star_2");
        this.cuffsString = Piece.of(bb, "cuffs_string");
        this.cuffsGold = Piece.of(bb, "cuffs_gold");
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CrookRenderState s, float yRot, float xRot) {
        if (s.isInvisible) {
            return;
        }
        CrookModel model = this.getParentModel();
        ModelPart root = model.root();
        ModelPart head = model.getHead();
        int overlay = LivingEntityRenderer.getOverlayCoords(s, 0.0F);
        if (s.masked) {
            Piece.submit(poseStack, collector, root, head, this.mask, Piece.NONE, GEAR, light, overlay);
            Piece.submit(poseStack, collector, root, head, this.beanie, Piece.NONE, GEAR, light, overlay);
        }
        if (s.sack) {
            // the bag hangs from the straps and bounces with the steps (it only ever swings away from the back)
            Sway sway = Sway.of(s.id);
            sway.update(s.ageInTicks, s.x, s.y, s.z, s.bodyRot);
            float step = s.walkAnimationSpeed * Math.abs(Mth.cos(s.walkAnimationPos * 0.6662F)) * (s.running ? 0.45F : 0.2F);
            float back = Mth.clamp(Math.max(0.0F, sway.pitch) * 0.8F + step + Math.max(0.0F, -sway.lift) * 0.3F, 0.0F, 0.9F);
            float[] bag = {back, 0.0F, Mth.clamp(sway.roll * 0.4F, -0.35F, 0.35F)};
            Piece.submit(poseStack, collector, root, root.getChild("body"), this.sack, bag, GEAR, light, overlay);
        }
        if (s.phase == Crook.Phase.STUNNED) {
            float t = s.phaseAge;
            float in = Math.min(1.0F, t / 6.0F);
            float[] spin = new float[12];
            spin[1] = t * 0.28F;
            for (int i = 0; i < 3; i++) {
                // each star twinkles round its own centre as the ring turns
                spin[3 + i * 3 + 2] = Mth.sin(t * 0.5F + i * 2.1F) * 0.4F;
                spin[3 + i * 3 + 1] = -t * 0.28F;
            }
            poseStack.pushPose();
            poseStack.translate(0.0F, (1.0F - in) * 0.3F, 0.0F);
            Piece.submit(poseStack, collector, root, head, this.stars, spin, GEAR, light, overlay);
            poseStack.popPose();
        }
        if (s.crossedArms() && s.cuffs != 0) {
            Piece.submit(poseStack, collector, root, model.crossedArms(), s.cuffs == 2 ? this.cuffsGold : this.cuffsString, Piece.NONE, GEAR, light,
                    overlay);
        }
        if (!s.crossedArms() && !s.handItem.isEmpty()) {
            poseStack.pushPose();
            root.translateAndRotate(poseStack);
            model.rightArm().translateAndRotate(poseStack);
            poseStack.rotate(Axis.XP.rotationDegrees(-90.0F));
            poseStack.rotate(Axis.YP.rotationDegrees(180.0F));
            poseStack.translate(0.0F, 0.125F, -0.5F);
            s.handItem.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, s.outlineColor);
            poseStack.popPose();
        }
    }
}
