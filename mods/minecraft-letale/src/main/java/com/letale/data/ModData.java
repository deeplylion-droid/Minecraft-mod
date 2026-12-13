package com.letale.data;

import com.letale.Letale;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.Entity;

/** The data attached to players and mobs, and quick ways to read it on either side. */
public final class ModData {
    private ModData() {
    }

    /** The wounds and illnesses the others see (not saved: the server refreshes it every second). */
    public static final AttachmentType<Look> LOOK = AttachmentRegistry.create(Letale.id("look"),
            b -> b.syncWith(Look.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** A player's hearts in this attempt (saved; the player's own client shows the locked hearts). */
    public static final AttachmentType<Vitals> VITALS = AttachmentRegistry.create(Letale.id("vitals"),
            b -> b.persistent(Vitals.CODEC).copyOnDeath().syncWith(Vitals.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    /** The attempt a player was last reset for: who was offline when everybody started again is reset when they come back. */
    public static final AttachmentType<Integer> ATTEMPT = AttachmentRegistry.create(Letale.id("attempt"),
            b -> b.persistent(Codec.INT).copyOnDeath());

    /** A farm animal gone rabid: red eyes, foam, it charges and bites (saved, every client draws the eyes). */
    public static final AttachmentType<Boolean> RABID = AttachmentRegistry.create(Letale.id("rabid"),
            b -> b.persistent(Codec.BOOL).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

    /** A rabid check was already made for this animal (so it is made once). */
    public static final AttachmentType<Boolean> CHECKED = AttachmentRegistry.create(Letale.id("checked"),
            b -> b.persistent(Codec.BOOL));

    /** A little spider born from a mother's egg sac (no sac on its back, no babies of its own). */
    public static final AttachmentType<Boolean> SPIDERLING = AttachmentRegistry.create(Letale.id("spiderling"),
            b -> b.persistent(Codec.BOOL).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

    /** A sniper skeleton's laser on its target. */
    public static final AttachmentType<Aim> AIM = AttachmentRegistry.create(Letale.id("aim"),
            b -> b.syncWith(Aim.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** Lies on the ground until this game time: waking up at the start of an attempt (every client draws it). */
    public static final AttachmentType<Long> LYING = AttachmentRegistry.create(Letale.id("lying"),
            b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    /** Died at this game time: lies dead during the cinematic (every client draws it). */
    public static final AttachmentType<Long> DEAD = AttachmentRegistry.create(Letale.id("dead"),
            b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    public static void init() {
    }

    public static Look look(Entity entity) {
        return entity.getAttachedOrElse(LOOK, Look.NONE);
    }

    public static Vitals vitals(Entity entity) {
        return entity.getAttachedOrElse(VITALS, Vitals.NONE);
    }

    public static boolean rabid(Entity entity) {
        return entity.getAttachedOrElse(RABID, false);
    }

    public static boolean spiderling(Entity entity) {
        return entity.getAttachedOrElse(SPIDERLING, false);
    }
}
