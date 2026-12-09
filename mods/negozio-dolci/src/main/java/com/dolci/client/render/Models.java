package com.dolci.client.render;

import com.dolci.DolciMod;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.model.data.ModelData;

/** Extra block-style models drawn by the renderers (moving parts), registered with the model manager. */
public final class Models {
    public static final ResourceLocation REGISTER_DRAWER = DolciMod.id("block/cash_register_drawer");
    public static final ResourceLocation MACHINE_SPINNER = DolciMod.id("block/cotton_candy_machine_spinner");
    public static final ResourceLocation MACHINE_FLOSS = DolciMod.id("block/cotton_candy_floss");
    public static final ResourceLocation STALL_COUNTER = DolciMod.id("block/stall_counter");
    public static final ResourceLocation STALL_POLES = DolciMod.id("block/stall_poles");
    public static final ResourceLocation STALL_AWNING = DolciMod.id("block/stall_awning");
    public static final ResourceLocation STALL_SIGN = DolciMod.id("block/stall_sign");
    public static final List<ResourceLocation> ALL = List.of(REGISTER_DRAWER, MACHINE_SPINNER, MACHINE_FLOSS, STALL_COUNTER, STALL_POLES,
            STALL_AWNING, STALL_SIGN);

    private Models() {
    }

    public static void render(ResourceLocation id, PoseStack pose, MultiBufferSource buffers, int light) {
        render(id, pose, buffers, light, Sheets.cutoutBlockSheet());
    }

    public static void render(ResourceLocation id, PoseStack pose, MultiBufferSource buffers, int light, RenderType type) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(type), null, model,
                1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
    }
}
