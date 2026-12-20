package com.claudetto.bot;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;

import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * What the server "shows" to the bot, taken from the packets it sends him. Filled from any thread (packets can be
 * sent from other threads), emptied on the server thread by {@link Bots}.
 */
public final class BotInbox {
    public enum Kind { CHAT, SYSTEM, ACTION_BAR, TITLE, DEATH }

    /** A message: for CHAT, {@code sender} is the player who wrote it (or null) and {@code text} only the words. */
    public record Seen(Kind kind, UUID sender, Component text) {}

    static final Queue<Integer> TELEPORTS = new ConcurrentLinkedQueue<>();
    static final Queue<Seen> SEEN = new ConcurrentLinkedQueue<>();
    private static final int MAX = 200;

    private BotInbox() {}

    static void offer(Packet<?> packet) {
        switch (packet) {
            case ClientboundBundlePacket bundle -> {
                for (Packet<?> sub : bundle.subPackets()) offer(sub);
            }
            case ClientboundPlayerPositionPacket teleport -> TELEPORTS.add(teleport.id());
            case ClientboundSystemChatPacket system ->
                    add(new Seen(system.overlay() ? Kind.ACTION_BAR : Kind.SYSTEM, null, system.content()));
            case ClientboundPlayerChatPacket chat -> {
                Component words = chat.unsignedContent().orElseGet(() -> Component.literal(chat.body().content()));
                add(new Seen(Kind.CHAT, chat.sender(), words));
            }
            case ClientboundDisguisedChatPacket disguised ->
                    add(new Seen(Kind.SYSTEM, null, disguised.chatType().decorate(disguised.message())));
            case ClientboundSetTitleTextPacket title -> add(new Seen(Kind.TITLE, null, title.text()));
            case ClientboundSetSubtitleTextPacket subtitle -> add(new Seen(Kind.TITLE, null, subtitle.text()));
            case ClientboundPlayerCombatKillPacket kill -> add(new Seen(Kind.DEATH, null, kill.message()));
            default -> {
            }
        }
    }

    private static void add(Seen seen) {
        SEEN.add(seen);
        while (SEEN.size() > MAX) SEEN.poll();
    }

    /** The next message he received, or null (for the brain, on the server thread). */
    public static @org.jspecify.annotations.Nullable Seen poll() {
        return SEEN.poll();
    }

    static void clear() {
        TELEPORTS.clear();
        SEEN.clear();
    }
}
