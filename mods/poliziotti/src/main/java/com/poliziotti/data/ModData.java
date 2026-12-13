package com.poliziotti.data;

import com.mojang.serialization.Codec;
import com.poliziotti.Poliziotti;
import com.poliziotti.role.CopRole;
import com.poliziotti.role.Tier;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** The data attached to players and villagers, and quick ways to read it on either side. */
public final class ModData {
    private ModData() {
    }

    /** The cop a player chose: saved, kept on death, known by every client (they draw the uniform). */
    public static final AttachmentType<CopRole> ROLE = AttachmentRegistry.create(Poliziotti.id("role"),
            b -> b.persistent(CopRole.CODEC).copyOnDeath().syncWith(CopRole.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** The gadgets of the mod a player had when they died: given back when they come back. */
    public static final AttachmentType<Stash> STASH = AttachmentRegistry.create(Poliziotti.id("stash"),
            b -> b.persistent(Stash.CODEC).copyOnDeath());

    /** The police chicken or dog of a player (its UUID). */
    public static final AttachmentType<UUID> PET = AttachmentRegistry.create(Poliziotti.id("pet"),
            b -> b.persistent(UUIDUtil.CODEC).copyOnDeath());

    /** On a villager that came out of prison: it has learnt its lesson and never steals again. */
    public static final AttachmentType<Boolean> REDEEMED = AttachmentRegistry.create(Poliziotti.id("redeemed"),
            b -> b.persistent(Codec.BOOL));

    public static void init() {
    }

    public static CopRole role(Entity entity) {
        return entity.getAttachedOrElse(ROLE, CopRole.NONE);
    }

    /** The cop a player is (null: not chosen yet, not a cop, not a player, or a spectator). */
    public static @Nullable Tier tier(Entity entity) {
        return entity instanceof Player p && !p.isSpectator() ? role(entity).get() : null;
    }

    public static boolean isCop(Entity entity) {
        return tier(entity) != null;
    }

    public static boolean isRich(Entity entity) {
        return tier(entity) == Tier.RICH;
    }

    public static boolean isPoor(Entity entity) {
        return tier(entity) == Tier.POOR;
    }

    public static boolean redeemed(Entity entity) {
        return entity.getAttachedOrElse(REDEEMED, false);
    }

    public static Optional<UUID> pet(Entity entity) {
        return Optional.ofNullable(entity.getAttached(PET));
    }

    public static List<Stash.Entry> stash(Entity entity) {
        return entity.getAttachedOrElse(STASH, Stash.EMPTY).entries();
    }
}
