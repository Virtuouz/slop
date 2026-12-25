package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.Parts;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;

/**
 * Runs something a little later, such as a strike after its warning. Not saved, so don't use it for
 * anything that must still happen after a restart.
 */
public final class Delayed {
    private record Task(ServerLevel level, long at, Runnable action) {}

    private static final List<Task> TASKS = new ArrayList<>();

    private Delayed() {}

    static void register() {
        ServerTickEvents.END_WORLD_TICK.register(Parts.SPELLS.world(Delayed::tick));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> TASKS.clear());
    }

    /** The action has to check for itself that mobs and players it uses are still around. */
    public static void run(ServerLevel level, int ticks, Runnable action) {
        // What a warning has drawn later is part of it.
        Runnable task = Fx.warns() ? () -> Fx.warning(action) : action;
        TASKS.add(new Task(level, level.getGameTime() + ticks, task));
    }

    private static void tick(ServerLevel level) {
        List<Task> due = new ArrayList<>();
        for (Iterator<Task> all = TASKS.iterator(); all.hasNext(); ) {
            Task task = all.next();
            if (task.level == level && task.at <= level.getGameTime()) {
                due.add(task);
                all.remove();
            }
        }
        due.forEach(task -> task.action.run());
    }
}
