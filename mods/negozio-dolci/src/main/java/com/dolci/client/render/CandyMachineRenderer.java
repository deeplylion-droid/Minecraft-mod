package com.dolci.client.render;

import com.dolci.client.sound.MachineSound;
import com.dolci.deco.CandyMachineBlock;
import com.dolci.deco.CandyMachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;

/** The spinning head of the cotton candy machine and the pink cloud growing in the bowl. */
public class CandyMachineRenderer implements BlockEntityRenderer<CandyMachineBlockEntity> {
    public CandyMachineRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(CandyMachineBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        boolean running = be.getBlockState().getValue(CandyMachineBlock.RUNNING);
        if (running) {
            MachineSound.ensure(be.getBlockPos());
        }
        float time = be.getLevel().getGameTime() + partial;
        // spinO keeps the time of the last frame: the bowl speeds up and slows down smoothly
        float dt = Mth.clamp(time - be.spinO, 0.0F, 5.0F);
        be.spinO = time;
        float target = running ? 47.0F : 0.0F;
        be.speed += (target - be.speed) * (1.0F - (float) Math.exp(-dt * 0.06F));
        if (!running && be.speed < 0.05F) {
            be.speed = 0.0F;
        }
        be.spin = (be.spin + be.speed * dt) % 360.0F;
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(be.spin));
        if (be.speed > 1.0F) {
            float shake = 0.004F * be.speed / 47.0F;
            pose.translate(Mth.sin(time * 3.1F) * shake, 0.0, Mth.cos(time * 2.7F) * shake);
        }
        pose.translate(-0.5, 0.0, -0.5);
        Models.render(Models.MACHINE_SPINNER, pose, buffers, light);
        pose.popPose();
        float g = running ? be.growth(partial) : 0.0F;
        if (g > 0.02F) {
            pose.pushPose();
            pose.translate(0.5, 11.0 / 16.0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(time * 9.0F));
            float wob = 1.0F + 0.04F * Mth.sin(time * 0.7F);
            float s = (0.25F + 0.75F * g) * wob;
            pose.scale(s, s * (0.8F + 0.2F * g), s);
            pose.translate(-0.5, 0.0, -0.5);
            Models.render(Models.MACHINE_FLOSS, pose, buffers, light);
            pose.popPose();
        }
    }
}
