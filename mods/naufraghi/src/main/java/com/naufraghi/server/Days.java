package com.naufraghi.server;

import com.naufraghi.ModSounds;
import com.naufraghi.data.ModData;
import com.naufraghi.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * The days of the castaways: at every dawn "Day N" on everybody's screen with a little jingle; the
 * first time someone arrives they get the journal and "Day 1".
 */
public final class Days {
    private Days() {
    }

    private static long lastDay = -1;

    public static long day(ServerLevel level) {
        return level.getOverworldClockTime() / 24000L + 1;
    }

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long time = level.getOverworldClockTime();
        long day = day(level);
        if (lastDay < 0) {
            lastDay = day;
        }
        // a new day when the sun comes up (time of day 0 is sunrise)
        if (day != lastDay) {
            lastDay = day;
            if (time % 24000L < 200) {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    show(p, day);
                }
            }
        }
        Intros.tick(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.getAttachedOrElse(ModData.WELCOMED, false) && p.tickCount > 30 && !Intros.playing(p)) {
                p.setAttached(ModData.WELCOMED, true);
                // the shipwreck first (if the rule is on and the client has the mod), then the journal and the day
                if (level.getGameRules().get(ModRules.INTRO) && p.level() == level && !p.isSpectator()
                        && net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, com.naufraghi.net.Net.Intro.TYPE)) {
                    Intros.start(p);
                } else {
                    welcome(p);
                }
            }
        }
    }

    /** The journal and "Day N" for someone who has just arrived. */
    public static void welcome(ServerPlayer p) {
        p.getInventory().placeItemBackInInventory(new ItemStack(ModItems.JOURNAL), net.minecraft.util.Prediction.SERVER_ONLY);
        show(p, day(p.level().getServer().overworld()));
        p.sendSystemMessage(Component.translatable("naufraghi.welcome").withStyle(ChatFormatting.GOLD));
    }

    public static void show(ServerPlayer p, long day) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(20, 70, 30));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("naufraghi.day.subtitle").withStyle(ChatFormatting.GRAY)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("naufraghi.day", day).withStyle(ChatFormatting.GOLD)));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.DAY_START, SoundSource.MASTER, 0.8F, 1.0F);
    }
}
