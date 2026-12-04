package com.naufraghi.client.hud;

import com.naufraghi.Naufraghi;
import com.naufraghi.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * The diving mask seen from inside: under water (first person) the dark rim of the goggles frames
 * the view, with drops on the glass for a moment when the head comes out.
 */
public final class MaskHud {
    private MaskHud() {
    }

    /** How much further than bare eyes the mask sees under water. */
    public static final float CLARITY = 1.6F;
    private static final Identifier RIM = Naufraghi.id("textures/gui/mask_view.png");
    private static final Identifier DROPS = Naufraghi.id("textures/gui/mask_drops.png");
    private static float under;
    private static float wet;
    private static int lastTick = -1;

    public static boolean wearing(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.DIVING_MASK);
    }

    public static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !wearing(p) || !mc.options.getCameraType().isFirstPerson()) {
            under = 0.0F;
            wet = 0.0F;
            return;
        }
        boolean in = p.isEyeInFluid(FluidTags.WATER);
        if (p.tickCount != lastTick) {
            lastTick = p.tickCount;
            if (in) {
                under = Math.min(1.0F, under + 0.2F);
                wet = 1.0F;
            } else {
                under = Math.max(0.0F, under - 0.12F);
                wet = Math.max(0.0F, wet - 0.02F);
            }
        }
        int w = g.guiWidth(), h = g.guiHeight();
        if (under > 0.01F) {
            g.blit(RenderPipelines.GUI_TEXTURED, RIM, 0, 0, 0.0F, 0.0F, w, h, 256, 144, 256, 144, ARGB.color((int) (under * 255.0F), 255, 255, 255));
        }
        if (!in && wet > 0.02F) {
            g.blit(RenderPipelines.GUI_TEXTURED, DROPS, 0, 0, 0.0F, 0.0F, w, h, 256, 144, 256, 144, ARGB.color((int) (wet * 200.0F), 255, 255, 255));
        }
    }
}
