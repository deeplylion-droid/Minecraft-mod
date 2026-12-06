package com.limiti.client;

import com.limiti.gesture.Gesture;

import java.util.HashMap;
import java.util.Map;

/** Gestures in progress, by entity id (for their animation and the big icon over the head). */
public final class Bubbles {
    private Bubbles() {
    }

    public record Gesturing(Gesture gesture, long start) {
    }

    private static final Map<Integer, Gesturing> GESTURES = new HashMap<>();

    public static void gesture(int entityId, Gesture gesture) {
        GESTURES.put(entityId, new Gesturing(gesture, Me.now()));
    }

    public static Gesturing gesturing(int entityId) {
        Gesturing g = GESTURES.get(entityId);
        if (g == null) {
            return null;
        }
        long age = Me.now() - g.start();
        if (age >= Gesture.DURATION || age < 0) {
            GESTURES.remove(entityId);
            return null;
        }
        return g;
    }

    public static void clear() {
        GESTURES.clear();
    }
}
