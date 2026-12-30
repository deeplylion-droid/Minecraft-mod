package com.vincoli.data;

import com.mojang.serialization.Codec;
import com.vincoli.Vincoli;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/** The data attached to the players. */
public final class ModData {
    private ModData() {
    }

    /** His constraints, one bit each (saved, kept after death, known by every client). */
    public static final AttachmentType<Integer> MASK = AttachmentRegistry.create(Vincoli.id("vincoli"),
            b -> b.persistent(Codec.INT).copyOnDeath().syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

    /** Game time of the last thing he tried and could not do: everybody sees it over his head (not saved). */
    public static final AttachmentType<Long> NOPE = AttachmentRegistry.create(Vincoli.id("non_puoi"),
            b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    public static void init() {
    }

    public static int mask(@Nullable Entity e) {
        return e == null ? 0 : e.getAttachedOrElse(MASK, 0);
    }

    public static void setMask(Entity e, int mask) {
        if (mask(e) != mask) {
            e.setAttached(MASK, mask);
        }
    }

    public static long nope(Entity e) {
        return e.getAttachedOrElse(NOPE, -1000L);
    }
}
