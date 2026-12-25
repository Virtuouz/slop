package io.github.virtuouz.slop.core.impl.jobs;

import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

/** The one scheduler of the running server, made when the first job comes. */
public final class ServerJobs {
    private static final int MOST_WAITING = 256;
    private static final int MOST_PER_MOD = 64;

    @Nullable private static JobScheduler jobs;
    private static boolean stopping;

    private ServerJobs() {}

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> stopping = false);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (jobs != null) {
                jobs.tick();
            }
        });
        // Before the worlds are saved and closed.
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            stopping = true;
            if (jobs != null) {
                jobs.close();
                jobs = null;
            }
        });
    }

    public static boolean submit(MinecraftServer server, JobScheduler.Spec<?, ?> spec) {
        if (!server.isSameThread()) {
            throw new IllegalStateException("Jobs are submitted on the server thread");
        }
        if (stopping) {
            return false;
        }
        if (jobs == null) {
            jobs =
                    new JobScheduler(
                            JobScheduler.threadsFor(Runtime.getRuntime().availableProcessors()),
                            MOST_WAITING,
                            MOST_PER_MOD);
        }
        return jobs.submit(spec);
    }

    public static Map<String, JobScheduler.Counts> counts() {
        return jobs == null ? Map.of() : jobs.counts();
    }
}
