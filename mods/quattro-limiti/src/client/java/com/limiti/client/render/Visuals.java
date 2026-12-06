package com.limiti.client.render;

import com.limiti.gesture.Gesture;
import com.limiti.limit.Limit;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.network.chat.Component;

/** What a player's limit and gestures look like this frame, stored on their render state. */
public final class Visuals {
    public static final RenderStateDataKey<Visuals> KEY = RenderStateDataKey.create(() -> "limiti:visuals");

    /** The player's limit, {@code null} if none (or not chosen yet). */
    public Limit limit;
    public Gesture gesture;
    /** Ticks since the gesture started. */
    public float gestureTime;
    /** The big icon over the head while making a gesture. */
    public Component bubble;
    /** Holding the white cane in the main hand. */
    public boolean cane;

    public boolean has(Limit l) {
        return this.limit == l;
    }
}
