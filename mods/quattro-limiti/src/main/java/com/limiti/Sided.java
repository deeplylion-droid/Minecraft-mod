package com.limiti;

import net.minecraft.world.entity.player.Player;

import java.util.UUID;
import java.util.function.Consumer;

/** Hooks the client fills in, so common code (items, the voice chat plugin) can reach client-only code. */
public final class Sided {
    private Sided() {
    }

    /** The white cane was used by the local player: the darkness opens for a moment. */
    public static Consumer<Player> sonar = player -> {
    };

    /** The voice chat plays someone's voice on this client (voice chat thread!). */
    public static Consumer<UUID> voiceHeard = id -> {
    };
}
