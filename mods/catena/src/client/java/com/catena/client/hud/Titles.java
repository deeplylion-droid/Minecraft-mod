package com.catena.client.hud;

import com.catena.Catena;
import com.catena.ModParticles;
import com.catena.ModSounds;
import com.catena.client.ChainPhysics;
import com.catena.client.ClientGame;
import com.catena.client.Faces;
import com.catena.client.Sounds;
import com.catena.client.fx.Shake;
import com.catena.client.render.Anims;
import com.catena.client.rope.ChainRopes;
import com.catena.guide.Route;
import com.catena.mishap.Mishap;
import com.catena.net.Fx;
import com.catena.net.Net;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** The big moments: titles with their icon, the news about the other couples, who wins; and what each packet sets off. */
public final class Titles {
    private Titles() {
    }

    private record Title(Component text, Component under, Identifier icon, int iconSize, int colour, int ticks, long at) {
    }

    /** A strip at the top: another couple has got somewhere. */
    private record News(Component text, int step, int rgb, long at) {
    }

    private record Winner(int couple, Component text, Component under, long at) {
    }

    private static final int WIN_TICKS = 190;

    private static @Nullable Title title;
    private static @Nullable News news;
    private static @Nullable Winner winner;

    public static void reset() {
        title = null;
        news = null;
        winner = null;
    }

    private static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    private static Identifier icon(String name) {
        return Catena.id("textures/gui/icone/" + name + ".png");
    }

    static void show(Component text, Component under, String icon, int colour, int ticks) {
        title = new Title(text, under, icon(icon), 16, colour, ticks, now());
    }

