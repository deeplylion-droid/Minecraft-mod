package com.natale.role;

import com.natale.Natale;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** The data attached to players (and to the overworld) and quick ways to read it on either side. */
public final class ModData {
    private ModData() {
    }

    /** The chosen role: saved, kept on death, known by every client (they draw the costume). */
    public static final AttachmentType<Choice> CHOICE = AttachmentRegistry.create(Natale.id("choice"),
            b -> b.persistent(Choice.CODEC).copyOnDeath().syncWith(Choice.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** On the overworld: who holds which role, also when offline. */
    public static final AttachmentType<Taken> TAKEN = AttachmentRegistry.create(Natale.id("taken"),
            b -> b.persistent(Taken.CODEC));

    /** The marks everybody sees (handprint, belly, HO HO HO, fart, power ready): not saved. */
    public static final AttachmentType<Marks> MARKS = AttachmentRegistry.create(Natale.id("marks"),
            b -> b.syncWith(Marks.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** Santa's naughty list: saved, kept on death, known by every client. */
    public static final AttachmentType<Naughty> NAUGHTY = AttachmentRegistry.create(Natale.id("naughty"),
            b -> b.persistent(Naughty.CODEC).copyOnDeath().syncWith(Naughty.STREAM_CODEC, AttachmentSyncPredicate.all()));

    public static void init() {
    }

    public static Marks marks(Entity entity) {
        return entity.getAttachedOrElse(MARKS, Marks.NONE);
    }

    public static boolean naughty(Entity entity) {
        return entity.getAttachedOrElse(NAUGHTY, Naughty.NONE).is(entity.level().getGameTime());
    }

    public static Choice choice(Entity entity) {
        return entity.getAttachedOrElse(CHOICE, Choice.NONE);
    }

    /** The role of a player (null: none yet, or not a player, or a spectator). */
    public static @Nullable Role role(Entity entity) {
        return entity instanceof Player p && !p.isSpectator() ? choice(entity).get() : null;
    }

    public static boolean isSanta(Entity entity) {
        Role r = role(entity);
        return r != null && r.isSanta();
    }

    public static boolean isElf(Entity entity) {
        Role r = role(entity);
        return r != null && r.isElf();
    }
}
