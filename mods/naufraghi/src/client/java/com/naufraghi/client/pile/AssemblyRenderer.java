package com.naufraghi.client.pile;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.entity.Assembly;
import com.naufraghi.pile.PileRecipe;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The pieces of a pile flying together: they rise from where they lay in a ring, spin faster and
 * faster in a narrowing spiral and meet in the middle, where the result pops out (server side).
 */
public class AssemblyRenderer extends EntityRenderer<Assembly, AssemblyRenderer.State> {
    private final ItemModelResolver items;

    public static class State extends EntityRenderState {
        public final List<ItemStackRenderState> pieces = new ArrayList<>();
        public float t;
        public float age;
    }

    public AssemblyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.3F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Assembly a, State s, float partial) {
        super.extractRenderState(a, s, partial);
        s.t = a.progress(partial);
        s.age = a.tickCount + partial;
        PileRecipe r = a.recipe();
        int n = 0;
        for (PileRecipe.Part part : r.parts()) {
            for (int i = 0; i < part.count() && n < 12; i++) {
                ItemStackRenderState st;
                if (n < s.pieces.size()) {
                    st = s.pieces.get(n);
                } else {
                    st = new ItemStackRenderState();
                    s.pieces.add(st);
                }
                this.items.updateForNonLiving(st, new ItemStack(part.items().getFirst()), ItemDisplayContext.GROUND, a);
                n++;
            }
        }
        while (s.pieces.size() > n) {
            s.pieces.removeLast();
        }
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int n = s.pieces.size();
        float t = s.t;
        // rise (0..0.3), spiral in (0.3..0.85), meet and shrink (0.85..1)
        float radius = t < 0.3F ? 0.75F : t < 0.85F ? Mth.lerp((t - 0.3F) / 0.55F, 0.75F, 0.12F) : Mth.lerp((t - 0.85F) / 0.15F, 0.12F, 0.0F);
        float height = t < 0.3F ? Mth.lerp(t / 0.3F, 0.15F, 0.7F) : 0.7F + 0.25F * Mth.sin((t - 0.3F) * 4.0F);
        float spin = s.age * (6.0F + 30.0F * t * t);
        float scale = t < 0.85F ? 0.9F : Mth.lerp((t - 0.85F) / 0.15F, 0.9F, 0.2F);
        for (int i = 0; i < n; i++) {
            float a = (float) (i * Math.PI * 2.0 / n) + spin * Mth.DEG_TO_RAD;
            poseStack.pushPose();
            poseStack.translate(Mth.cos(a) * radius, height + 0.08F * Mth.sin(s.age * 0.4F + i), Mth.sin(a) * radius);
            poseStack.rotateDegrees(Axis.YP, s.age * 25.0F + i * 40.0F);
            poseStack.scale(scale, scale, scale);
            s.pieces.get(i).submit(poseStack, collector, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
            poseStack.popPose();
        }
        super.submit(s, poseStack, collector, camera);
    }
}
