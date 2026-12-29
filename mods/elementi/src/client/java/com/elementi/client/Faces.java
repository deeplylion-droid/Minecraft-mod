package com.elementi.client;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

/** The players' faces and the small icons, for the HUD and the screens. */
public final class Faces {
    private Faces() {
    }

    public static void draw(GuiGraphicsExtractor g, UUID id, int x, int y, int size, int colour) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
        PlayerSkin skin = info != null ? info.getSkin() : DefaultPlayerSkin.get(id);
        PlayerFaceExtractor.extractRenderState(g, skin, x, y, size, colour);
    }

    public static Identifier icon(String name) {
        return com.elementi.Elementi.id("textures/gui/icone/" + name + ".png");
    }

    /** One of the 16x16 icons, drawn {@code size} pixels wide. */
    public static void icon(GuiGraphicsExtractor g, String name, float x, float y, float size, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size / 16.0F, size / 16.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, icon(name), 0, 0, 0.0F, 0.0F, 16, 16, 16, 16, 16, 16, colour);
        g.pose().popMatrix();
    }
}
