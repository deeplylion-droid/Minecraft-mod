package com.natale.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.natale.Natale;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.crystal.EndCrystalModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.Vec3;

/**
 * The End crystals are giant Christmas baubles (bauble.bbmodel, six colours), floating and turning over the
 * vanilla bedrock base; their beams are candy canes.
 */
public class BaubleRenderer extends EntityRenderer<EndCrystal, BaubleRenderer.State> {
    private static final Identifier BASE_TEXTURE = Identifier.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");
    private static final Identifier[] TEXTURES = new Identifier[6];
    private static final RenderType GLOW = RenderTypes.eyes(Natale.id("textures/entity/bauble_glow.png"));
    /** Blocks across (the model is 16 px across). */
    private static final float SIZE = 2.3F;

    static {
        for (int i = 0; i < TEXTURES.length; i++) {
            TEXTURES[i] = Natale.id("textures/entity/bauble_" + i + ".png");
        }
    }

    public static class State extends EndCrystalRenderState {
        public int colour;
    }

    private static final class Ball extends EntityModel<State> {
        Ball(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
        }
    }

    private final EndCrystalModel base;
    private final Ball ball;

    public BaubleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
        // only the bedrock base of the vanilla crystal
        this.base = new EndCrystalModel(context.bakeLayer(ModelLayers.END_CRYSTAL)) {
            @Override
            public void setupAnim(EndCrystalRenderState state) {
                super.setupAnim(state);
                this.outerGlass.visible = false;
            }
        };
        this.ball = new Ball(BbModel.load(context.getResourceManager(), Natale.id("geometry/bauble.bbmodel")));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(EndCrystal entity, State s, float partial) {
        super.extractRenderState(entity, s, partial);
        s.ageInTicks = entity.time + partial;
        s.showsBottom = entity.showsBottom();
        BlockPos target = entity.getBeamTarget();
        s.beamOffset = target != null ? Vec3.atCenterOf(target).subtract(entity.getPosition(partial)) : null;
        // each pillar keeps its colour
        s.colour = Math.floorMod(Mth.floor(entity.getX()) * 31 + Mth.floor(entity.getZ()) * 17, TEXTURES.length);
    }

    @Override
    public boolean shouldRender(EndCrystal entity, Frustum culler, double camX, double camY, double camZ, float partial) {
        return super.shouldRender(entity, culler, camX, camY, camZ, partial) || entity.getBeamTarget() != null;
    }

    @Override
    public void submit(State s, PoseStack ps, SubmitNodeCollector collector, CameraRenderState camera) {
        ps.pushPose();
        ps.scale(2.0F, 2.0F, 2.0F);
        ps.translate(0.0F, -0.5F, 0.0F);
        collector.submitModel(this.base, s, ps, BASE_TEXTURE, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        ps.popPose();

        // where the vanilla glass bobs, a little higher (the bauble is bigger)
        float y = 2.3F + EndCrystalRenderer.getY(s.ageInTicks);
        ps.pushPose();
        ps.translate(0.0F, y, 0.0F);
        ps.rotateDegrees(Axis.YP, s.ageInTicks * 1.6F);
        ps.rotateDegrees(Axis.ZP, Mth.sin(s.ageInTicks * 0.07F) * 7.0F);
        ps.scale(-SIZE, -SIZE, SIZE);
        ps.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.ball, s, ps, TEXTURES[s.colour], s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        collector.order(1).submitModel(this.ball, s, ps, GLOW, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        ps.popPose();

        if (s.beamOffset != null) {
            float dx = (float) s.beamOffset.x;
            float dy = (float) s.beamOffset.y;
            float dz = (float) s.beamOffset.z;
            ps.pushPose();
            ps.translate(s.beamOffset);
            GiantReindeerRenderer.submitBeam(-dx, -dy + EndCrystalRenderer.getY(s.ageInTicks), -dz, s.ageInTicks, ps, collector, s.lightCoords);
            ps.popPose();
        }
        super.submit(s, ps, collector, camera);
    }
}
