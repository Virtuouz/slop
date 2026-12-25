package io.github.virtuouz.slop.core.api.perf;

import io.github.virtuouz.slop.core.impl.perf.Recorder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * What each mod costs. A mod names its larger parts once and wraps their work in them:
 *
 * <pre>{@code
 * private static final Perf.Part PERF = Perf.part(MOD_ID, "target choice");
 *
 * PERF.enter();
 * try {
 *     ...
 * } finally {
 *     PERF.exit();
 * }
 * }</pre>
 *
 * <p>Nothing is measured until {@code /slop perf start}; until then a call reads one field. A part
 * entered inside another gets its own time, which the outer one then doesn't count. Any thread may
 * use a part.
 *
 * <p>Mods that don't use the core reach the same parts through the object share: see {@code
 * slop_core:perf}, a {@code BiConsumer<String, Boolean>} that takes {@code "mod_id/part"} and
 * whether the part is entered or left.
 */
public final class Perf {
    /** What is counted besides time. It doesn't depend on the machine, so tests can bound it. */
    public enum Work {
        /** Asking a world for the entities in a box. */
        ENTITY_SEARCHES,
        /** The entities those searches gave back. */
        ENTITIES_FOUND,
        /** Paths computed. */
        PATHS
    }

    public static final class Part {
        private final String mod;
        private final String name;

        private Part(String mod, String name) {
            this.mod = mod;
            this.name = name;
        }

        public String mod() {
            return mod;
        }

        public String name() {
            return name;
        }

        public void enter() {
            if (Recorder.on) {
                Recorder.enter(this);
            }
        }

        public void exit() {
            if (Recorder.on) {
                Recorder.exit(this);
            }
        }

        public void count(Work work, long amount) {
            if (Recorder.on) {
                Recorder.count(this, work, amount);
            }
        }

        /** The same tick listener, measured as this part. */
        public ServerTickEvents.EndWorldTick world(ServerTickEvents.EndWorldTick tick) {
            return level -> {
                enter();
                try {
                    tick.onEndTick(level);
                } finally {
                    exit();
                }
            };
        }

        /** The same tick listener, measured as this part. */
        public ServerTickEvents.EndTick server(ServerTickEvents.EndTick tick) {
            return server -> {
                enter();
                try {
                    tick.onEndTick(server);
                } finally {
                    exit();
                }
            };
        }
    }

    private Perf() {}

    /** The part of this name, made once. */
    public static Part part(String mod, String name) {
        return Recorder.part(mod + "/" + name, () -> new Part(mod, name));
    }

    public static boolean isOn() {
        return Recorder.on;
    }
}
