package com.letale.client.illness;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * The short gestures of the illnesses that the server announces with an Fx (a sneeze, scratching,
 * a hiccup, a stab of pain...): who does what since when, so the pose can play it on every client.
 */
public final class Acts {
    private Acts() {
    }

    public static final int AH = 1, SNEEZE = 2, SCRATCH_HEAD = 3, SCRATCH_BODY = 4, RELIEF = 5, HICCUP = 6, OUCH_BUM = 7, OUCH_LEG = 8,
            BONKED = 9, ACCIDENT = 10;

    /** How long each gesture lasts, in ticks. */
    public static int ticks(int kind) {
        return switch (kind) {
            case AH -> 22;
            case SNEEZE -> 14;
            case SCRATCH_HEAD, SCRATCH_BODY -> 40;
            case RELIEF -> 50;
            case HICCUP -> 8;
            case OUCH_BUM -> 22;
            case OUCH_LEG -> 140;
            case BONKED -> 10;
            case ACCIDENT -> 30;
            default -> 20;
        };
    }

    private record Act(int kind, long start, int ticks) {
    }

    private static final Map<Integer, Act> ACTS = new HashMap<>();

    public static void start(Entity e, int kind) {
        start(e, kind, ticks(kind));
    }

    public static void start(Entity e, int kind, int ticks) {
        ACTS.put(e.getId(), new Act(kind, e.level().getGameTime(), ticks));
    }

    /** {kind, age, ticks} of what {@code e} is doing now, or null. */
    public static float @Nullable [] of(Entity e, float partial) {
        Act a = ACTS.get(e.getId());
        if (a == null) {
            return null;
        }
        float age = e.level().getGameTime() - a.start + partial;
        if (age < 0.0F || age > a.ticks) {
            return null;
        }
        return new float[]{a.kind, age, a.ticks};
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            ACTS.clear();
            return;
        }
        long now = mc.level.getGameTime();
        for (Iterator<Act> it = ACTS.values().iterator(); it.hasNext(); ) {
            Act a = it.next();
            if (now - a.start > a.ticks + 2 || now < a.start - 200) {
                it.remove();
            }
        }
    }

    public static void reset() {
        ACTS.clear();
    }
}
