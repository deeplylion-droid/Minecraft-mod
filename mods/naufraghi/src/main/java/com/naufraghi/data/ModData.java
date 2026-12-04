package com.naufraghi.data;

import com.naufraghi.Naufraghi;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Entity;

/** Data attached to players and worlds. */
public final class ModData {
    private ModData() {
    }

    /** Thirst: saved, reset to full on death (like hunger), known only by its own player. */
    public static final AttachmentType<Thirst> THIRST = AttachmentRegistry.create(Naufraghi.id("thirst"),
            b -> b.persistent(Thirst.CODEC).syncWith(Thirst.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    /** The castaway has already been welcomed (journal given, title shown). */
    public static final AttachmentType<Boolean> WELCOMED = AttachmentRegistry.create(Naufraghi.id("welcomed"),
            b -> b.persistent(com.mojang.serialization.Codec.BOOL).copyOnDeath());

    /** Sunburn: saved, gone with death, known by everybody (the others see the red skin). */
    public static final AttachmentType<Sunburn> SUNBURN = AttachmentRegistry.create(Naufraghi.id("sunburn"),
            b -> b.persistent(Sunburn.CODEC).syncWith(Sunburn.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** The last hammock the player lay in: where they come back after dying. */
    public static final AttachmentType<net.minecraft.core.BlockPos> HOME = AttachmentRegistry.create(Naufraghi.id("home"),
            b -> b.persistent(net.minecraft.core.BlockPos.CODEC).copyOnDeath());

    /** Lying on the sand until this game time (the shipwreck scene): everybody sees it, it is not saved. */
    public static final AttachmentType<Long> LYING = AttachmentRegistry.create(Naufraghi.id("lying"),
            b -> b.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    /** Flat on the back after a banana peel, until this game time: everybody sees it, it is not saved. */
    public static final AttachmentType<Long> SLIPPED = AttachmentRegistry.create(Naufraghi.id("slipped"),
            b -> b.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    /** The game time of the last flare shot: everybody sees the arm go up and kick; not saved. */
    public static final AttachmentType<Long> FIRED = AttachmentRegistry.create(Naufraghi.id("fired"),
            b -> b.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    public static Sunburn sunburn(Entity e) {
        return e.getAttachedOrElse(SUNBURN, Sunburn.NONE);
    }

    public static Thirst thirst(Entity e) {
        return e.getAttachedOrElse(THIRST, Thirst.FULL);
    }

    public static void init() {
    }
}
