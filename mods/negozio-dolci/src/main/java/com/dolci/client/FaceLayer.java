package com.dolci.client;

import com.dolci.DolciMod;
import com.dolci.npc.Customer;
import com.dolci.sweet.Effects;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * The face of a sweet: red and sweaty with the chili, green with the expired puff, blushing with heart eyes
 * with the chocolate heart. The head is drawn again with a see-through face over the skin.
 */
public class FaceLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private final Function<M, ModelPart> head;
    private final String prefix;

    public FaceLayer(RenderLayerParent<T, M> parent, Function<M, ModelPart> head, boolean villager) {
        super(parent);
        this.head = head;
        this.prefix = villager ? "villager_" : "player_";
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount, float partial,
            float ageInTicks, float headYaw, float headPitch) {
        if (entity.isInvisible()) {
            return;
        }
        if (entity instanceof Customer customer && customer.isSickLook()) {
            // the sick customer of the plot twist: green until they get up again
            float wobble = 0.85F + 0.15F * Mth.sin((entity.tickCount + partial) * 0.3F);
            draw(pose, buffers, light, "sick", wobble);
            return;
        }
        Effects.Active a = Effects.get(entity);
        if (a == null) {
            return;
        }
        String kind = switch (a.sweet()) {
            case FIRE -> "fire";
            case EXPIRED -> "sick";
            case LOVE -> "love";
            default -> null;
        };
        if (kind == null) {
            return;
        }
        float age = ClientEffects.age(entity, a, partial);
        float alpha = Mth.clamp(Math.min(age / 10.0F, (a.duration() - age) / 10.0F), 0.0F, 1.0F);
        if (kind.equals("fire")) {
            alpha *= 0.75F + 0.25F * Mth.sin(age * 0.8F);
        }
        if (alpha <= 0.01F) {
            return;
        }
        draw(pose, buffers, light, kind, alpha);
    }

    private void draw(PoseStack pose, MultiBufferSource buffers, int light, String kind, float alpha) {
        ResourceLocation tex = DolciMod.id("textures/entity/face/" + prefix + kind + ".png");
        head.apply(getParentModel()).render(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY,
                1.0F, 1.0F, 1.0F, alpha);
    }
}
