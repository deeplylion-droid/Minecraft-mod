package com.natale.power;

import com.natale.role.ModData;
import com.natale.role.Naughty;
import com.natale.server.Chooser;
import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * Santa's naughty list. Santa writes an elf in it (or rubs them out) with the list in hand; an elf who
 * hits Santa or another elf, or hurts a reindeer, ends up in it by themselves for five minutes. Naughty
 * elves find coal in the gifts and wear a little storm cloud over their heads. A spanking from Santa
 * cancels the punishment.
 */
public final class Naughtiness {
    private Naughtiness() {
    }

    public static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (taken <= 0.0F || !(source.getEntity() instanceof ServerPlayer attacker) || attacker == entity || !ModData.isElf(attacker)) {
                return;
            }
            boolean bad = entity instanceof Player p && (ModData.isSanta(p) || ModData.isElf(p))
                    || entity instanceof com.natale.entity.Reindeer;
            if (bad) {
                misdeed(attacker, entity.getDisplayName());
            }
        });
    }

    public static boolean is(Player player) {
        return ModData.naughty(player);
    }

    private static void set(ServerPlayer player, long until) {
        player.setAttached(ModData.NAUGHTY, new Naughty(until));
    }

    /** Santa writes the elf in the list, or rubs them out. */
    public static void toggle(ServerPlayer santa, ServerPlayer elf) {
        MinecraftServer server = santa.level().getServer();
        if (is(elf)) {
            set(elf, 0);
            broadcast(server, Component.translatable("natale.list.good", santa.getDisplayName(), elf.getDisplayName()).withStyle(ChatFormatting.GREEN));
            elf.level().playSound(null, elf.getX(), elf.getY(), elf.getZ(), ModSounds.SACK_DING, SoundSource.PLAYERS, 1.0F, 1.2F);
        } else {
            set(elf, elf.level().getGameTime() + Naughty.LIST_TICKS);
            broadcast(server, Component.translatable("natale.list.naughty", santa.getDisplayName(), elf.getDisplayName()).withStyle(ChatFormatting.DARK_RED));
            elf.level().playSound(null, elf.getX(), elf.getY(), elf.getZ(), ModSounds.NAUGHTY, SoundSource.PLAYERS, 1.2F, 1.0F);
            Fx.send((ServerLevel) elf.level(), Fx.COAL, elf, 0.0F);
        }
    }

    /** An elf misbehaved: five minutes on the list (more if already there). */
    public static void misdeed(ServerPlayer elf, Component victim) {
        long now = elf.level().getGameTime();
        boolean already = is(elf);
        long until = Math.max(elf.getAttachedOrElse(ModData.NAUGHTY, Naughty.NONE).until(), now) + Naughty.MISDEED_TICKS;
        set(elf, Math.min(until, now + 3L * Naughty.MISDEED_TICKS));
        if (!already) {
            broadcast(elf.level().getServer(), Component.translatable("natale.list.misdeed", elf.getDisplayName(), victim).withStyle(ChatFormatting.DARK_RED));
            elf.level().playSound(null, elf.getX(), elf.getY(), elf.getZ(), ModSounds.NAUGHTY, SoundSource.PLAYERS, 1.2F, 1.0F);
            Fx.send((ServerLevel) elf.level(), Fx.COAL, elf, 0.0F);
        }
    }

    /** A spanking settles the account. */
    public static boolean forgive(ServerPlayer elf) {
        if (!is(elf)) {
            return false;
        }
        set(elf, 0);
        return true;
    }

    /** The list read out loud (to Santa). */
    public static void read(ServerPlayer santa) {
        MinecraftServer server = santa.level().getServer();
        MutableComponent out = Component.translatable("natale.list.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        boolean any = false;
        long now = santa.level().getGameTime();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!ModData.isElf(p)) {
                continue;
            }
            Naughty n = p.getAttachedOrElse(ModData.NAUGHTY, Naughty.NONE);
            out.append(Component.literal("\n "));
            if (n.is(now)) {
                long s = (n.until() - now) / 20;
                out.append(Component.translatable("natale.list.entry_naughty", p.getDisplayName(), s / 60, String.format("%02d", s % 60)).withStyle(ChatFormatting.RED));
            } else {
                out.append(Component.translatable("natale.list.entry_good", p.getDisplayName()).withStyle(ChatFormatting.GREEN));
            }
            any = true;
        }
        if (!any) {
            out.append(Component.literal("\n ")).append(Component.translatable("natale.list.empty").withStyle(ChatFormatting.GRAY));
        }
        santa.sendSystemMessage(out);
    }

    private static void broadcast(MinecraftServer server, Component c) {
        server.getPlayerList().broadcastSystemMessage(c, false);
    }

    static boolean choosing(ServerPlayer p) {
        return Chooser.isChoosing(p);
    }
}
