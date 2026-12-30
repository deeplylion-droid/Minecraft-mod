package com.chiride.client;

import com.chiride.game.MatchData;
import com.chiride.net.Net;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Simple Voice Chat starts with "push to talk": nobody holds a key while he laughs, so nothing would be heard. Its settings
 * file says how it is set (it is only read, never written), and the server tells whoever started the match.
 */
public final class MicCheck {
    private MicCheck() {
    }

    private static int timer;
    private static long stamp = -1;
    private static int how = -1;
    private static int sent = -1;

    public static void reset() {
        sent = -1;
        timer = 0;
    }

    public static int how() {
        return how < 0 ? Net.MIC_OK : how;
    }

    /** Would my laughs be missed, and is somebody listening for them? */
    public static boolean warn() {
        return how > 0 && ClientMatch.flag(Net.VOICE) && (ClientMatch.phase() == MatchData.Phase.RUNNING && !ClientMatch.ghost() && ClientMatch.me() != null || ClientMatch.flag(Net.TRIAL));
    }

    static void tick() {
        if (--timer > 0) {
            return;
        }
        timer = 40;
        read();
        if (how != sent && ClientPlayNetworking.canSend(Net.Mic.TYPE)) {
            sent = how;
            ClientPlayNetworking.send(new Net.Mic(how));
        }
    }

    private static void read() {
        if (!FabricLoader.getInstance().isModLoaded("voicechat")) {
            how = Net.MIC_NONE;
            return;
        }
        Path file = FabricLoader.getInstance().getConfigDir().resolve("voicechat").resolve("voicechat-client.properties");
        try {
            if (!Files.exists(file)) {
                how = Net.MIC_OK;
                return;
            }
            long now = Files.getLastModifiedTime(file).toMillis();
            if (now == stamp && how >= 0) {
                return;
            }
            stamp = now;
            List<String> lines = Files.readAllLines(file);
            how = is(lines, "disabled=true") ? Net.MIC_NONE : is(lines, "microphone_activation_type=PTT") ? Net.MIC_PUSH : is(lines, "muted=true") ? Net.MIC_MUTED : Net.MIC_OK;
        } catch (IOException e) {
            how = Net.MIC_OK;
        }
    }

    private static boolean is(List<String> lines, String setting) {
        for (String l : lines) {
            if (l.replace(" ", "").equalsIgnoreCase(setting)) {
                return true;
            }
        }
        return false;
    }
}
