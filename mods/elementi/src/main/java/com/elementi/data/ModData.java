package com.elementi.data;

import com.elementi.Elementi;
import com.elementi.element.Element;
import com.mojang.serialization.Codec;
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

    /** Which element he is, by name (saved, kept after death, known by every client). */
    public static final AttachmentType<String> ELEMENT = AttachmentRegistry.create(Elementi.id("elemento"),
            b -> b.persistent(Codec.STRING).copyOnDeath().syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));

    /** What the others see happening to him (not saved). */
    public static final AttachmentType<Look> LOOK = AttachmentRegistry.create(Elementi.id("aspetto"),
            b -> b.syncWith(Look.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** The recharge of the two powers and the bar of the price: only for his own screen (not saved). */
    public static final AttachmentType<Gauge> GAUGE = AttachmentRegistry.create(Elementi.id("ricarica"),
            b -> b.syncWith(Gauge.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    public static void init() {
    }

    public static @Nullable Element element(@Nullable Entity e) {
        if (e == null) {
            return null;
        }
        String id = e.getAttachedOrElse(ELEMENT, "");
        return id.isEmpty() ? null : Element.byId(id);
    }

    public static void setElement(Entity e, @Nullable Element element) {
        String id = element == null ? "" : element.id;
        if (!e.getAttachedOrElse(ELEMENT, "").equals(id)) {
            e.setAttached(ELEMENT, id);
        }
    }

    public static Look look(Entity e) {
        return e.getAttachedOrElse(LOOK, Look.NONE);
    }

    public static void set(Entity e, Look look) {
        if (!look(e).equals(look)) {
            e.setAttached(LOOK, look);
        }
    }

    public static Gauge gauge(Entity e) {
        return e.getAttachedOrElse(GAUGE, Gauge.NONE);
    }

    public static void set(Entity e, Gauge gauge) {
        if (!gauge(e).equals(gauge)) {
            e.setAttached(GAUGE, gauge);
        }
    }
}
