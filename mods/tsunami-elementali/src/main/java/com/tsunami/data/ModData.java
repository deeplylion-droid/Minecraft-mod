package com.tsunami.data;

import com.mojang.serialization.Codec;
import com.tsunami.Tsunami;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;

/** The data attached to players and creatures. */
public final class ModData {
    private ModData() {
    }

    /** A ride on the elevator's light beam (every client draws the beam; the rider's client moves the rider). */
    public static final AttachmentType<Trip> TRIP = AttachmentRegistry.create(Tsunami.id("trip"),
            b -> b.syncWith(Trip.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** The power chosen on the gauntlet (saved, the player's client shows it). */
    public static final AttachmentType<Integer> POWER = AttachmentRegistry.create(Tsunami.id("power"),
            b -> b.persistent(Codec.INT).copyOnDeath().syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

    /**
     * Game time until which the gauntlet is busy with the last power (since 1.1 only the few ticks of the cast
     * itself: there is no cooldown any more; the player's client draws the short bar).
     */
    public static final AttachmentType<Long> COOLDOWN = AttachmentRegistry.create(Tsunami.id("cooldown"),
            b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));

    /** The round of the last meal, potion and pod for this player (one of each per round). */
    public static final AttachmentType<Long> PERKS = AttachmentRegistry.create(Tsunami.id("perks"),
            b -> b.persistent(Codec.LONG).copyOnDeath());

    /** The player has had the bunker kit (it is handed out once, to who joins before there is a bunker). */
    public static final AttachmentType<Boolean> KIT_GIVEN = AttachmentRegistry.create(Tsunami.id("kit_given"),
            b -> b.persistent(Codec.BOOL).copyOnDeath());

    /** Game time until which this creature or player is a golden statue (everybody draws it golden). */
    public static final AttachmentType<Long> STATUE = AttachmentRegistry.create(Tsunami.id("statue"),
            b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    /**
     * The gilding seen by everybody: (game time it ends) * 8 + level (1-4). The effect itself is not synced to the
     * other players, this is (the client paints the creature more and more golden).
     */
    public static final AttachmentType<Long> GILD = AttachmentRegistry.create(Tsunami.id("gild"),
            b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    public static void init() {
    }
}
