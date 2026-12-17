package com.tsunami.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsunami.Tsunami;
import com.tsunami.element.Element;
import com.tsunami.entity.Animated;
import com.tsunami.entity.Elemental;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

/**
 * A creature of the tsunamis: its Blockbench model in up to three passes (the opaque parts, the glow,
 * then the translucent "gel" parts over it, so a core glowing inside the gel shows through), all playing
 * the same pose. The death is the model's own
 * {@code death} animation, so the body is not flipped on its side like a vanilla mob.
 */
public class CreatureRenderer<T extends Mob & Animated> extends MobRenderer<T, AnimState, AnimModel> {
    protected final Identifier texture;
    protected final Identifier glowTexture;
    protected final AnimModel gel;
    protected final AnimModel glow;
    protected final AnimModel.Spec spec;

    public CreatureRenderer(EntityRendererProvider.Context context, AnimModel.Spec spec, float shadow) {
        super(context, AnimModel.load(context.getResourceManager(), spec, AnimModel.Pass.OPAQUE), shadow);
        this.spec = spec;
        this.texture = Tsunami.id("textures/entity/" + spec.name() + ".png");
        Identifier glowId = Tsunami.id("textures/entity/" + spec.name() + "_glow.png");
        this.glowTexture = context.getResourceManager().getResource(glowId).isPresent() ? glowId : null;
        AnimModel g = AnimModel.load(context.getResourceManager(), spec, AnimModel.Pass.GEL);
        this.gel = g.hasGel() ? g : null;
        this.glow = this.glowTexture != null ? AnimModel.load(context.getResourceManager(), spec, AnimModel.Pass.ALL) : null;
        if (this.gel != null) {
            this.addLayer(new RenderLayer<>(this) {
                @Override
                public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AnimState s, float yRot, float xRot) {
                    if (s.isInvisible || Golden.statue(s)) {
                        return;
                    }
                    collector.order(2).submitModel(CreatureRenderer.this.gel, s, poseStack, RenderTypes.entityTranslucent(CreatureRenderer.this.texture),
                            light, LivingEntityRenderer.getOverlayCoords(s, 0.0F), -1, null, s.outlineColor);
                }
            });
        }
        if (this.glow != null) {
            this.addLayer(new RenderLayer<>(this) {
                @Override
                public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AnimState s, float yRot, float xRot) {
                    if (s.isInvisible || Golden.statue(s)) {
                        return;
                    }
                    collector.order(1).submitModel(CreatureRenderer.this.glow, s, poseStack, RenderTypes.eyes(CreatureRenderer.this.glowTexture),
                            light, OverlayTexture.NO_OVERLAY, -1, null, s.outlineColor);
                }
            });
        }
    }

    @Override
    public Identifier getTextureLocation(AnimState s) {
        return this.texture;
    }

    @Override
    public AnimState createRenderState() {
        return new AnimState();
    }

    @Override
    protected float getFlipDegrees() {
        // the death animation lays the body down by itself
        return 0.0F;
    }

    @Override
    public void extractRenderState(T e, AnimState s, float partial) {
        super.extractRenderState(e, s, partial);
        Element el = e instanceof Elemental x ? x.element() : null;
        s.element = el == null ? Element.ACQUA : el;
        s.action = e.action();
        s.actionTicks = e.actionTime(partial);
        s.dying = e.deathTime > 0 ? e.deathTime + partial : -1.0F;
        // a short red flash when it dies, not for the whole death
        s.hasRedOverlay = e.hurtTime > 0 || e.deathTime > 0 && e.deathTime < 4;
        s.forced = null;
        s.height = e.getBbHeight();
    }

    @Override
    protected AABB getBoundingBoxForCulling(T e, float partial) {
        // arms, tails and wisps reach out of the hitbox
        return e.getBoundingBox().inflate(e.getBbWidth() * 0.8, e.getBbHeight() * 0.25, e.getBbWidth() * 0.8);
    }
}
