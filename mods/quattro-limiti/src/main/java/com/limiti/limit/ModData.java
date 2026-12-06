package com.limiti.limit;

import com.limiti.Limiti;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** The data attached to players (and to the overworld) and quick ways to read it on either side. */
public final class ModData {
    private ModData() {
    }

    /** The chosen limit: saved, kept on death, known by every client (they draw it). */
    public static final AttachmentType<Choice> CHOICE = AttachmentRegistry.create(Limiti.id("choice"),
            b -> b.persistent(Choice.CODEC).copyOnDeath().syncWith(Choice.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** On the overworld: who holds which limit, also when offline. */
    public static final AttachmentType<Taken> TAKEN = AttachmentRegistry.create(Limiti.id("taken"),
            b -> b.persistent(Taken.CODEC));

    public static void init() {
    }

    public static Choice choice(Entity entity) {
        return entity.getAttachedOrElse(CHOICE, Choice.NONE);
    }

    /** True if the entity is a player with this limit (spectators have none). */
    public static boolean has(Entity entity, Limit limit) {
        return entity instanceof Player p && !p.isSpectator() && choice(entity).is(limit);
    }

    public static Limit limit(Entity entity) {
        return choice(entity).get();
    }
}
