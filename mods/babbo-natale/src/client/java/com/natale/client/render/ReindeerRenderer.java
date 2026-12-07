package com.natale.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.natale.Natale;
import com.natale.entity.Reindeer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;

/** The reindeer mob: one texture, the red nose glowing in the dark (only the red-nosed ones have it). */
public class ReindeerRenderer extends MobRenderer<Reindeer, ReindeerRenderer.State, ReindeerModel> {
    public static final Identifier TEXTURE = Natale.id("textures/entity/reindeer.png");
    public static final Identifier GLOW = Natale.id("textures/entity/reindeer_glow.png");
    /** How far the reindeer rears up (degrees), about its hind hooves (blocks behind the middle). */
    public static final float REAR_DEGREES = 38.0F;
    public static final float REAR_PIVOT = 0.58F;

    public static class State extends LivingEntityRenderState {
        public boolean redNose;
        public boolean saddled;
        public boolean tamed;
        public float eat;
        public float stand;
        public float mouth;
        public boolean animateTail;
        public float seed;
        /** Drawn in the sleigh's team: harness on, galloping with {@link #gallop}. */
        public boolean inTeam;
        public boolean flying;
        public float gallop;
        /** 0 standing still, 1 at full gallop. */
        public float gallopAmount;
    }

    public ReindeerRenderer(EntityRendererProvider.Context context) {
        super(context, new ReindeerModel(BbModel.load(context.getResourceManager(), Natale.id("geometry/reindeer.bbmodel"))), 0.7F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return RenderTypes.eyes(GLOW);
            }
        });
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return TEXTURE;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Reindeer e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.redNose = e.redNose();
        s.saddled = !e.getItemBySlot(EquipmentSlot.SADDLE).isEmpty();
        s.tamed = e.isTamed();
        s.eat = e.getEatAnim(partial);
        s.stand = e.getStandAnim(partial);
        s.mouth = e.getMouthAnim(partial);
        s.animateTail = e.tailCounter > 0;
        s.seed = (e.getId() * 0.618F) % 6.2831855F;
        s.inTeam = false;
    }

    @Override
    protected void setupRotations(State s, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(s, poseStack, bodyRot, scale);
        if (s.stand > 0.0F) {
            poseStack.translate(0.0F, 0.0F, REAR_PIVOT);
            poseStack.rotateDegrees(Axis.XP, REAR_DEGREES * s.stand);
            poseStack.translate(0.0F, 0.0F, -REAR_PIVOT);
        }
    }

    @Override
    protected void scale(State s, PoseStack poseStack) {
        if (s.isBaby) {
            poseStack.scale(0.55F, 0.55F, 0.55F);
        }
    }
}
