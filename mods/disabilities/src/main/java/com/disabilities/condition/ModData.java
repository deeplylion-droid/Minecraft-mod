package com.disabilities.condition;

import com.disabilities.Disabilities;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Entity;

/** The data attached to players (and to the overworld) and quick ways to read it on either side. */
public final class ModData {
    private ModData() {
    }

    /** The chosen conditions: saved, kept on death, known by every client (they draw them). */
    public static final AttachmentType<Picks> PICKS = AttachmentRegistry.create(Disabilities.id("picks"),
            b -> b.persistent(Picks.CODEC).copyOnDeath().syncWith(Picks.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** Episodes in progress (asleep, bleeding...): not saved, known by every client. */
    public static final AttachmentType<Status> STATUS = AttachmentRegistry.create(Disabilities.id("status"),
            b -> b.syncWith(Status.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** On the overworld: who holds which conditions, for the "unique" rule. */
    public static final AttachmentType<Taken> TAKEN = AttachmentRegistry.create(Disabilities.id("taken"),
            b -> b.persistent(Taken.CODEC));

    /** The 1.2.0 conditions at work (casts, sugar, sleepwalking...): not saved, known by every client. */
    public static final AttachmentType<Symptoms> SYMPTOMS = AttachmentRegistry.create(Disabilities.id("symptoms"),
            b -> b.syncWith(Symptoms.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** On the overworld: the countdown to the next random conditions for everybody. */
    public static final AttachmentType<RerollClock> CLOCK = AttachmentRegistry.create(Disabilities.id("reroll_clock"),
            b -> b.persistent(RerollClock.CODEC));

    /** "Every disability at once" (1.3.0): what each player has got rid of. Saved, kept on death, known by every client. */
    public static final AttachmentType<AllHand> ALL_HAND = AttachmentRegistry.create(Disabilities.id("all_hand"),
            b -> b.persistent(AllHand.CODEC).copyOnDeath().syncWith(AllHand.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** On the overworld: is that challenge on, and the turns of those that cannot stay together. */
    public static final AttachmentType<AllClock> ALL_CLOCK = AttachmentRegistry.create(Disabilities.id("all_clock"),
            b -> b.persistent(AllClock.CODEC));

    public static void init() {
    }

    public static AllHand hand(Entity entity) {
        return entity.getAttachedOrElse(ALL_HAND, AllHand.NONE);
    }

    public static Picks picks(Entity entity) {
        return entity.getAttachedOrElse(PICKS, Picks.NONE);
    }

    public static boolean has(Entity entity, Condition condition) {
        return picks(entity).has(condition);
    }

    public static Status status(Entity entity) {
        return entity.getAttachedOrElse(STATUS, Status.NONE);
    }

    public static boolean asleep(Entity entity) {
        return status(entity).asleep(entity.level().getGameTime());
    }

    /** Asleep, frozen (Parkinson), stuck with the back (kyphosis) or fainted (diabetes): no walking, no hands. */
    public static boolean frozen(Entity entity) {
        long now = entity.level().getGameTime();
        Status s = status(entity);
        return s.asleep(now) || s.frozen(now) || s.spasm(now) || symptoms(entity).fainted(now);
    }

    public static Symptoms symptoms(Entity entity) {
        return entity.getAttachedOrElse(SYMPTOMS, Symptoms.NONE);
    }

    /** Diabetes: fainted from low sugar (lying on the ground until somebody feeds you). */
    public static boolean fainted(Entity entity) {
        return symptoms(entity).fainted(entity.level().getGameTime());
    }

    public static boolean sleepwalking(Entity entity) {
        return symptoms(entity).sleepwalking(entity.level().getGameTime());
    }
}
