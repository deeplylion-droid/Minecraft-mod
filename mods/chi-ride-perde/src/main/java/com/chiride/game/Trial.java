package com.chiride.game;

import com.chiride.ChiRide;
import com.chiride.net.Fx;
import com.chiride.net.Net;
import com.chiride.voice.Voices;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** /risate prova: before recording everybody talks and laughs for a minute, and sees whether the mod hears him. Nobody loses anything. */
public final class Trial {
    private Trial() {
    }

    public static final int SECONDS = 60;

    private static int left;
    private static @Nullable UUID starter;
    private static final Map<UUID, Integer> HEARD = new HashMap<>();
    private static final Map<UUID, Float> LOUDEST = new HashMap<>();

    static void reset() {
        left = 0;
        starter = null;
        HEARD.clear();
        LOUDEST.clear();
    }

    public static boolean on() {
        return left > 0;
    }

    /** Ticks since it began. */
    static int age() {
        return SECONDS * 20 - left;
    }

    static int heard(UUID id) {
        return HEARD.getOrDefault(id, 0);
    }

    public static @Nullable String start(MinecraftServer server, @Nullable ServerPlayer by) {
        MatchData d = MatchData.get(server);
        if (d.running() || d.phase == MatchData.Phase.OPENING) {
            return "C'è una partita in corso: la prova si fa prima (o in pausa: /risate pausa).";
        }
        if (!Voices.present()) {
            return "Simple Voice Chat non c'è sul server: non sento nessuno.";
        }
        if (!Voices.hears()) {
            return "L'orecchio della mod non si è caricato (guarda il log del server).";
        }
        reset();
        left = SECONDS * 20;
        starter = by == null ? null : by.getUUID();
        Voices.forget();
        Fx.all(server, Fx.TRIAL, Fx.NOBODY, SECONDS, 0, "");
        ChiRide.LOG.info("Rehearsal for {} s", SECONDS);
        Match.sync(server, d);
        return null;
    }

    static void tick(MinecraftServer server) {
        for (Voices.Laugh l = Voices.laugh(); l != null; l = Voices.laugh()) {
            ServerPlayer p = server.getPlayerList().getPlayer(l.who());
            if (p != null) {
                HEARD.merge(l.who(), 1, Integer::sum);
                Fx.all(server, Fx.HEARD, l.who(), l.percent(), 0, p.getGameProfile().name());
                ChiRide.LOG.info("Rehearsal: {} laughed ({} %, {})", p.getGameProfile().name(), l.percent(), l.why());
                Match.syncSoon();
            }
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            LOUDEST.merge(p.getUUID(), Voices.level(p.getUUID()), Math::max);
        }
        if (--left <= 0) {
            stop(server, true);
        }
    }

    /** @param say with the results in chat */
    public static void stop(MinecraftServer server, boolean say) {
        if (left <= 0 && !say) {
            return;
        }
        left = 0;
        Fx.all(server, Fx.TRIAL, Fx.NOBODY, 0, 0, "");
        if (say) {
            ServerPlayer to = starter == null ? null : server.getPlayerList().getPlayer(starter);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p.isSpectator()) {
                    continue;
                }
                int n = heard(p.getUUID());
                float loud = LOUDEST.getOrDefault(p.getUUID(), 0.0F);
                String name = p.getGameProfile().name();
                Component text = !Voices.heard(p.getUUID())
                        ? Component.literal(" ✘ " + name + ": non arriva niente dal microfono (è in muto, o su «premi per parlare»?)").withStyle(ChatFormatting.RED)
                        : n > 0 ? Component.literal(" ✔ " + name + ": " + n + (n == 1 ? " risata sentita" : " risate sentite")).withStyle(ChatFormatting.GREEN)
                        : loud < com.chiride.config.Settings.get().loud + 8.0
                        ? Component.literal(" ⚠ " + name + ": la voce arriva troppo piano (" + Math.round(loud) + " su 100): alzate il suo microfono, o abbassate «soglia» nel file").withStyle(ChatFormatting.GOLD)
                        : Component.literal(" ⚠ " + name + ": lo sento parlare, ma nessuna risata. Se ha riso: /risate severita severo " + name).withStyle(ChatFormatting.GOLD);
                if (to != null) {
                    to.sendSystemMessage(text);
                } else {
                    ChiRide.LOG.info("Rehearsal: {}", text.getString());
                }
            }
        }
        Match.sync(server, MatchData.get(server));
    }
}
