package io.github.virtuouz.slop.combat.client.move;

import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import org.jetbrains.annotations.Nullable;

/**
 * What everybody nearby does, as this player's game knows it. The network part fills it; poses,
 * trails and the camera only read. Nothing fills it yet. Only on the game's main thread.
 */
public final class ClientRuns {
    private static final Map<Integer, Run> RUNS = new HashMap<>();
    private static final List<Consumer<ContactMessage>> LISTENERS = new ArrayList<>();
    private static long ticks;

    private ClientRuns() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!client.isPaused()) {
                ticks++;
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(RUNS::clear));
    }

    /**
     * The clock that the runs here count by.
     *
     * @param partial how much of the next tick has passed
     */
    public static double now(float partial) {
        return ticks + partial;
    }

    @Nullable
    public static Run of(int entity) {
        return RUNS.get(entity);
    }

    /** Takes the place of what the entity did before. Null: it does nothing any more. */
    public static void set(int entity, @Nullable Run run) {
        if (run == null) {
            RUNS.remove(entity);
        } else {
            RUNS.put(entity, run);
        }
    }

    /** Hears of every contact that the server confirms. */
    public static void onContact(Consumer<ContactMessage> listener) {
        LISTENERS.add(listener);
    }

    public static void met(ContactMessage message) {
        LISTENERS.forEach(listener -> listener.accept(message));
    }
}