    private static void line(String key, Object... args) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            p.sendOverlayMessage(Component.translatable(key, args));
        }
    }

    private static @Nullable Entity entity(int id) {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? null : level.getEntity(id);
    }

    // ------------------------------------------------------------------ what happens

    public static void event(Net.Event e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) {
            return;
        }
        switch (e.kind()) {
            case Fx.START -> {
                DrawHud.reset();
                FinalHud.hide();
                reset();
                Net.Team t = ClientGame.mine();
                Component under;
                if (t == null) {
                    under = Component.translatable("catena.title.start.watch");
                } else {
                    String others = String.join(", ", t.people().stream().filter(p -> !p.id().equals(me.getUUID())).map(Net.Person::name).toList());
                    under = Component.translatable("catena.title.start.sub", others, Math.round(ClientGame.chains().length()));
                }
                show(Component.translatable("catena.title.start"), under, "catena", 0xFFE8E2D4, 100);
                Sounds.ui(ModSounds.START, 1.0F, 1.0F);
                Shake.start(0.8F, 12);
            }
            case Fx.STOPPED -> {
                DrawHud.reset();
                Roulette.reset();
                FinalHud.hide();
                reset();
                if (e.a() == 1) {
                    show(Component.translatable("catena.title.stopped"), Component.empty(), "ferma", 0xFFC8C8C8, 50);
                    Sounds.ui(ModSounds.FALLEN, 1.0F, 0.8F);
                }
            }
            case Fx.PAUSED -> show(Component.translatable(e.a() == 1 ? "catena.title.paused" : "catena.title.resumed"), Component.empty(),
                    e.a() == 1 ? "pausa" : "avvia", 0xFFFFE080, 40);
            case Fx.PULLED -> line(e.a() == 1 ? "catena.msg.pulled.dimension" : "catena.msg.pulled", e.text());
            case Fx.YANK -> {
                Anims.yank(e.a(), e.b(), now());
                ChainRopes.yank(e.a(), e.b());
                if (e.a() == me.getId()) {
                    Shake.start(0.35F, 6);
                }
                if (e.b() == me.getId()) {
                    ChainPhysics.yanked(e.a());
                }
            }
            case Fx.YANKED -> {
                line(e.a() == 1 ? "catena.msg.yanked.held" : "catena.msg.yanked", e.text());
                Shake.start(e.a() == 1 ? 0.5F : 1.0F, 9);
            }
            case Fx.YANK_WAIT -> MateHud.wait(e.a());
            case Fx.HOLDS -> line("catena.msg.holds", e.text());
            case Fx.NOTHING_TO_PULL -> line("catena.msg.nobody");
            case Fx.TRIPPED -> {
                line("catena.msg.tripped", e.text());
                Shake.start(1.1F, 12);
            }
            case Fx.SPIN -> Roulette.spin(e.a(), e.b());
            case Fx.MISHAP -> mishap(me, Mishap.byOrdinal(e.a()), e.text());
            case Fx.MISHAP_OVER -> {
                Roulette.reset();
                Mishap m = Mishap.byOrdinal(e.a());
                if (m != null) {
                    title = new Title(Component.translatable("catena.mishap.over"), Component.translatable("catena.mishap." + m.id + ".over"),
                            RaceHud.mishap("fine"), 32, 0xFF9CE08A, 60, now());
                    Sounds.ui(m == Mishap.DIVORCE ? ModSounds.TOGETHER : ModSounds.MISHAP_OVER, 1.0F, 0.9F);
                }
            }
            case Fx.ZAP -> {
                ChainRopes.zap(e.a(), e.b(), now());
                if (e.a() == me.getId() || e.b() == me.getId()) {
                    ScreenFx.zap();
                    Shake.start(1.2F, 10);
                }
            }
            case Fx.DONE -> done(me, e.a(), e.b() == 1);
            case Fx.RIVALS -> {
                news = new News(Component.translatable("catena.news", e.text()), e.b(), ClientGame.rgb(e.a()), now());
                Sounds.ui(ModSounds.RIVALS, 1.0F, 0.8F);
            }
            case Fx.END_OPEN -> {
                Net.Team t = ClientGame.team(e.a());
                show(Component.translatable("catena.title.end_open"), Component.translatable("catena.title.end_open.sub", e.text()), "drago",
                        t == null ? 0xFFB46CFF : 0xFF000000 | ClientGame.rgb(t.id()), 90);
                Sounds.ui(ModSounds.STAGE, 1.0F, 1.0F);
            }
            case Fx.VICTORY -> {
                winner = new Winner(e.a(), Component.translatable("catena.title.won"),
                        Component.translatable("catena.title.won.sub", e.text(), RaceHud.clock(e.b() * 20L)), now());
                title = null;
                news = null;
                FinalHud.show(WIN_TICKS - 4);
                Sounds.ui(ModSounds.VICTORY, 1.0F, 1.0F);
            }
            case Fx.FREE -> {
                if (entity(e.a()) instanceof Player p) {
                    ChainRopes.shatter(p);
                    for (int i = 0; i < 16; i++) {
                        mc.level.addParticle(ModParticles.LINK, p.getX(), p.getY() + 0.9, p.getZ(), (Math.random() - 0.5) * 0.4, 0.2 + Math.random() * 0.25,
                                (Math.random() - 0.5) * 0.4);
                    }
                }
            }
            case Fx.SPLAT -> {
                ScreenFx.splat();
                Shake.start(0.6F, 7);
                if (!e.text().isEmpty()) {
                    line("catena.msg.splat", e.text());
                }
            }
            case Fx.LATE -> show(Component.translatable("catena.title.late"), e.a() == 0 ? Component.translatable("catena.title.late.watch")
                    : Component.translatable("catena.title.late.play", e.text()), "attesa", 0xFFFFE080, 90);
            default -> {
            }
        }
    }

    private static void mishap(LocalPlayer me, @Nullable Mishap m, String mine) {
        if (m == null) {
            return;
        }
        String key = "catena.mishap." + m.id + ".sub";
        Component under;
        boolean himself = mine.equals(me.getGameProfile().name());
        under = switch (m) {
            case SWAP -> mine.isEmpty() ? Component.translatable(key + ".none") : Component.translatable(key, mine);
            case BALL, NEED -> mine.isEmpty() ? Component.translatable(key + ".none") : himself ? Component.translatable(key + ".you") : Component.translatable(key, mine);
            default -> Component.translatable(key);
        };
        title = new Title(Component.translatable("catena.mishap." + m.id), under, RaceHud.mishap(m.id), 32, 0xFF000000 | m.color, m == Mishap.NEED ? 80 : 90, now());
        SoundEvent s = switch (m) {
            case SHORT -> ModSounds.SHORT;
            case SWAP -> ModSounds.SWAP;
            case PILE -> ModSounds.PILE;
            case DIVORCE -> ModSounds.DIVORCE;
            case BALL -> ModSounds.BALL;
            case NEED -> ModSounds.BELLY;
            case SHOCK -> ModSounds.SHOCK;
            case RUBBER -> ModSounds.RUBBER;
        };
        Sounds.ui(s, 1.0F, 1.0F);
        if (m == Mishap.DIVORCE) {
            for (Player p : me.level().players()) {
                ChainRopes.shatter(p);
            }
        }
    }

    private static void done(LocalPlayer me, int id, boolean trousers) {
        if (!(entity(id) instanceof Player p)) {
            return;
        }
        for (int i = 0; i < 14; i++) {
            p.level().addParticle(ModParticles.STINK, p.getX() + (Math.random() - 0.5) * 0.7, p.getY() + 0.3 + Math.random() * 0.5, p.getZ() + (Math.random() - 0.5) * 0.7,
                    (Math.random() - 0.5) * 0.04, 0.02 + Math.random() * 0.03, (Math.random() - 0.5) * 0.04);
        }
        String name = p.getGameProfile().name();
        if (p == me) {
            line(trousers ? "catena.msg.done.trousers.you" : "catena.msg.done.you");
        } else {
            line(trousers ? "catena.msg.done.trousers" : "catena.msg.done", name);
        }
    }

    // ------------------------------------------------------------------ drawing

    static void tick() {
        long now = now();
        if (title != null && now - title.at > title.ticks) {
            title = null;
        }
        if (news != null && now - news.at > 90) {
            news = null;
        }
        if (winner != null && now - winner.at > WIN_TICKS) {
            winner = null;
        }
    }

    static void draw(GuiGraphicsExtractor g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float now = now() + partial;
        Font font = mc.font;
        if (news != null) {
            news(g, font, now - news.at);
        }
        if (winner != null) {
            winner(g, font, now - winner.at);
        } else if (title != null) {
            title(g, font, now - title.at);
        }
    }

    private static void title(GuiGraphicsExtractor g, Font font, float age) {
        Title t = title;
        float in = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float out = Mth.clamp((t.ticks - age) / 10.0F, 0.0F, 1.0F);
        float k = Math.min(in, out);
        if (k < 0.03F) {
            return;
        }
        int mid = g.guiWidth() / 2;
        float y = g.guiHeight() * 0.27F;
        float pop = 1.0F + (1.0F - in) * 0.5F;
        float size = (t.iconSize == 32 ? 44.0F : 36.0F) * pop;
        g.pose().pushMatrix();
        g.pose().translate(mid - size / 2.0F, y - 46.0F - (size - 40.0F) / 2.0F);
        g.pose().scale(size / t.iconSize, size / t.iconSize);
        g.blit(RenderPipelines.GUI_TEXTURED, t.icon, 0, 0, 0.0F, 0.0F, t.iconSize, t.iconSize, t.iconSize, t.iconSize, t.iconSize, t.iconSize, ARGB.white(k));
        g.pose().popMatrix();
        float scale = Text.fit(font, t.text, g.guiWidth() - 30.0F, 2.6F) * pop;
        Text.centered(g, font, t.text, mid, y, scale, ARGB.color((int) (255 * k), t.colour));
        if (!t.under.getString().isEmpty()) {
            Text.centered(g, font, t.under, mid, y + 9.0F * scale + 4.0F, Text.fit(font, t.under, g.guiWidth() - 20.0F, 1.25F), ARGB.color((int) (255 * k), 0xFFFFFF));
        }
    }

    private static void news(GuiGraphicsExtractor g, Font font, float age) {
        News n = news;
        float k = Math.min(Mth.clamp(age / 6.0F, 0.0F, 1.0F), Mth.clamp((90.0F - age) / 8.0F, 0.0F, 1.0F));
        int w = font.width(n.text) + 34;
        float x = g.guiWidth() / 2.0F - w / 2.0F;
        float y = -24.0F + 80.0F * k * (2.0F - k);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.fill(0, 0, w, 20, 0xD0141418);
        g.outline(0, 0, w, 20, 0xFF000000 | n.rgb);
        g.text(font, n.text, 6, 6, 0xFF000000 | n.rgb);
        Route route = Route.DRAGON;
        g.item(RaceHud.step(route.step(Math.min(n.step, route.size() - 1))), w - 22, 2);
        g.pose().popMatrix();
    }

    private static void winner(GuiGraphicsExtractor g, Font font, float age) {
        Winner won = winner;
        float in = Mth.clamp(age / 8.0F, 0.0F, 1.0F);
        float k = Math.min(in, Mth.clamp((WIN_TICKS - age) / 12.0F, 0.0F, 1.0F));
        if (k < 0.03F) {
            return;
        }
        Net.Team t = ClientGame.team(won.couple);
        List<UUID> ids = t == null ? List.of() : t.people().stream().map(Net.Person::id).toList();
        int mid = g.guiWidth() / 2;
        int size = 44;
        int n = Math.max(1, ids.size());
        int fy = Math.round(g.guiHeight() * 0.16F - Mth.abs(Mth.sin(age * 0.14F)) * 5.0F + 18.0F);
        int x = mid - (n * (size + 14) - 14) / 2;
        int rgb = ClientGame.rgb(won.couple);
        for (UUID id : ids) {
            g.fill(x - 3, fy - 3, x + size + 3, fy + size + 3, ARGB.color((int) (255 * k), rgb));
            Faces.draw(g, id, x, fy, size, ARGB.white(k));
            Faces.icon(g, "corona", x + size / 2.0F - 15.0F, fy - 25.0F, 30.0F, ARGB.white(k));
            x += size + 14;
        }
        float scale = Text.fit(font, won.text, g.guiWidth() - 30.0F, 3.0F) * (1.0F + (1.0F - in) * 0.6F);
        Text.centered(g, font, won.text, mid, fy + size + 9.0F, scale, ARGB.color((int) (255 * k), 0xFFD24A));
        Text.centered(g, font, won.under, mid, fy + size + 14.0F + 9.0F * scale, Text.fit(font, won.under, g.guiWidth() - 20.0F, 1.25F),
                ARGB.color((int) (255 * k), 0xFFFFFF));
    }

    static String upper(String s) {
        return s.toUpperCase(Locale.ROOT);
    }
}
