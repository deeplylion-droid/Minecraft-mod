package com.naufraghi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.raft.ClientSea;
import com.naufraghi.entity.Structure;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Draws a structure with its Blockbench model; the moving parts follow the structure's values (water
 * levels, the sail's turn and belly, the anchor going down...).
 */
public class StructureRenderer<T extends Structure> extends EntityRenderer<T, StructureRenderer.State> {
    public static class State extends EntityRenderState {
        public float yaw;
        public float time;
        public float pop = 1.0F;
        public final float[] v = new float[6];
        public float windRel;
        public float wind;
        public final net.minecraft.client.renderer.item.ItemStackRenderState[] items = {
                new net.minecraft.client.renderer.item.ItemStackRenderState(), new net.minecraft.client.renderer.item.ItemStackRenderState(),
                new net.minecraft.client.renderer.item.ItemStackRenderState(), new net.minecraft.client.renderer.item.ItemStackRenderState()};
        public final float[][] itemPoses = new float[4][];
        public int itemCount;
    }

    private final Model model;
    private final Identifier texture;
    private final String kind;
    private final @Nullable Identifier glow;
    private final net.minecraft.client.renderer.item.ItemModelResolver itemModels;

    public StructureRenderer(EntityRendererProvider.Context context, String kind) {
        super(context);
        this.model = new Model(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/" + kind + ".bbmodel")), kind);
        this.texture = Naufraghi.id("textures/entity/" + kind + ".png");
        this.kind = kind;
        this.glow = kind.equals("pyre") ? Naufraghi.id("textures/entity/pyre_glow.png") : null;
        this.itemModels = context.getItemModelResolver();
        this.shadowRadius = 0.5F;
        this.shadowStrength = 0.6F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot();
        s.time = e.level().getGameTime() + partial;
        s.pop = e.popScale(partial);
        java.util.Arrays.fill(s.v, 0.0F);
        e.renderValues(s.v, partial);
        s.windRel = Mth.wrapDegrees(ClientSea.windYaw() - e.getYRot());
        s.wind = ClientSea.strength();
        s.itemCount = 0;
        if (e instanceof com.naufraghi.entity.ShowsItems shows) {
            for (int i = 0; i < com.naufraghi.entity.ShowsItems.SLOTS; i++) {
                net.minecraft.world.item.ItemStack st = shows.shown(i);
                s.itemPoses[i] = null;
                if (!st.isEmpty()) {
                    this.itemModels.updateForNonLiving(s.items[i], st, net.minecraft.world.item.ItemDisplayContext.FIXED, e);
                    s.itemPoses[i] = shows.itemPose(i, s.time);
                    s.itemCount++;
                }
            }
        }
    }

    @Override
    protected AABB getBoundingBoxForCulling(T e, float partialTicks) {
        return e instanceof com.naufraghi.entity.SignalPyre ? e.getBoundingBox().inflate(2.0, 6.5, 2.0) : e.getBoundingBox().inflate(1.5, 2.0, 1.5);
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
        poseStack.scale(s.pop, s.pop, s.pop);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.model, s, poseStack, RenderTypes.entityCutout(this.texture), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null,
                s.outlineColor);
        if (this.glow != null && s.v[1] > 0.5F) {
            collector.submitModel(this.model, s, poseStack, RenderTypes.eyes(this.glow), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null,
                    s.outlineColor);
        }
        poseStack.popPose();
        if (this.kind.equals("pyre") && s.v[1] > 0.5F) {
            // the fire: taller with the heap
            float stage = s.v[0];
            float h = stage >= 2.0F ? 4.6F : stage >= 1.0F ? 2.6F : 1.3F;
            float r = stage >= 2.0F ? 0.75F : stage >= 1.0F ? 0.65F : 0.5F;
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.15F, 0.0F);
            Flames.ring(collector, poseStack, s.time, 1.0F, stage >= 2.0F ? 11 : stage >= 1.0F ? 8 : 5, r, h, 1.1F + 0.35F * stage, 77L);
            poseStack.popPose();
        }
        if (s.itemCount > 0) {
            for (int i = 0; i < s.items.length; i++) {
                float[] p = s.itemPoses[i];
                if (p == null) {
                    continue;
                }
                poseStack.pushPose();
                poseStack.rotateDegrees(Axis.YP, -s.yaw);
                // {right, up, forward}: the structure's right is -x, its forward +z in this frame
                poseStack.translate(-p[0] * s.pop, p[1] * s.pop, p[2] * s.pop);
                poseStack.rotateDegrees(Axis.YP, p[4]);
                poseStack.rotateDegrees(Axis.XP, p[3]);
                poseStack.scale(p[5] * s.pop, p[5] * s.pop, p[5] * s.pop);
                s.items[i].submit(poseStack, collector, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
                poseStack.popPose();
            }
        }
        super.submit(s, poseStack, collector, camera);
    }

    static final class Model extends EntityModel<State> {
        private final String kind;
        private final BbModel bb;

        Model(BbModel bb, String kind) {
            super(bb.root, RenderTypes::entityCutout);
            this.bb = bb;
            this.kind = kind;
        }

        private @Nullable ModelPart p(String name) {
            return this.bb.find(name);
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            switch (this.kind) {
                case "water_filter" -> this.filter(s);
                case "sail" -> this.sail(s);
                case "anchor" -> this.anchor(s);
                case "rain_catcher" -> this.rain(s);
                case "crate" -> this.crate(s);
                case "grill" -> this.grill(s);
                case "fish_trap" -> this.trap(s);
                case "parasol" -> this.parasol(s);
                case "hammock" -> this.hammock(s);
                case "pyre" -> this.pyre(s);
                default -> {
                }
            }
        }

