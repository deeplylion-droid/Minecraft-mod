package com.catena.client.hud;

import com.catena.client.ChainPhysics;
import com.catena.client.ClientGame;
import com.catena.client.Faces;
import com.catena.data.ModData;
import com.catena.data.PlayerState;
import com.catena.mishap.Mishap;
import com.catena.net.Net;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** What to do right now, over the hotbar: hold on, climb, go behind a bush, turn round. */
public final class HintHud {
    private HintHud() {
    }

    private static int hangTicks;
    private static int holdTicks;

    static void tick() {
        hangTicks = ChainPhysics.hanging ? Math.min(40, hangTicks + 2) : Math.max(0, hangTicks - 1);
        holdTicks = ChainPhysics.holding ? Math.min(40, holdTicks + 2) : Math.max(0, holdTicks - 1);
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !ClientGame.running() || !mc.player.isAlive()) {
            return;
        }
        Font font = mc.font;
        int mid = g.guiWidth() / 2;
        int y = g.guiHeight() - 88;
        if (ClientGame.mishap() == Mishap.NEED && need(g, mc, font, mid, y, partial)) {
            return;
        }
        if (hangTicks > 8) {
            hint(g, font, Component.translatable("catena.hint.hang", mc.options.keyJump.getTranslatedKeyMessage()), mid, y, 0xFFE080, Math.min(1.0F, (hangTicks - 8) / 8.0F));
        } else if (holdTicks > 8) {
            hint(g, font, Component.translatable("catena.hint.hold", mc.options.keyShift.getTranslatedKeyMessage()), mid, y, 0xFFE080, Math.min(1.0F, (holdTicks - 8) / 8.0F));
        }
    }

    private static void hint(GuiGraphicsExtractor g, Font font, Component c, int mid, int y, int rgb, float k) {
        float s = Text.fit(font, c, g.guiWidth() - 24.0F, 1.0F);
        int w = Math.round(font.width(c) * s);
        g.fill(mid - w / 2 - 5, y - 4, mid + w / 2 + 5, y + 12, ARGB.color((int) (150 * k), 0x101014));
        Text.centered(g, font, c, mid, y, s, ARGB.color((int) (255 * k), rgb));
    }

    /** The need: yours (with its bar) or the other's (turn round!). */
    private static boolean need(GuiGraphicsExtractor g, Minecraft mc, Font font, int mid, int y, float partial) {
        PlayerState mine = ModData.state(mc.player);
        long now = mc.level.getGameTime();
        if (mine.need() > 0) {
            float done = Mth.clamp((mine.need() - 1) / 100.0F, 0.0F, 1.0F);
            boolean down = mc.player.isShiftKeyDown();
            boolean blink = (now / 4 & 1) == 0;
            Component c = mine.watched() ? Component.translatable("catena.need.watched")
                    : Component.translatable(down ? "catena.need.going" : "catena.need.you", mc.options.keyShift.getTranslatedKeyMessage());
            int rgb = mine.watched() ? blink ? 0xFF5040 : 0xFFC0B8 : down ? 0x9CE08A : 0xFFD24A;
            hint(g, font, c, mid, y, rgb, 1.0F);
            int w = 110;
            g.fill(mid - w / 2 - 1, y + 14, mid + w / 2 + 1, y + 21, 0xD0000000);
            g.fill(mid - w / 2, y + 15, mid - w / 2 + Math.round(w * done), y + 20, mine.watched() ? 0xFF802820 : 0xFF9A6A34);
            g.blit(RenderPipelines.GUI_TEXTURED, RaceHud.mishap("bisogno"), mid - w / 2 - 20, y + 9, 0.0F, 0.0F, 16, 16, 32, 32, 32, 32);
            return true;
        }
        Net.Team t = ClientGame.mine();
        if (t == null) {
            return false;
        }
        for (Net.Person p : t.people()) {
            UUID id = p.id();
            Player other = mc.level.getPlayerByUUID(id);
            if (other == null || other == mc.player) {
                continue;
            }
            PlayerState s = ModData.state(other);
            if (s.need() > 0) {
                boolean blink = (now / 4 & 1) == 0;
                Component c = Component.translatable(s.watched() ? "catena.need.look" : "catena.need.other", p.name());
                hint(g, font, c, mid, y, s.watched() ? blink ? 0xFF5040 : 0xFFC0B8 : 0xFFD24A, 1.0F);
                Faces.draw(g, id, mid - 8, y - 22, 16, -1);
                return true;
            }
        }
        return false;
    }
}
