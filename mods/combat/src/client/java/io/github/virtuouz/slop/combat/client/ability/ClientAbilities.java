package io.github.virtuouz.slop.combat.client.ability;

import io.github.virtuouz.slop.combat.impl.ability.AbilityMessage;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.resources.ResourceLocation;

/**
 * What the server said about this player's abilities: which rest, and the lock after the last one.
 * This game counts the ticks down itself. Only on the game's main thread.
 */
public final class ClientAbilities {
    private record Rest(long ready, int whole) {}

    private static final Map<ResourceLocation, Rest> RESTING = new HashMap<>();
    private static long ticks;
    private static long lockUntil;
    private static Optional<ResourceLocation> spared = Optional.empty();

    private ClientAbilities() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                AbilityMessage.TYPE, (message, context) -> told(message));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level != null && !client.isPaused()) {
                ticks++;
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            RESTING.clear();
            lockUntil = 0;
            spared = Optional.empty();
        });
    }

    private static void told(AbilityMessage message) {
        RESTING.clear();
        for (AbilityMessage.Resting one : message.resting()) {
            RESTING.put(one.ability(), new Rest(ticks + one.left(), one.whole()));
        }
        lockUntil = ticks + message.lock();
        spared = message.spared();
    }

    /** Ticks until the ability is ready again, 0 if it is. */
    public static int left(ResourceLocation ability) {
        Rest rest = RESTING.get(ability);
        return rest == null ? 0 : (int) Math.max(0, rest.ready - ticks);
    }

    /** Ticks of its whole cooldown as it began, or 0 if it doesn't rest. */
    public static int whole(ResourceLocation ability) {
        Rest rest = RESTING.get(ability);
        return rest == null || rest.ready <= ticks ? 0 : rest.whole;
    }

    /** Ticks for which the abilities of this kind of weapon are still shut after another one's. */
    public static int lock(ResourceLocation kind) {
        return spared.filter(kind::equals).isPresent() ? 0 : (int) Math.max(0, lockUntil - ticks);
    }
}
