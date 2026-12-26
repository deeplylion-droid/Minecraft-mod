package com.soldi.economy;

import com.soldi.config.PriceList;
import com.soldi.game.Match;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;

/** What earns money: monsters, the game's advancements (the counter is {@link Counter}). */
public final class Earnings {
    private Earnings() {
    }

    public static void init() {
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((level, killer, victim, source) -> {
            // the dragon pays at the end of its fall (dragonDead), another player never
            if (killer instanceof ServerPlayer p && !(victim instanceof Player) && !(victim instanceof EnderDragon)) {
                Till.earn(p, Reason.BOUNTY, PriceList.get().bounty(victim), victim.getType().getDescription());
            }
        });
    }

    /** An advancement was completed (only those the game announces: not the first page of each tab, not the recipes). */
    public static void advancement(ServerPlayer p, AdvancementHolder holder) {
        DisplayInfo display = holder.value().display().orElse(null);
        if (display == null || !display.announceToChat()) {
            return;
        }
        PriceList list = PriceList.get();
        int amount = switch (display.type()) {
            case TASK -> list.advTask;
            case GOAL -> list.advGoal;
            case CHALLENGE -> list.advChallenge;
        };
        Till.earn(p, Reason.ADVANCEMENT, amount, display.title());
    }

    /** The dragon is gone: its bounty to who hit it last, then the richest wins. */
    public static void dragonDead(EnderDragon dragon, net.minecraft.server.MinecraftServer server) {
        if (dragon.getLastHurtByPlayer() instanceof ServerPlayer p) {
            Till.earn(p, Reason.BOUNTY, PriceList.get().bounty(dragon), dragon.getType().getDescription());
        }
        Match.dragonDead(server);
    }
}
