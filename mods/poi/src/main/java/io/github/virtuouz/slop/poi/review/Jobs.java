package io.github.virtuouz.slop.poi.review;

import io.github.virtuouz.slop.poi.SlopPoi;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.jetbrains.annotations.Nullable;

/** The one placing job a server works on at a time. Only the server thread touches it. */
final class Jobs {
    @Nullable private static BuildJob current;

    private Jobs() {}

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> stop());
    }

    /** The job that isn't finished, or null. */
    @Nullable
    static BuildJob current() {
        return current;
    }

    static void start(BuildJob job) {
        stop();
        current = job;
    }

    static void stop() {
        if (current != null) {
            current.cancel();
            current = null;
        }
    }

    private static void tick() {
        BuildJob job = current;
        if (job == null) {
            return;
        }
        try {
            job.tick();
        } catch (RuntimeException e) {
            SlopPoi.LOGGER.error("Stopped placing", e);
            job.say("Placing stopped with an error, see the log.");
            job.cancel();
        }
        if (job.state() == BuildJob.State.DONE && current == job) {
            current = null;
        }
    }
}
