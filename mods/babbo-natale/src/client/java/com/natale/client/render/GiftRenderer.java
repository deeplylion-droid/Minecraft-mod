package com.natale.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.natale.Natale;
import com.natale.entity.Gift;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * A present on the ground (gift.bbmodel, six wrapping papers). In the air it spins and tips over; a bomb
 * (the Giant Reindeer's) flashes white faster and faster and swells before it blows.
 */
public class GiftRenderer extends EntityRenderer<Gift, GiftRenderer.State> {
    private static final Identifier[] WRAPS = new Identifier[Gift.WRAPS];

    static {
        for (int i = 0; i < WRAPS.length; i++) {
            WRAPS[i] = Natale.id("textures/entity/gift_" + i + ".png");
        }
    }

    public static class State extends EntityRenderState {
        public int wrap;
        public float yaw;
        public float tilt;
        public boolean bomb;
        public float fuse;
    }

    public static class GiftModel extends EntityModel<State> {
        public GiftModel(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
        }
    }

    private final GiftModel model;

    public GiftRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.35F;
        this.model = new GiftModel(BbModel.load(context.getResourceManager(), Natale.id("geometry/gift.bbmodel")));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Gift gift, State s, float partial) {
        super.extractRenderState(gift, s, partial);
        s.wrap = Math.floorMod(gift.wrap(), Gift.WRAPS);
        s.yaw = (gift.getId() * 47 % 360) + Mth.lerp(partial, gift.spinO, gift.spin);
        s.tilt = Mth.lerp(partial, gift.tiltO, gift.tilt);
        s.bomb = gift.isBomb();
        s.fuse = Math.max(0.0F, gift.fuse() - partial);
    }

    @Override
    public void submit(State s, PoseStack ps, SubmitNodeCollector collector, CameraRenderState camera) {
        ps.pushPose();
        ps.rotateDegrees(Axis.YP, s.yaw);
        if (s.tilt > 0.0F) {
            // tumbling about its middle
            ps.translate(0.0F, 0.25F, 0.0F);
            ps.rotateDegrees(Axis.XP, s.tilt * 32.0F);
            ps.translate(0.0F, -0.25F, 0.0F);
        }
        int overlay = OverlayTexture.NO_OVERLAY;
        if (s.bomb) {
            float left = s.fuse / Gift.FUSE;
            float swell = 1.0F + 0.18F * (1.0F - left) + (left < 0.2F ? 0.05F * Mth.sin(s.ageInTicks * 2.5F) : 0.0F);
            ps.scale(swell, swell, swell);
            int every = s.fuse > 30 ? 10 : s.fuse > 12 ? 5 : 2;
            boolean white = ((int) s.fuse % every) < Math.max(1, every / 2);
            overlay = OverlayTexture.pack(OverlayTexture.u(white ? 0.8F : 0.0F), OverlayTexture.v(false));
        }
        ps.scale(-1.0F, -1.0F, 1.0F);
        ps.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, s, ps, WRAPS[s.wrap], s.lightCoords, overlay, s.outlineColor);
        ps.popPose();
        super.submit(s, ps, collector, camera);
    }
}