        private void filter(State s) {
            ModelPart pot = this.p("pot_water");
            if (pot != null) {
                pot.visible = s.v[0] > 0.01F;
                // ModelPart y is downwards: a fuller pot raises the surface
                pot.y += (1.0F - s.v[0]) * 2.0F;
                if (s.v[2] > 0.5F) {
                    pot.y += Mth.sin(s.time * 0.9F) * 0.12F;
                }
            }
            ModelPart cup = this.p("cup_water");
            if (cup != null) {
                cup.visible = s.v[1] > 0.01F;
                cup.y += (1.0F - s.v[1]) * 1.0F;
            }
            ModelPart embers = this.p("embers");
            if (embers != null) {
                embers.visible = s.v[2] > 0.5F;
            }
        }

        private void sail(State s) {
            float open = s.v[0];
            ModelPart rig = this.p("rig");
            if (rig != null) {
                rig.yRot = -s.v[1] * Mth.DEG_TO_RAD;
            }
            ModelPart cloth = this.p("cloth");
            ModelPart roll = this.p("roll");
            if (cloth != null) {
                cloth.visible = open > 0.04F;
                cloth.yScale = Math.max(0.04F, open);
            }
            if (roll != null) {
                roll.visible = open < 0.6F;
                roll.yScale = 1.0F + (1.0F - open) * 0.4F;
            }
            // the belly of the sail: more wind, more belly; it breathes a little
            float belly = (0.55F + 0.45F * s.wind) * open * (1.0F + 0.06F * Mth.sin(s.time * 0.21F));
            ModelPart top = this.p("cloth_top");
            ModelPart mid = this.p("cloth_mid");
            ModelPart low = this.p("cloth_low");
            if (top != null && mid != null && low != null) {
                top.xRot = -(-14.0F * belly) * Mth.DEG_TO_RAD;
                mid.xRot = -(10.0F * belly) * Mth.DEG_TO_RAD;
                low.xRot = -(12.0F * belly) * Mth.DEG_TO_RAD;
            }
            ModelPart flag = this.p("flag");
            if (flag != null) {
                // points downwind, flutters
                flag.yRot = -(s.windRel - 90.0F) * Mth.DEG_TO_RAD + Mth.sin(s.time * 0.5F) * 0.15F;
            }
        }

        private void rain(State s) {
            ModelPart water = this.p("bowl_water");
            if (water != null) {
                water.visible = s.v[0] > 0.01F;
                water.y += (1.0F - s.v[0]) * 1.5F;
            }
            ModelPart drop = this.p("drop");
            if (drop != null) {
                drop.visible = s.v[1] > 0.5F;
                drop.y += -((s.time * 0.9F) % 6.0F);
            }
        }

        private void crate(State s) {
            ModelPart lid = this.p("lid");
            if (lid != null) {
                // hinged at the back, opens up to 100 degrees
                lid.xRot += -s.v[0] * 100.0F * Mth.DEG_TO_RAD;
            }
        }

        private void grill(State s) {
            ModelPart embers = this.p("embers");
            if (embers != null) {
                embers.visible = s.v[0] > 0.5F;
            }
        }

        private void trap(State s) {
            ModelPart bait = this.p("bait");
            if (bait != null) {
                bait.visible = s.v[0] > 0.5F;
            }
        }

        private void parasol(State s) {
            // the fronds flutter in the wind, each a little differently
            for (int i = 0; i < 16; i++) {
                ModelPart frond = this.p("frond_" + i);
                if (frond != null) {
                    float k = 0.02F + 0.05F * s.wind;
                    frond.xRot += k * Mth.sin(s.time * (0.21F + 0.013F * i) + i * 1.7F);
                    frond.zRot += k * 0.6F * Mth.sin(s.time * 0.17F + i * 2.3F);
                }
            }
        }

        private void hammock(State s) {
            ModelPart net = this.p("net");
            if (net != null) {
                net.xRot += s.v[1] * Mth.DEG_TO_RAD;
            }
            ModelPart empty = this.p("net_empty");
            ModelPart full = this.p("net_full");
            if (empty != null && full != null) {
                empty.visible = s.v[0] < 0.5F;
                full.visible = s.v[0] >= 0.5F;
            }
        }

        private void pyre(State s) {
            boolean burnt = s.v[4] > 0.5F;
            int stage = (int) s.v[0];
            ModelPart s0 = this.p("stage_0");
            ModelPart s1 = this.p("stage_1");
            ModelPart s2 = this.p("stage_2");
            ModelPart ash = this.p("ash");
            ModelPart embers = this.p("embers");
            if (s0 != null) {
                s0.visible = true;
            }
            if (s1 != null) {
                s1.visible = !burnt && stage >= 1;
            }
            if (s2 != null) {
                s2.visible = !burnt && stage >= 2;
            }
            if (ash != null) {
                ash.visible = burnt;
            }
            if (embers != null) {
                embers.visible = s.v[1] > 0.5F;
            }
        }

        private void anchor(State s) {
            float d = s.v[0];
            ModelPart stone = this.p("stone");
            if (stone != null) {
                stone.visible = d < 0.3F;
            }
            ModelPart rope = this.p("rope_down");
            if (rope != null) {
                rope.visible = d > 0.05F;
                rope.yScale = Math.max(0.05F, d);
            }
        }
    }
}
