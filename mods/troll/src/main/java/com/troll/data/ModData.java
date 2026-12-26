package com.troll.data;

import com.troll.Troll;
import com.troll.creature.Creature;
import com.troll.creature.CreatureAct;
import com.troll.creature.CreatureAir;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/** Data attached to players, and quick ways to read it on either side. */
public final class ModData {
    private ModData() {
    }

    /** The king's role and look: saved, kept on death, known by every client. */
    public static final AttachmentType<King> KING = AttachmentRegistry.create(Troll.id("king"),
            b -> b.persistent(King.CODEC).copyOnDeath().syncWith(King.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** The tricks working on a player: not saved, known by every client. */
    public static final AttachmentType<Status> STATUS = AttachmentRegistry.create(Troll.id("status"),
            b -> b.syncWith(Status.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** When each power of the king is ready again (game time): not saved, only the king needs it. */
    public static final StreamCodec<ByteBuf, List<Long>> LONGS = ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list());
    public static final AttachmentType<List<Long>> READY = AttachmentRegistry.create(Troll.id("ready"),
            b -> b.copyOnDeath().syncWith(LONGS, AttachmentSyncPredicate.targetOnly()));

    /** On a fake copy (a mannequin): the king it copies, so every client can dress it like him. Not saved. */
    public static final AttachmentType<UUID> DECOY = AttachmentRegistry.create(Troll.id("decoy"),
            b -> b.syncWith(UUIDUtil.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** The creature of the evolution role: saved, kept on death, known by every client. */
    public static final AttachmentType<Creature> CREATURE = AttachmentRegistry.create(Troll.id("creature"),
            b -> b.persistent(Creature.CODEC).copyOnDeath().syncWith(Creature.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** What it is doing (animations): not saved, known by every client. */
    public static final AttachmentType<CreatureAct> CREATURE_ACT = AttachmentRegistry.create(Troll.id("creature_act"),
            b -> b.syncWith(CreatureAct.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** Its breath out of the water: only its own client shows it. */
    public static final AttachmentType<CreatureAir> CREATURE_AIR = AttachmentRegistry.create(Troll.id("creature_air"),
            b -> b.syncWith(CreatureAir.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    /** When each of its powers is ready again (game time). */
    public static final AttachmentType<List<Long>> CREATURE_READY = AttachmentRegistry.create(Troll.id("creature_ready"),
            b -> b.syncWith(LONGS, AttachmentSyncPredicate.targetOnly()));

    /** What the player had before becoming the creature. */
    public static final AttachmentType<Stash> STASH = AttachmentRegistry.create(Troll.id("stash"),
            b -> b.persistent(Stash.CODEC).copyOnDeath());

    public static void init() {
    }

    public static CreatureAct act(Entity e) {
        return e.getAttachedOrElse(CREATURE_ACT, CreatureAct.IDLE);
    }

    public static long creatureReadyAt(Entity e, int power) {
        List<Long> list = e.getAttached(CREATURE_READY);
        return list != null && power < list.size() ? list.get(power) : 0L;
    }

    public static King king(Entity e) {
        return e.getAttachedOrElse(KING, King.NONE);
    }

    public static boolean isKing(Entity e) {
        return king(e).king();
    }

    public static Status status(Entity e) {
        return e.getAttachedOrElse(STATUS, Status.NONE);
    }

    public static boolean ghost(Entity e) {
        return status(e).ghost(e.level().getGameTime());
    }

    public static boolean immune(Entity e) {
        return status(e).immune(e.level().getGameTime());
    }

    public static long readyAt(Entity e, int power) {
        List<Long> list = e.getAttached(READY);
        return list != null && power < list.size() ? list.get(power) : 0L;
    }
}
