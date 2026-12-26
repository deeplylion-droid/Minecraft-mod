package com.soldi.client.hud;

import com.soldi.ModSounds;
import com.soldi.Soldi;
import com.soldi.client.ClientMatch;
import com.soldi.client.Faces;
import com.soldi.client.Sounds;
import com.soldi.client.fx.Shake;
import com.soldi.economy.Reason;
import com.soldi.net.Fx;
import com.soldi.net.Net;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The big moments in the middle of the screen: a title with its icon, the face of who goes broke with the red
 * stamp slammed on it, the winner with the crown and the money raining down.
 */
public final class Titles {
    private Titles() {
    }

    private static final Identifier STAMP = Soldi.id("textures/gui/timbro_bancarotta.png");
    private static final Random RANDOM = new Random();

    private record Title(Component text, Component under, String icon, int colour, int ticks, long at) {
    }

    /** Somebody went broke: his face and the stamp (you: bigger, on a dark screen). */
    private record Broke(UUID id, Component text, Component under, boolean you, long at) {
    }

    private record Winner(List<UUID> ids, Component text, Component under, long at) {
    }

    private static Title title;
    private static Broke broke;
    private static Winner winner;
    /** Banknotes and coins that fall down the screen: x (0-1), speed, phase, coin or note. */
    private static final List<float[]> FALLING = new ArrayList<>();
    private static long fallUntil;

