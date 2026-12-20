package com.claudetto.body;

import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Something the body does over many ticks (walk somewhere, chop wood, fight...). */
public interface Task {
    enum Status { RUNNING, DONE, FAILED }

    Status tick(Body body, ServerPlayer p);

    /** One line for the brain when the task ends: what happened, in Italian. */
    @Nullable String outcome();

    /** What he is doing now, for the brain's view of the game. */
    String describe();

    default void stop(Body body) {}
}
