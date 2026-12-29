package com.catena.data;

import com.catena.Catena;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Entity;

/** The data attached to the players. */
public final class ModData {
    private ModData() {
    }

    /** Not saved, known by every client. */
    public static final AttachmentType<PlayerState> STATE = AttachmentRegistry.create(Catena.id("stato"),
            b -> b.syncWith(PlayerState.STREAM_CODEC, AttachmentSyncPredicate.all()));

    public static void init() {
    }

    public static PlayerState state(Entity e) {
        return e.getAttachedOrElse(STATE, PlayerState.NONE);
    }

    public static void set(Entity e, PlayerState state) {
        if (!state(e).equals(state)) {
            e.setAttached(STATE, state);
        }
    }
}
