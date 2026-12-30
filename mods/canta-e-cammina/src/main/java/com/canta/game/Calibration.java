package com.canta.game;

import com.canta.Canta;
import com.canta.config.Settings;
import com.canta.net.Fx;
import com.canta.voice.Microphone;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** /canta soglia: a few seconds of silence, a few of song, and the level in between goes into the file. */
public final class Calibration {
    private Calibration() {
    }

    private static final int QUIET = 70;
    private static final int SING = 170;

    private static @Nullable UUID who;
    private static @Nullable UUID asked;
    private static int age;
    private static final List<Integer> NOISE = new ArrayList<>();
    private static final List<Integer> SONG = new ArrayList<>();

    /** Whom it is listening to now (null = nobody). */
    public static @Nullable UUID who() {
        return who;
    }

    static void reset() {
        who = null;
    }

    public static @Nullable String start(MinecraftServer server, @Nullable ServerPlayer by, ServerPlayer singer) {
        if (!Microphone.present()) {
            return "Simple Voice Chat non c'è sul server: senza, si canta solo col tasto Z.";
        }
        ShowData d = ShowData.get(server);
        if (d.phase == ShowData.Phase.RUNNING && !d.paused) {
            return "Si fa prima di cominciare (o in pausa: /canta pausa).";
        }
        who = singer.getUUID();
        asked = by == null ? null : by.getUUID();
        age = 0;
        NOISE.clear();
        SONG.clear();
        return null;
    }

    static void tick(MinecraftServer server) {
        if (who == null) {
            return;
        }
        ServerPlayer p = server.getPlayerList().getPlayer(who);
        if (p == null) {
            who = null;
            return;
        }
        if (age == 0) {
            Fx.to(p, Fx.LEVEL, Fx.NOBODY, 1, QUIET, "");
        } else if (age == QUIET) {
            Fx.to(p, Fx.LEVEL, Fx.NOBODY, 2, SING, "");
        }
        if (age > 20 && age < QUIET) {
            NOISE.add(Microphone.level());
        } else if (age > QUIET + 20 && age < QUIET + SING) {
            SONG.add(Microphone.level());
        }
        if (++age >= QUIET + SING) {
            finish(server, p);
        }
    }

    private static void finish(MinecraftServer server, ServerPlayer p) {
        who = null;
        Collections.sort(NOISE);
        Collections.sort(SONG);
        int noise = NOISE.isEmpty() ? 0 : NOISE.get(NOISE.size() * 9 / 10);
        // she breathes too: only the louder half is song
        int song = SONG.isEmpty() ? 0 : SONG.get(SONG.size() * 7 / 10);
        String name = p.getGameProfile().name();
        if (song < noise + 8 || song < 12) {
            Fx.to(p, Fx.LEVEL, Fx.NOBODY, 4, 0, "");
            tell(server, Component.literal("Non ho sentito " + name + " cantare (rumore " + noise + ", canto " + song + "): microfono in muto, o troppo lontano? La soglia resta " + Math.round(Settings.get().threshold) + ".").withStyle(ChatFormatting.RED));
            return;
        }
        int level = Math.round(Math.max(noise + 4.0F, noise + (song - noise) * 0.55F));
        try {
            if (!Settings.saveThreshold(level)) {
                tell(server, Component.literal("Nel file canta.json non trovo la voce \"soglia\": scrivici " + level + ".").withStyle(ChatFormatting.RED));
                return;
            }
        } catch (IOException e) {
            Canta.LOG.error("Could not write the level", e);
            tell(server, Component.literal("Non riesco a scrivere canta.json: " + e.getMessage()).withStyle(ChatFormatting.RED));
            return;
        }
        Fx.to(p, Fx.LEVEL, Fx.NOBODY, 3, level, "");
        Canta.LOG.info("Level found for {}: noise {}, song {}, threshold {}", name, noise, song, level);
        tell(server, Component.literal("Soglia: " + level + " (rumore di fondo " + noise + ", " + name + " canta a " + song + "). Salvata in canta.json.").withStyle(ChatFormatting.GREEN));
    }

    private static void tell(MinecraftServer server, Component text) {
        ServerPlayer p = asked == null ? null : server.getPlayerList().getPlayer(asked);
        if (p != null) {
            p.sendSystemMessage(text);
        }
        Canta.LOG.info("[level] {}", text.getString());
    }
}
