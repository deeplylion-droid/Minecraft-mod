package com.poliziotti.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.poliziotti.Poliziotti;
import com.poliziotti.entity.LaserCell;
import com.poliziotti.entity.Prison;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The two prisons. The cardboard box: its flaps tremble while somebody is inside (and the whole box
 * jumps now and then: it wants out). The laser cell: red lasers that hum and flicker, a gold frame,
 * the siren on the roof turning and flashing red and blue while it holds somebody.
 */
public class PrisonRenderer<T extends Prison> extends EntityRenderer<T, PrisonRenderer.State> {
    public static class State extends EntityRenderState {
        float yaw;
        int inmates;
        float time;
        boolean laser;
    }

    static final class Model extends EntityModel<State> {
        private final @Nullable ModelPart flapNorth, flapSouth, flapEast, flapWest;
        private final @Nullable ModelPart siren, lasersFront, lasersRight, lasersLeft;

        Model(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.flapNorth = bb.find("flap_north");
            this.flapSouth = bb.find("flap_south");
            this.flapEast = bb.find("flap_east");
            this.flapWest = bb.find("flap_west");
            this.siren = bb.find("siren");
            this.lasersFront = bb.find("lasers_front");
            this.lasersRight = bb.find("lasers_right");
            this.lasersLeft = bb.find("lasers_left");
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            float t = s.time;
            if (s.inmates > 0) {
                // somebody inside pushing: the flaps flap
                float k = 0.06F + 0.05F * Math.max(0.0F, Mth.sin(t * 0.21F));
                rock(this.flapNorth, Mth.sin(t * 0.9F) * k, 0.0F);
                rock(this.flapSouth, Mth.sin(t * 1.1F + 1.0F) * k, 0.0F);
                rock(this.flapEast, 0.0F, Mth.sin(t * 1.0F + 2.0F) * k);
                rock(this.flapWest, 0.0F, Mth.sin(t * 0.8F + 3.0F) * k);
                if (this.siren != null) {
                    this.siren.yRot += t * 0.25F;
                }
            }
        }

        private static void rock(@Nullable ModelPart p, float x, float z) {
            if (p != null) {
                p.xRot += x;
                p.zRot += z;
            }
        }

        /** This copy draws only the siren (the glow pass of the siren). */
        Model sirenOnly() {
            skip(this.root(), true);
            if (this.siren != null) {
                skip(this.siren, false);
            }
            return this;
        }

        /** This copy draws everything but the siren (the glow pass of the lasers). */
        Model withoutSiren() {
            if (this.siren != null) {
                this.siren.visible = false;
            }
            return this;
        }

        private static void skip(ModelPart p, boolean skip) {
            p.skipDraw = skip;
            p.getAllParts().forEach(c -> c.skipDraw = skip);
        }
    }

    private final Model model;
    private final @Nullable Model lasers;
    private final @Nullable Model siren;
    private final RenderType texture;
    private final @Nullable RenderType glow;
    private final boolean laser;

    public PrisonRenderer(EntityRendererProvider.Context context, String name, boolean laser) {
        super(context);
        Identifier geometry = Poliziotti.id("geometry/" + name + ".bbmodel");
        this.model = new Model(BbModel.load(context.getResourceManager(), geometry));
        this.lasers = laser ? new Model(BbModel.load(context.getResourceManager(), geometry)).withoutSiren() : null;
        this.siren = laser ? new Model(BbModel.load(context.getResourceManager(), geometry)).sirenOnly() : null;
        this.texture = RenderTypes.entityCutout(Poliziotti.id("textures/entity/" + name + ".png"));
        this.glow = laser ? RenderTypes.eyes(Poliziotti.id("textures/entity/" + name + "_glow.png")) : null;
        this.laser = laser;
        this.shadowRadius = laser ? 1.3F : 0.7F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T prison, State s, float partial) {
        super.extractRenderState(prison, s, partial);
        s.yaw = prison.getYRot(partial);
        s.inmates = prison.getPassengers().size();
        s.time = prison.tickCount + partial;
        s.laser = prison instanceof LaserCell;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(180.0F - s.yaw));
        if (!this.laser && s.inmates > 0) {
            // every few seconds the box jumps: the crook inside is not happy
            float p = (s.time % 70.0F) / 70.0F;
            if (p > 0.85F) {
                float k = Mth.sin((p - 0.85F) / 0.15F * Mth.PI);
                poseStack.translate(0.0F, k * 0.06F, 0.0F);
                poseStack.rotate(Axis.ZP.rotation(Mth.sin(s.time * 2.3F) * 0.05F * k));
            }
        }
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, s, poseStack, this.texture, s.lightCoords, OverlayTexture.NO_OVERLAY, EntityRenderState.NO_OUTLINE);
        if (this.glow != null && this.lasers != null && this.siren != null) {
            // the lasers hum and flicker
            float flicker = 0.82F + 0.18F * Mth.sin(s.time * 1.7F) * Mth.sin(s.time * 0.37F + 1.0F);
            if ((int) (s.time * 7.0F) % 23 == 0) {
                flicker = 0.4F;
            }
            int tint = ARGB.colorFromFloat(1.0F, flicker, flicker, flicker);
            collector.submitModel(this.lasers, s, poseStack, this.glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tint, null,
                    EntityRenderState.NO_OUTLINE);
            if (s.inmates > 0) {
                // the siren flashes red and blue in turn while there is somebody in
                boolean red = ((int) (s.time / 6.0F) & 1) == 0;
                int flash = red ? ARGB.colorFromFloat(1.0F, 1.0F, 0.2F, 0.2F) : ARGB.colorFromFloat(1.0F, 0.25F, 0.4F, 1.0F);
                collector.submitModel(this.siren, s, poseStack, this.glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, flash, null,
                        EntityRenderState.NO_OUTLINE);
            }
        }
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }
}
