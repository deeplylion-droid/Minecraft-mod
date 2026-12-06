package com.limiti.server;

import com.limiti.limit.Limit;
import com.limiti.limit.ModData;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;
import java.util.Set;

/**
 * The mute: no chat, no talking commands, no voice chat, no signs, no books, no anvil names.
 * They talk with gestures (Z) and by pointing.
 */
public final class Speech {
    private Speech() {
    }

    /** Commands that are talking. */
    public static final Set<String> TALKING = Set.of("msg", "tell", "w", "me", "say", "teammsg", "tm");

    public static void init() {
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, type) -> {
            if (isMute(sender)) {
                refuse(sender);
                return false;
            }
            return true;
        });
    }

    public static boolean isMute(Player player) {
        return player != null && ModData.has(player, Limit.MUTE);
    }

    public static void refuse(Player player) {
        if (player instanceof ServerPlayer sp) {
            sp.sendOverlayMessage(Component.translatable("limiti.msg.mute").withStyle(ChatFormatting.RED));
        }
    }

    /** True if this command is speech and the source is a mute player (it is then refused). */
    public static boolean blocks(CommandSourceStack source, String command) {
        if (!(source.getEntity() instanceof ServerPlayer player) || !isMute(player)) {
            return false;
        }
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        int space = cmd.indexOf(' ');
        String root = (space < 0 ? cmd : cmd.substring(0, space)).toLowerCase(Locale.ROOT);
        int colon = root.indexOf(':');
        if (colon >= 0) {
            root = root.substring(colon + 1);
        }
        if (TALKING.contains(root)) {
            refuse(player);
            return true;
        }
        return false;
    }
}
