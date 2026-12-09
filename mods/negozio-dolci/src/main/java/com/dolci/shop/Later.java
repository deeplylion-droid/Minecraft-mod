package com.dolci.shop;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.server.MinecraftServer;

/** Things to do on the server a few ticks from now (staggered customers, a second line of a villager). */
public final class Later {
    private record Job(long at, Runnable run) {
    }

    private static final List<Job> JOBS = new ArrayList<>();
    private static long tick;

    private Later() {
    }

    public static void run(int delayTicks, Runnable job) {
        JOBS.add(new Job(tick + Math.max(1, delayTicks), job));
    }

    public static void tick(MinecraftServer server) {
        tick++;
        if (JOBS.isEmpty()) {
            return;
        }
        List<Job> due = new ArrayList<>();
        for (Iterator<Job> it = JOBS.iterator(); it.hasNext(); ) {
            Job job = it.next();
            if (job.at <= tick) {
                due.add(job);
                it.remove();
            }
        }
        for (Job job : due) {
            try {
                job.run.run();
            } catch (RuntimeException e) {
                com.dolci.DolciMod.LOGGER.error("Negozio di Dolci: scheduled job failed", e);
            }
        }
    }

    public static void clear() {
        JOBS.clear();
    }
}