    public static void reset() {
        title = null;
        broke = null;
        winner = null;
        FALLING.clear();
        fallUntil = 0;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    static void show(Component text, Component under, String icon, int colour, int ticks) {
        title = new Title(text, under, icon, colour, ticks, now());
    }

    private static String[] parts(String text) {
        return text.split("\\|", -1);
    }

    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return new UUID(0L, 0L);
        }
    }

    /** A moment from the server. */
    public static void event(Net.Event e) {
        switch (e.kind()) {
            case Fx.START -> {
                reset();
                show(Component.translatable("soldi.title.start"), e.a() > 0 ? Component.translatable("soldi.title.start.sub", ClientMatch.euros(e.a()))
                        : Component.translatable("soldi.title.start.watch"), "banconota", 0xFF7CFF7A, 100);
                Sounds.ui(ModSounds.MATCH, 1.0F, 1.0F);
            }
            case Fx.STOPPED -> {
                boolean had = winner != null;
                reset();
                RankingHud.hideFinal();
                if (e.a() == 1 || !had) {
                    show(Component.translatable("soldi.title.stopped"), Component.empty(), "ferma", 0xFFC8C8C8, 50);
                }
            }
            case Fx.PAUSED -> {
                show(Component.translatable(e.a() == 1 ? "soldi.title.paused" : "soldi.title.resumed"), Component.empty(), e.a() == 1 ? "pausa" : "avvia",
                        0xFFFFE080, 40);
                Sounds.ui(ModSounds.CLICK, e.a() == 1 ? 0.8F : 1.2F, 1.0F);
            }
            case Fx.OUT -> {
                String[] p = parts(e.text());
                String name = p.length > 1 ? p[1] : "?";
                Component why = e.b() < 0 ? Component.translatable(e.b() == -1 ? "soldi.title.out.away" : "soldi.title.out.director")
                        : Component.translatable("soldi.title.out.why", Component.translatable("soldi.reason." + Reason.byId(e.b()).id));
                Component under = e.a() > 1 ? Component.translatable("soldi.title.out.left", why, e.a()) : why;
                broke = new Broke(uuid(p[0]), Component.translatable("soldi.title.out", name), under, false, now());
                Sounds.ui(ModSounds.STAMP, 1.0F, 1.0F);
                Sounds.ui(ModSounds.BANKRUPT, 1.0F, 0.8F);
            }
            case Fx.YOU_ARE_OUT -> {
                Minecraft mc = Minecraft.getInstance();
                Component why = e.a() < 0 ? Component.translatable("soldi.title.out.director")
                        : Component.translatable("soldi.title.out.why", Component.translatable("soldi.reason." + Reason.byId(e.a()).id));
                broke = new Broke(mc.player == null ? new UUID(0L, 0L) : mc.player.getUUID(), Component.translatable("soldi.title.you_out"), why, true, now());
                Sounds.ui(ModSounds.STAMP, 0.9F, 1.0F);
                Sounds.ui(ModSounds.BANKRUPT, 0.9F, 1.0F);
                Shake.start(1.0F, 14);
            }
            case Fx.VICTORY -> {
                List<UUID> ids = new ArrayList<>();
                for (Net.Entry en : ClientMatch.ranking()) {
                    if (en.winner()) {
                        ids.add(en.id());
                    }
                }
                String many = ids.size() > 1 ? ".many" : "";
                winner = new Winner(ids, Component.translatable("soldi.title.won" + many, e.text().toUpperCase(java.util.Locale.ROOT)),
                        Component.translatable((e.a() == 1 ? "soldi.title.won.dragon" : "soldi.title.won.sub") + many, ClientMatch.euros(e.b())), now());
                broke = null;
                title = null;
                rainOnScreen(260);
                RankingHud.showFinal();
                Sounds.ui(ModSounds.VICTORY, 1.0F, 1.0F);
            }
            case Fx.NOBODY -> {
                RankingHud.showFinal();
                show(Component.translatable("soldi.title.nobody"), Component.empty(), "eliminato", 0xFFFF6050, 120);
            }
            case Fx.TAX_SOON -> {
                show(Component.translatable("soldi.title.tax_soon"), Component.translatable("soldi.title.tax_soon.sub", e.a()), "esattore", 0xFFFFC040, 50);
                Sounds.ui(ModSounds.TAX_SOON, 1.0F, 0.9F);
            }
            case Fx.EVENT -> {
                String[] p = parts(e.text());
                event(e.a(), p[0], p.length > 1 ? p[1] : "");
            }
            case Fx.EVENT_OVER -> {
                String[] p = parts(e.text());
                show(Component.translatable("soldi.title.event_over"), Component.translatable("soldi.title.event_over.sub", p.length > 1 ? p[1] : ""), p[0],
                        0xFFD8D8D8, 45);
                Sounds.ui(ModSounds.PRICES, 1.0F, 0.6F);
            }
            case Fx.ROBIN -> {
                String[] p = parts(e.text());
                show(Component.translatable("soldi.title.robin"), Component.translatable("soldi.title.robin.sub", p[0], ClientMatch.euros(e.a()),
                        p.length > 1 ? p[1] : ""), "robin", 0xFF7CFF7A, 90);
            }
            case Fx.LOTTERY_WON -> {
                String[] p = parts(e.text());
                LotteryHud.stopped();
                show(Component.translatable("soldi.title.lottery", p.length > 1 ? p[1].toUpperCase(java.util.Locale.ROOT) : ""),
                        Component.translatable("soldi.title.lottery.sub", ClientMatch.euros(e.a())), "lotteria", 0xFFFFD850, 70);
                Sounds.ui(ModSounds.LOTTERY_WON, 1.0F, 1.0F);
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null && mc.player.getUUID().equals(uuid(p[0]))) {
                    rainOnScreen(90);
                }
            }
            case Fx.ERROR -> Sounds.ui(ModSounds.ERROR, 1.0F, 0.7F);
            case Fx.CLICK -> Sounds.ui(ModSounds.CLICK, 1.0F, 0.7F);
            default -> {
            }
        }
    }

    /** An event of the remote: {@code kind} is {@link com.soldi.config.EventSpec.Kind}. */
    private static void event(int kind, String icon, String name) {
        Component under = switch (kind) {
            case 0 -> Component.translatable("soldi.title.event.tax");
            case 1 -> {
                Net.MatchState s = ClientMatch.state();
                yield Component.translatable(icon.equals("prezzi_giu") ? "soldi.title.event.down" : icon.equals("prezzi_su") ? "soldi.title.event.up"
                        : "soldi.title.event.sales");
            }
            case 3 -> Component.translatable("soldi.title.event.payday");
            case 4 -> Component.translatable("soldi.title.event.rain");
            default -> Component.empty();
        };
        int colour = switch (icon) {
            case "tassa", "prezzi_giu", "prezzi_su" -> 0xFFFF5A48;
            case "paga", "pioggia", "saldi", "robin" -> 0xFF7CFF7A;
            default -> 0xFFFFD850;
        };
        show(Component.literal(name.toUpperCase(java.util.Locale.ROOT)), under, icon, colour, 80);
        switch (icon) {
            case "prezzi_giu" -> Sounds.ui(ModSounds.CRASH, 1.0F, 0.9F);
            case "prezzi_su", "saldi" -> Sounds.ui(ModSounds.PRICES, 1.0F, 1.0F);
            case "paga" -> {
                Sounds.ui(ModSounds.PAYDAY, 1.0F, 1.0F);
                rainOnScreen(60);
            }
            default -> Sounds.ui(ModSounds.EVENT, 1.0F, 1.0F);
        }
    }

    // ------------------------------------------------------------------ money on the screen

    private static void rainOnScreen(int ticks) {
        fallUntil = Math.max(fallUntil, now() + ticks);
    }

    public static void tick() {
        long now = now();
        if (now < fallUntil && FALLING.size() < 60) {
            for (int i = 0; i < 2; i++) {
                FALLING.add(new float[]{RANDOM.nextFloat(), 0.006F + RANDOM.nextFloat() * 0.007F, RANDOM.nextFloat() * 6.28F, RANDOM.nextInt(3) == 0 ? 1.0F : 0.0F, -0.08F,
                        0.8F + RANDOM.nextFloat() * 0.8F});
            }
        }
        for (float[] f : FALLING) {
            f[4] += f[1];
        }
        FALLING.removeIf(f -> f[4] > 1.1F);
        if (title != null && now - title.at > title.ticks) {
            title = null;
        }
        if (broke != null && now - broke.at > (broke.you ? 110 : 90)) {
            broke = null;
        }
        if (winner != null && now - winner.at > 200) {
            winner = null;
        }
    }

    private static void falling(GuiGraphicsExtractor g, float partial) {
        for (float[] f : FALLING) {
            float t = (f[4] + f[1] * partial) * g.guiHeight();
            float swing = Mth.sin(f[4] * 26.0F + f[2]);
            float x = f[0] * g.guiWidth() + swing * 9.0F;
            float size = 14.0F * f[5];
            g.pose().pushMatrix();
            g.pose().translate(x, t);
            g.pose().rotate(swing * 0.5F);
            Faces.icon(g, f[3] > 0.5F ? "moneta" : "banconota", -size / 2.0F, -size / 2.0F, size, 0xF0FFFFFF);
            g.pose().popMatrix();
        }
    }

    // ------------------------------------------------------------------ drawing

    public static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float now = now() + partial;
        Font font = mc.font;
        if (broke != null && broke.you) {
            float age = now - broke.at;
            float dark = Mth.clamp(age / 6.0F, 0.0F, 1.0F) * Mth.clamp((110.0F - age) / 20.0F, 0.0F, 1.0F);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), ARGB.color((int) (170 * dark), 20, 0, 0));
        }
        falling(g, partial);
        if (winner != null) {
            winner(g, font, now - winner.at);
        } else if (broke != null) {
            broke(g, font, now - broke.at);
        } else if (title != null) {
            title(g, font, now - title.at);
        }
    }

    private static void title(GuiGraphicsExtractor g, Font font, float age) {
        float in = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float out = Mth.clamp((title.ticks - age) / 10.0F, 0.0F, 1.0F);
        float k = Math.min(in, out);
        if (k < 0.03F) {
            return;
        }
        int mid = g.guiWidth() / 2;
        float y = g.guiHeight() * 0.24F;
        float pop = 1.0F + (1.0F - in) * 0.5F;
        float iconSize = 34.0F * pop;
        Faces.icon(g, title.icon, mid - iconSize / 2.0F, y - 40.0F - (iconSize - 34.0F) / 2.0F, iconSize, ARGB.white(k));
        float scale = Math.min(2.6F, (g.guiWidth() - 30) / (float) Math.max(1, font.width(title.text))) * pop;
        text(g, font, title.text, mid, y, scale, ARGB.color((int) (255 * k), title.colour));
        if (!title.under.getString().isEmpty()) {
            float s2 = Math.min(1.25F, (g.guiWidth() - 20) / (float) Math.max(1, font.width(title.under)));
            text(g, font, title.under, mid, y + 9.0F * scale + 4.0F, s2, ARGB.color((int) (255 * k), 0xFFFFFF));
        }
    }

    private static void text(GuiGraphicsExtractor g, Font font, Component c, float x, float y, float scale, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.centeredText(font, c, 0, 0, colour);
        g.pose().popMatrix();
    }

    /** The face, then the stamp that slams on it. */
    private static void broke(GuiGraphicsExtractor g, Font font, float age) {
        int length = broke.you ? 110 : 90;
        float out = Mth.clamp((length - age) / 12.0F, 0.0F, 1.0F);
        float in = Mth.clamp(age / 5.0F, 0.0F, 1.0F);
        float k = Math.min(in, out);
        if (k < 0.03F) {
            return;
        }
        int mid = g.guiWidth() / 2;
        int size = broke.you ? 72 : 48;
        float top = g.guiHeight() * (broke.you ? 0.2F : 0.14F);
        // the slam pushes the face down for a moment
        float hit = age - 7.0F;
        float push = hit >= 0.0F && hit < 6.0F ? 4.0F * (1.0F - hit / 6.0F) : 0.0F;
        int white = ARGB.white(k);
        int fy = Math.round(top + push);
        g.fill(mid - size / 2 - 3, fy - 3, mid + size / 2 + 3, fy + size + 3, ARGB.color((int) (210 * k), 0x14, 0x10, 0x10));
        Faces.draw(g, broke.id, mid - size / 2, fy, size, white);
        if (hit >= -3.0F) {
            float s = Mth.clamp((hit + 3.0F) / 3.0F, 0.0F, 1.0F);
            float big = Mth.lerp(s, 2.6F, 1.0F) * (broke.you ? 0.95F : 0.66F);
            g.pose().pushMatrix();
            g.pose().translate(mid, fy + size * 0.55F);
            g.pose().rotate(-0.2F);
            g.pose().scale(big, big);
            g.blit(RenderPipelines.GUI_TEXTURED, STAMP, -128, -48, 0.0F, 0.0F, 256, 96, 256, 96, 256, 96, ARGB.white(s * k));
            g.pose().popMatrix();
        }
        float ty = fy + size + 12.0F;
        float scale = Math.min(broke.you ? 2.6F : 2.0F, (g.guiWidth() - 30) / (float) Math.max(1, font.width(broke.text)));
        text(g, font, broke.text, mid, ty, scale, ARGB.color((int) (255 * k), 0xFF5040));
        if (!broke.under.getString().isEmpty()) {
            text(g, font, broke.under, mid, ty + 9.0F * scale + 3.0F, 1.1F, ARGB.color((int) (255 * k), 0xFFE0D8));
        }
    }

    private static void winner(GuiGraphicsExtractor g, Font font, float age) {
        float in = Mth.clamp(age / 8.0F, 0.0F, 1.0F);
        float out = Mth.clamp((200.0F - age) / 15.0F, 0.0F, 1.0F);
        float k = Math.min(in, out);
        if (k < 0.03F) {
            return;
        }
        int mid = g.guiWidth() / 2;
        int size = 40;
        int n = Math.max(1, winner.ids.size());
        int fy = Math.round(g.guiHeight() * 0.09F + Mth.abs(Mth.sin(age * 0.14F)) * -4.0F + 14.0F);
        int x = mid - (n * (size + 8) - 8) / 2;
        for (UUID id : winner.ids) {
            g.fill(x - 3, fy - 3, x + size + 3, fy + size + 3, ARGB.color((int) (255 * k), 0xE0, 0xB0, 0x30));
            Faces.draw(g, id, x, fy, size, ARGB.white(k));
            Faces.icon(g, "corona", x + size / 2.0F - 15.0F, fy - 25.0F, 30.0F, ARGB.white(k));
            x += size + 8;
        }
        float scale = Math.min(2.4F, (g.guiWidth() - 30) / (float) Math.max(1, font.width(winner.text))) * (1.0F + (1.0F - in) * 0.6F);
        text(g, font, winner.text, mid, fy + size + 8, scale, ARGB.color((int) (255 * k), 0xFFD850));
        text(g, font, winner.under, mid, fy + size + 12 + 9.0F * scale, 1.2F, ARGB.color((int) (255 * k), 0xFFFFFF));
    }

    /** The winner's banner is on the screen (the ranking goes under it). */
    static boolean winning() {
        return winner != null;
    }
}
