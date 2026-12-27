package io.github.virtuouz.slop.combat.client.move;

import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.core.api.combat.MoveView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * What everybody nearby does, as this player's game knows it. The network part fills it; poses,
 * trails and the camera only read. Nothing fills it yet. Only on the game's main thread.
 */
public final class ClientRuns {
    private static final Map<Integer, Seen> RUNS = new HashMap<>();
    private static final List<Consumer<ContactMessage>> LISTENERS = new ArrayList<>();
    private static long ticks;

    private ClientRuns() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!client.isPaused()) {
                ticks++;
                RUNS.entrySet()
                        .removeIf(entry -> !go(client.level, entry.getKey(), entry.getValue()));
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(RUNS::clear));
        MoveView.provide(entity -> Optional.ofNullable(RUNS.get(entity.getId())));
    }

    /** The same turning and the same leaps as on the server. False if the body is gone. */
    private static boolean go(@Nullable ClientLevel level, int entity, Seen seen) {
        if (level == null || !(level.getEntity(entity) instanceof LivingEntity body)) {
            return false;
        }
        Stand last = seen.stand();
        Stand next = Travel.turned(seen.run(), last, Travel.stand(body), ticks);
        if (Travel.leapt(body, last)) {
            seen.leapt(next, ticks);
        } else {
            seen.moved(next, ticks);
        }
        return true;
    }

    /** The clock that the runs here count by: the tick that ended last. */
    public static long now() {
        return ticks;
    }

    /** What an entity does, with a short past for trails. {@link Seen#now} is what is drawn. */
    @Nullable
    public static Seen of(int entity) {
        return RUNS.get(entity);
    }

    /**
     * What an entity does now, as the server says.
     *
     * @param stand where it stands and which way its blows go
     */
    public static void set(int entity, Run run, Stand stand) {
        Seen seen = RUNS.get(entity);
        if (seen == null) {
            RUNS.put(entity, new Seen(run, stand, ticks));
        } else {
            seen.follow(run);
        }
    }

    /** It does nothing any more. */
    public static void end(int entity) {
        RUNS.remove(entity);
    }

    /** Hears of every contact that the server confirms. */
    public static void onContact(Consumer<ContactMessage> listener) {
        LISTENERS.add(listener);
    }

    public static void met(ContactMessage message) {
        LISTENERS.forEach(listener -> listener.accept(message));
    }
}
