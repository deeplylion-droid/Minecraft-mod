package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsunami.entity.AcidSlime;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/** The acid slime: its model scaled by the slime's size and squashed like a vanilla slime when it jumps. */
public class SlimeRenderer extends CreatureRenderer<AcidSlime> {
    /** The model is a little wider than the hitbox of a size-1 slime. */
    private static final float MODEL_SCALE = 0.86F;

    public SlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new AnimModel.Spec("slime_acido", Map.of(AcidSlime.ATTACK, "attack1", AcidSlime.CAST, "cast"), 6.0F, 0.0F, 0.0F), 0.3F);
    }

    @Override
    public void extractRenderState(AcidSlime e, AnimState s, float partial) {
        super.extractRenderState(e, s, partial);
        s.size = e.getSize();
        s.squish = Mth.lerp(partial, e.oSquish, e.squish);
    }

    @Override
    protected void scale(AnimState s, PoseStack poseStack) {
        float size = s.size * MODEL_SCALE;
        float ss = s.squish / (s.size * 0.5F + 1.0F);
        float w = 1.0F / (ss + 1.0F);
        poseStack.scale(w * size, 1.0F / w * size, w * size);
    }

    @Override
    protected float getShadowRadius(AnimState s) {
        return s.size * 0.3F;
    }
}
