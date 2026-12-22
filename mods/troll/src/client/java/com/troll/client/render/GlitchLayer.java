package com.troll.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.troll.Troll;
import com.troll.client.ClientState;
import com.troll.client.fx.GlitchFx;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * The glitch on a player's body: for a second after a trick his model splits in magenta and cyan
 * copies that jump about; a ghost flickers pale; the king in his glitch form wears corrupted pixels
 * that move over his skin and the broken crown, whose loose pixels never stay in place.
 */
public class GlitchLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier[] SKIN = {Troll.id("textures/entity/glitch_skin_0.png"), Troll.id("textures/entity/glitch_skin_1.png"),
            Troll.id("textures/entity/glitch_skin_2.png"), Troll.id("textures/entity/glitch_skin_3.png")};
    private static final Identifier CROWN = Troll.id("textures/entity/glitch_crown.png");
    private static final Identifier CROWN_GLOW = Troll.id("textures/entity/glitch_crown_glow.png");

    private final ModelPart crown;
    private final List<ModelPart> pixels = new ArrayList<>();
    private final List<PartPose> rest = new ArrayList<>();

    public GlitchLayer(AvatarRenderer<?> renderer, ResourceManager manager) {
        super(renderer);
        BbModel model = BbModel.load(manager, Troll.id("geometry/glitch_crown.bbmodel"));
        this.crown = model.find("crown");
        if (this.crown != null) {
            this.crown.setInitialPose(PartPose.ZERO);
            this.crown.resetPose();
        }
        for (int i = 1; i <= 6; i++) {
            ModelPart p = model.find("pixel" + i);
            if (p != null) {
                this.pixels.add(p);
                this.rest.add(p.getInitialPose());
            }
        }
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        TrollVisual v = state.getData(TrollVisual.KEY);
        if (v == null || state.isInvisible) {
            return;
        }
        PlayerModel model = this.getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        Identifier skin = state.skin.body().texturePath();
        long step = (long) (v.time / 1.5F);

        if (v.split >= 0.0F) {
            float k = 1.0F - v.split / GlitchFx.SPLIT;
            int a = (int) (150 * Math.min(1.0F, k * 1.6F));
            float dx = (0.04F + 0.14F * TrollVisual.hash(step, v.id)) * (0.35F + 0.65F * k);
            float dy = (TrollVisual.hash(step, v.id + 1) - 0.5F) * 0.12F * k;
            // now and then a copy is torn a whole step away
            if (TrollVisual.hash(step, v.id + 2) < 0.2F * k) {
                dx *= 3.2F;
            }
            boolean own = Tint.custom();
            copy(poseStack, collector, model, state, skin, overlay, dx, dy, ARGB.color(a, own ? ClientState.config.color() : 0xFF1E6E));
            copy(poseStack, collector, model, state, skin, overlay, -dx, -dy, ARGB.color(a, own ? ClientState.config.color2() : 0x1EEBFF));
        } else if (v.ghost && step % 3 != 0) {
            float dy = (TrollVisual.hash(step, v.id) - 0.5F) * 0.08F;
            copy(poseStack, collector, model, state, skin, overlay, 0.03F, dy, ARGB.color(110, 150, 240, 255));
        } else if (v.lagging) {
            copy(poseStack, collector, model, state, skin, overlay, 0.0F, 0.0F, ARGB.color(120, 170, 175, 190));
        }

        if (!v.form) {
            return;
        }
        int frame = Math.floorMod((int) (v.time / 3.0F) * 7 + (int) (TrollVisual.hash((long) (v.time / 3.0F), 9) * 4.0F), SKIN.length);
        collector.submitModel(model, state, poseStack, RenderTypes.entityTranslucent(Tint.of(SKIN[frame])), LightCoordsUtil.FULL_BRIGHT, overlay, -1,
                null, 0);
        if (this.crown == null || !ClientState.config.crown()) {
            return;
        }
        for (int i = 0; i < this.pixels.size(); i++) {
            ModelPart p = this.pixels.get(i);
            PartPose r = this.rest.get(i);
            long s = (long) (v.time / (2.0F + i % 3));
            p.x = r.x() + (TrollVisual.hash(s, i * 3) - 0.5F) * 3.0F;
            p.y = r.y() + (TrollVisual.hash(s, i * 3 + 1) - 0.5F) * 2.5F + Mth.sin(v.time * 0.12F + i) * 0.8F;
            p.z = r.z() + (TrollVisual.hash(s, i * 3 + 2) - 0.5F) * 3.0F;
            p.visible = TrollVisual.hash(s, i + 40) > 0.12F;
        }
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        model.head.translateAndRotate(poseStack);
        if (TrollVisual.hash(step, 77) < 0.05F) {
            // the whole crown jumps to one side for an instant
            poseStack.translate(0.06F, 0.0F, 0.0F);
        }
        collector.submitModelPart(this.crown, poseStack, RenderTypes.entityCutout(Tint.of(CROWN)), light, overlay, null);
        collector.submitModelPart(this.crown, poseStack, RenderTypes.eyes(Tint.of(CROWN_GLOW)), light, overlay, null);
        poseStack.popPose();
    }

    private static void copy(PoseStack poseStack, SubmitNodeCollector collector, PlayerModel model, AvatarRenderState state, Identifier skin,
                             int overlay, float dx, float dy, int tint) {
        poseStack.pushPose();
        poseStack.translate(dx, dy, 0.0F);
        collector.submitModel(model, state, poseStack, RenderTypes.entityTranslucent(skin), LightCoordsUtil.FULL_BRIGHT, overlay, tint, null, 0);
        poseStack.popPose();
    }
}
