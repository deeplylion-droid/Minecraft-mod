package com.dolci.client.render;

import com.dolci.npc.Customer;
import com.dolci.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

/** The thief runs with the cash register held up over his head. */
public class CarryLayer extends RenderLayer<Customer, CustomerModel> {
    private final BlockRenderDispatcher blocks;

    public CarryLayer(RenderLayerParent<Customer, CustomerModel> parent, BlockRenderDispatcher blocks) {
        super(parent);
        this.blocks = blocks;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, Customer customer, float limbSwing, float limbSwingAmount,
            float partial, float ageInTicks, float headYaw, float headPitch) {
        if (!customer.carrying()) {
            return;
        }
        pose.pushPose();
        // above the head (model space: y goes down), then upright
        pose.translate(0.0, -0.66 + Math.sin((customer.tickCount + partial) * 0.9) * 0.02, -0.05);
        pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
        pose.scale(0.7F, 0.7F, 0.7F);
        pose.translate(-0.5, 0.0, -0.5);
        BlockState state = ModBlocks.CASH_REGISTER.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
    }
}
