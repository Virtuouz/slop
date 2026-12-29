package io.github.virtuouz.slop.vigils.fire;

import io.github.virtuouz.slop.core.api.event.WorldEvents;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Puts out every fire of a dimension while an event such as the blood moon runs there. It asks
 * instead of listening, as nobody tells of an event that went on over a restart.
 */
public final class BloodMoon {
    private static final int EVERY = 20;
    private static final Perf.Part PERF = Perf.part(SlopVigils.MOD_ID, "fires");
    private static final Set<ResourceKey<Level>> OVER = new HashSet<>();

    private BloodMoon() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(
                PERF.server(server -> {
                    if (server.getTickCount() % EVERY == 0) {
                        server.getAllLevels().forEach(BloodMoon::look);
                    }
                }));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> OVER.clear());
    }

    /** Whether the fires of this level are out. */
    static boolean isOver(ServerLevel level) {
        // A journey can end between dusk and the next refresh of the blocks.
        return SlopVigils.CONFIG.get().outDuring().stream()
                .anyMatch(event -> WorldEvents.running(level, event));
    }

    private static void look(ServerLevel level) {
        boolean now = isOver(level);
        if (now ? OVER.add(level.dimension()) : OVER.remove(level.dimension())) {
            refresh(level.getServer(), level);
        }
    }

    // Those that aren't loaded look for themselves once they are.
    private static void refresh(MinecraftServer server, ServerLevel level) {
        for (Fire fire : Fires.of(server).all()) {
            if (fire.at().dimension() == level.dimension() && level.isLoaded(fire.at().pos())) {
                Vigil.refresh(level, fire.at().pos());
            }
        }
    }
}
