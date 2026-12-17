package com.prigioni.data;

import com.mojang.serialization.Codec;
import com.prigioni.Prigioni;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** The data attached to players, and quick ways to read it on either side. */
public final class ModData {
    private ModData() {
    }

    /** Director or prisoner of which prison: saved, kept on death, known by every client (they draw the uniform). */
    public static final AttachmentType<Role> ROLE = AttachmentRegistry.create(Prigioni.id("role"),
            b -> b.persistent(Role.CODEC).copyOnDeath().syncWith(Role.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** What a prisoner player had before going to prison. */
    public static final AttachmentType<Stash> STASH = AttachmentRegistry.create(Prigioni.id("stash"),
            b -> b.persistent(Stash.CODEC).copyOnDeath());

    /** A player stunned by a baton until this game time (everyone sees the stars). */
    public static final AttachmentType<Long> STUNNED = AttachmentRegistry.create(Prigioni.id("stunned"),
            b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    /** A prisoner player out of the prison: the game time it started (0 = inside). */
    public static final AttachmentType<Long> ON_THE_RUN = AttachmentRegistry.create(Prigioni.id("on_the_run"),
            b -> b.persistent(Codec.LONG).syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    public static void init() {
    }

    public static Role role(Entity entity) {
        return entity.getAttachedOrElse(ROLE, Role.NONE);
    }

    /** The side of a director (null: not a director, or a spectator). */
    public static @Nullable Side directorSide(Entity entity) {
        if (!(entity instanceof Player p) || p.isSpectator()) {
            return null;
        }
        Role r = role(entity);
        return r.isDirector() ? r.side() : null;
    }

    /** The side of a prisoner player (null: not a prisoner). */
    public static @Nullable Side prisonerSide(Entity entity) {
        if (!(entity instanceof Player p) || p.isSpectator()) {
            return null;
        }
        Role r = role(entity);
        return r.isPrisoner() ? r.side() : null;
    }

    public static boolean stunned(Entity entity) {
        Long until = entity.getAttached(STUNNED);
        return until != null && until > entity.level().getGameTime();
    }

    public static boolean onTheRun(Entity entity) {
        Long since = entity.getAttached(ON_THE_RUN);
        return since != null && since > 0L;
    }
}
