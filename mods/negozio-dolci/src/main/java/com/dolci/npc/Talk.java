package com.dolci.npc;

import com.dolci.network.Net;
import com.dolci.shop.Later;
import com.dolci.sweet.Sweet;
import net.minecraft.world.entity.Entity;

/** Speech bubbles from the server. */
public final class Talk {
    private Talk() {
    }

    /** A bubble over any entity, for everyone who sees it. */
    public static void say(Entity entity, String text, int ticks, int style) {
        if (text != null && !text.isBlank() && !entity.level().isClientSide && entity.isAlive()) {
            Net.toTrackingAndSelf(entity, new Net.Bubble(entity.getId(), text, ticks, style));
        }
    }

    public static void later(Entity entity, int delay, String text, int ticks, int style) {
        Later.run(delay, () -> say(entity, text, ticks, style));
    }

    /** Bubble style for what someone says while a sweet works on them. */
    public static int style(Sweet sweet) {
        return switch (sweet) {
            case EXPIRED -> BubbleStyle.SICK;
            case LOVE -> BubbleStyle.LOVE;
            case FIRE, RUN -> BubbleStyle.SHOUT;
            default -> BubbleStyle.NORMAL;
        };
    }
}
