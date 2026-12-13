package com.naufraghi.escape;

import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.entity.Tobia;
import com.naufraghi.item.ModItems;
import com.naufraghi.net.Net;
import com.naufraghi.rescue.Ships;
import com.naufraghi.tobia.Pictos;
import com.naufraghi.wreck.Wreck;
import com.naufraghi.wreck.WreckLayout;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * The way out (2.1), one step after the other (each one is a flag in {@link EscapeData}, so they can
 * happen in any order and the chapters only follow): the diving tank, the tide blade from the sunken
 * temple, the pirates' treasure in the jungle (which brings the pirates back), the pirates beaten and
 * their powder, the reef blown, the propeller mended, coal in the boiler, steam up, and away by night
 * with the lighthouse burning.
 */
public final class Escape {
    private Escape() {
    }

    /** From the lever to the titles: the horn, the screw churning, the smoke. */
    public static final int DEPART_TICKS = 140;

    /** Tobia's pictograms for a moment of the way out: said when somebody is next to him (he is at the camp). */
    public static void tobiaSays(ServerLevel level, String signs, int overlay) {
        com.naufraghi.entity.Tobia tobia = com.naufraghi.entity.Tobia.find(level);
        if (tobia != null) {
            tobia.announceSign(signs, 120, overlay);
        }
    }

    public static void init() {
        Engine.init();
        Pirates.init();
        // the captain's key on the powder room's door
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!(world instanceof ServerLevel level) || !player.getItemInHand(hand).is(ModItems.CAPTAIN_KEY)) {
                return InteractionResult.PASS;
            }
            return Pirates.openPowderRoom(level, hit.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
    }

    /** How far a step has got (for the chapters). */
    public static int progress(ServerLevel level, int step) {
        EscapeData d = EscapeData.get(level.getServer());
        return switch (step) {
            case 0 -> d.tank ? 1 : 0;
            case 1 -> d.relic ? 1 : 0;
            case 2 -> d.hideout ? 1 : 0;
            case 3 -> d.piratesBeaten ? 1 : 0;
            case 4 -> d.reef ? 1 : 0;
            case 5 -> d.blade ? 1 : 0;
            case 6 -> d.coal;
            case 7 -> d.steam ? 1 : 0;
            default -> d.departed ? 1 : 0;
        };
    }

    /** Every tick, on the overworld. */
    public static void tick(ServerLevel level) {
        EscapeData d = EscapeData.get(level.getServer());
        Pirates.tick(level, d);
        Engine.tick(level, d);
        if (d.departed && d.departedAt != EscapeData.NONE) {
            departing(level, d);
        }
    }

    /** A loot container was opened for the first time. */
    public static void lootOpened(ServerPlayer player, ResourceKey<LootTable> table) {
        if (table.equals(Pirates.HIDEOUT_TREASURE) && player.level() instanceof ServerLevel level) {
            Pirates.treasureFound(level.getServer().overworld(), player);
        }
    }

    // ------------------------------------------------------------------ away

    /** The telegraph to full ahead, everything ready: the horn, and the titles a few seconds later. */
    public static void depart(ServerLevel level, EscapeData data) {
        if (data.departed) {
            return;
        }
        data.departed = true;
        data.departedAt = level.getGameTime();
        data.setDirty();
        Wreck.View v = Wreck.view(level);
        Vec3 funnel = v.centre(WreckLayout.FUNNEL[0]).add(0, 1.0, 0);
        level.playSound(null, funnel.x, funnel.y, funnel.z, ModSounds.SHIP_HORN, SoundSource.BLOCKS, 10.0F, 0.9F);
        level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, funnel.x, funnel.y, funnel.z, 40, 0.5, 1.0, 0.5, 0.06);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.translatable("naufraghi.escape.away").withStyle(ChatFormatting.GOLD));
            Net.shake(p, 30, 0.35F);
        }
        Tobia tobia = Tobia.find(level);
        if (tobia != null) {
            tobia.pointAt(funnel, 120);
            tobia.sign(Pictos.farewell(), 200, Tobia.WAVE);
        }
        Naufraghi.LOGGER.info("The castaways steam away from the island on day {}", com.naufraghi.server.Days.day(level));
    }

    private static void departing(ServerLevel level, EscapeData d) {
        long age = level.getGameTime() - d.departedAt;
        if (age < 0 || age > DEPART_TICKS) {
            return;
        }
        Wreck.View v = Wreck.view(level);
        if (v.placed() && age % 4 == 0) {
            // the screw churning the water at the stern, smoke pouring from the funnel
            Vec3 screw = v.centre(new int[]{3, 2, WreckLayout.CENTRE_Z});
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, screw.x, screw.y, screw.z, 12, 0.8, 0.6, 0.8, 0.2);
            level.sendParticles(ParticleTypes.SPLASH, screw.x, level.getSeaLevel(), screw.z, 16, 1.2, 0.1, 1.2, 0.3);
            Vec3 funnel = v.centre(WreckLayout.FUNNEL[0]).add(0, 1.0, 0);
            level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, funnel.x, funnel.y, funnel.z, 4, 0.4, 0.3, 0.4, 0.04);
        }
        if (v.placed() && age == 60) {
            Vec3 funnel = v.centre(WreckLayout.FUNNEL[0]).add(0, 1.0, 0);
            level.playSound(null, funnel.x, funnel.y, funnel.z, ModSounds.SHIP_HORN, SoundSource.BLOCKS, 10.0F, 0.8F);
        }
        if (age == DEPART_TICKS) {
            Ships.finale(level);
        }
    }
}
