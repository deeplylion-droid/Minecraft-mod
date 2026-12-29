package com.catena.client.hud;

import com.catena.Catena;
import com.catena.client.CatenaClient;
import com.catena.client.ChainPhysics;
import com.catena.client.ClientGame;
import com.catena.client.Faces;
import com.catena.net.Net;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Who is on the other end: face, name, health, how far he is, and a little chain that gets tight. */
public final class MateHud {
    private MateHud() {
    }

    private static final Identifier PANEL = Catena.id("textures/gui/hud/compagno.png");
    private static final Identifier LINK = Catena.id("textures/gui/hud/maglia.png");
    public static final int W = 148;
    public static final int H = 38;

    private static long readyAt;
    private static int waitTicks = 1;

    public static void reset() {
        readyAt = 0L;
    }

    /** The yank is on its way back. */
    public static void wait(int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            readyAt = mc.level.getGameTime() + ticks;
            waitTicks = Math.max(1, ticks);
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) {
            return;
        }
        UUID me = mc.player.getUUID();
        List<UUID> mates = ClientGame.mates(me);
        boolean loose = false;
        if (mates.isEmpty()) {
            // no chain now (divorce, he is away): the panel stays, the chain is broken
            Net.Team t = ClientGame.mine();
            if (t == null || t.winner() || !ClientGame.running()) {
                return;
            }
            mates = new ArrayList<>();
            for (Net.Person p : t.people()) {
                if (!p.id().equals(me)) {
                    mates.add(p.id());
                }
            }
            loose = true;
        }
        int x = g.guiWidth() - W - 3;
        int y = g.guiHeight() - H - 3;
        // a small screen: not over the off hand's slot of the left-handed nor over the hotbar
        float room = g.guiWidth() / 2.0F - 91.0F - 8.0F;
        float scale = Math.min(1.0F, room / W);
        int shown = Math.min(2, mates.size());
        for (int i = 0; i < shown; i++) {
            g.pose().pushMatrix();
            g.pose().translate(g.guiWidth() - 3 - W * scale, y + H * (1.0F - scale) - i * (H + 2) * scale);
            g.pose().scale(scale, scale);
            panel(g, mc, mates.get(i), loose, partial);
            g.pose().popMatrix();
        }
        yank(g, mc, g.guiWidth() - 3 - W * scale, g.guiHeight() - 3 - (shown * (H + 2)) * scale, loose, partial);
    }

    private static void panel(GuiGraphicsExtractor g, Minecraft mc, UUID id, boolean loose, float partial) {
        Font font = mc.font;
        Player p = mc.level.getPlayerByUUID(id);
        Net.Team t = ClientGame.team(id);
        int rgb = t == null ? 0xC0C0C0 : ClientGame.rgb(t.id());
        g.blit(RenderPipelines.GUI_TEXTURED, PANEL, 0, 0, 0.0F, 0.0F, W, H, W, H, W, H);
        Faces.draw(g, id, 7, 9, 20, p == null ? 0xFF707070 : -1);
        Component name = Component.literal(ClientGame.name(id)).withColor(rgb);
        Text.left(g, font, name, 34, 6, Text.fit(font, name, 104.0F, 1.0F), -1);
        // health
        int bx = 34;
        int by = 18;
        int bw = 66;
        g.fill(bx, by, bx + bw, by + 4, 0xFF1A0808);
        double dist = -1.0;
        if (p != null) {
            float k = Mth.clamp(p.getHealth() / Math.max(1.0F, p.getMaxHealth()), 0.0F, 1.0F);
            int colour = k > 0.5F ? 0xFF6FD65A : k > 0.25F ? 0xFFF0B83C : 0xFFF04A3C;
            if (k <= 0.25F && (mc.level.getGameTime() / 5 & 1) == 0) {
                colour = 0xFFFF9080;
            }
            g.fill(bx, by, bx + Math.round(bw * k), by + 4, colour);
            g.fill(bx, by, bx + Math.round(bw * k), by + 1, 0x50FFFFFF);
            dist = mc.player.getPosition(partial).distanceTo(p.getPosition(partial));
        }
        float tight = 0.0F;
        boolean chained = false;
        if (p != null) {
            for (ClientGame.Link l : ClientGame.of(mc.player)) {
                if (l.has(p)) {
                    tight = ChainPhysics.tension(l);
                    chained = true;
                }
            }
        }
        int state = !chained ? 0xFF9A9A9A : tight > 0.9F ? 0xFFFF5A48 : tight > 0.5F ? 0xFFFFC04A : 0xFFE8E8E8;
        String far = dist < 0.0 ? "?" : String.format(Locale.ITALY, dist < 10.0 ? "%.1f m" : "%.0f m", dist);
        Component d = Component.literal(far);
        Text.left(g, font, d, 139.5F - font.width(d) * 0.9F, 16, 0.9F, state);
        chain(g, 34, 25, 106, tight, state, loose || !chained, mc.level.getGameTime() + partial);
    }

    /** The little chain in the groove: it sags, then straightens and turns red; broken when there is none. */
    private static void chain(GuiGraphicsExtractor g, int x, int y, int w, float tight, int colour, boolean broken, float time) {
        int n = 17;
        float sag = 3.2F * (1.0F - tight) * (1.0F - tight * 0.4F);
        for (int i = 0; i < n; i++) {
            float t = (i + 0.5F) / n;
            if (broken && t > 0.42F && t < 0.58F) {
                continue;
            }
            float s = 4.0F * t * (1.0F - t);
            float yy = y + 1.0F + (broken ? 2.0F * Math.min(1.0F, Math.abs(t - 0.5F) < 0.2F ? 1.0F : 0.3F) : s * sag);
            if (tight > 0.9F && !broken) {
                yy += Mth.sin(time * 2.6F + i) * 0.45F;
            }
            g.pose().pushMatrix();
            g.pose().translate(x + t * w - 4.0F, yy - 0.5F);
            g.blit(RenderPipelines.GUI_TEXTURED, LINK, 0, 0, (i & 1) * 8.0F, 0.0F, 8, 8, 8, 8, 16, 8, colour);
            g.pose().popMatrix();
        }
    }

    /** The fist of the yank with its key, filling up again. */
    private static void yank(GuiGraphicsExtractor g, Minecraft mc, float x, float y, boolean loose, float partial) {
        if (loose || mc.gui.screen() != null) {
            return;
        }
        float left = readyAt - mc.level.getGameTime() - partial;
        float k = left <= 0.0F ? 1.0F : 1.0F - left / waitTicks;
        int s = 16;
        g.pose().pushMatrix();
        g.pose().translate(x + 2.0F, y - s - 4.0F);
        Faces.icon(g, "strattone", 0.0F, 0.0F, s, k >= 1.0F ? -1 : 0xFF606060);
        if (k < 1.0F) {
            g.fill(0, s + 1, s, s + 3, 0xC0000000);
            g.fill(0, s + 1, Math.round(s * k), s + 3, 0xFFFFC04A);
        }
        Component key = CatenaClient.YANK.getTranslatedKeyMessage();
        g.text(mc.font, key, s + 3, 5, k >= 1.0F ? 0xFFFFFFFF : 0xFF909090);
        g.pose().popMatrix();
    }
}
