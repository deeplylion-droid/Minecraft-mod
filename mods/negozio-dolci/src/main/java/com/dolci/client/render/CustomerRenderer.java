package com.dolci.client.render;

import com.dolci.client.FaceLayer;
import com.dolci.npc.Customer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A customer: a villager with their profession, their accessories, and the poses of their role. */
public class CustomerRenderer extends MobRenderer<Customer, CustomerModel> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/villager/villager.png");

    public CustomerRenderer(EntityRendererProvider.Context context) {
        super(context, new CustomerModel(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new VillagerProfessionLayer<>(this, context.getResourceManager(), "villager"));
        addLayer(new LooksLayer(this, context.getResourceManager()));
        addLayer(new CrossedArmsItemLayer<>(this, context.getItemInHandRenderer()));
        addLayer(new CarryLayer(this, context.getBlockRenderDispatcher()));
        addLayer(new FaceLayer<>(this, VillagerModel::getHead, true));
    }

    @Override
    public ResourceLocation getTextureLocation(Customer customer) {
        return TEXTURE;
    }

    @Override
    protected void scale(Customer customer, PoseStack pose, float partial) {
        pose.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    protected void setupRotations(Customer customer, PoseStack pose, float bob, float bodyYaw, float partial) {
        super.setupRotations(customer, pose, bob, bodyYaw, partial);
        float t = customer.stateAge(partial);
        float lying = switch (customer.state()) {
            case FAINTED -> Mth.clamp(t / 7.0F, 0.0F, 1.0F);
            case WAKE -> 1.0F - Mth.clamp(t / 12.0F, 0.0F, 1.0F);
            default -> 0.0F;
        };
        if (lying > 0) {
            // falls on the back, with a little bounce at the end
            float ease = lying * lying * (3 - 2 * lying);
            pose.translate(0.0, 0.25 * ease, 0.0);
            pose.mulPose(Axis.XP.rotationDegrees(-90.0F * ease));
        }
        if (customer.isSickLook() && customer.state() != Customer.State.FAINTED) {
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin((customer.tickCount + partial) * 0.4F) * 4.0F));
        }
    }

    @Override
    protected boolean shouldShowName(Customer customer) {
        return super.shouldShowName(customer) && customer.state() != Customer.State.FAINTED;
    }
}
