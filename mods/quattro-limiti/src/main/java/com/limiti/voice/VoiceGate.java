package com.limiti.voice;

import com.limiti.limit.Limit;
import com.limiti.limit.ModData;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who can't talk and who can't hear in Simple Voice Chat. The voice chat runs on its own thread,
 * so it reads these sets instead of the players (no Simple Voice Chat classes in here: this class
 * works with or without the voice chat installed).
 */
public final class VoiceGate {
    private VoiceGate() {
    }

    public static final Set<UUID> MUTE = ConcurrentHashMap.newKeySet();
    public static final Set<UUID> DEAF = ConcurrentHashMap.newKeySet();

    public static void update(ServerPlayer player) {
        UUID id = player.getUUID();
        set(MUTE, id, ModData.has(player, Limit.MUTE));
        set(DEAF, id, ModData.has(player, Limit.DEAF));
    }

    public static void forget(UUID id) {
        MUTE.remove(id);
        DEAF.remove(id);
    }

    public static void clear() {
        MUTE.clear();
        DEAF.clear();
    }

    private static void set(Set<UUID> set, UUID id, boolean in) {
        if (in) {
            set.add(id);
        } else {
            set.remove(id);
        }
    }
}
