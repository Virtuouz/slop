package io.github.virtuouz.slop.combat.client.ability;

import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.ability.AbilityMessage;
import io.github.virtuouz.slop.combat.impl.ability.Cooldowns;
import io.github.virtuouz.slop.combat.impl.ability.Grants;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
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
        var player = Minecraft.getInstance().player;
        if (player == null) return 0;
        var data = AbilityData.ability(player.registryAccess(), ability).orElse(null);
        if (data == null || data.charges() == 1 && data.killWindow() == 0) return waitFor(ability);
        if (data.killWindow() > 0 && !Grants.active(player, ability)) return 1;
        int first = Integer.MAX_VALUE;
        for (int i = 0; i < data.charges(); i++) {
            first = Math.min(first, waitFor(Cooldowns.key(ability, i)));
        }
        return first;
    }

    static int waitFor(ResourceLocation key) {
        Rest rest = RESTING.get(key);
        return rest == null ? 0 : (int) Math.max(0, rest.ready - ticks);
    }

    public static int whole(ResourceLocation ability) {
        var player = Minecraft.getInstance().player;
        if (player == null) return 1;
        var data = AbilityData.ability(player.registryAccess(), ability).orElse(null);
        if (data == null || data.charges() == 1 && data.killWindow() == 0) {
            Rest rest = RESTING.get(ability);
            return rest == null || rest.ready <= ticks ? 0 : rest.whole;
        }
        return data.killWindow() > 0 && !Grants.active(player, ability)
                ? 1
                : Math.max(1, data.cooldownTicks());
    }

    /** Ticks for which the abilities of this kind of weapon are still shut after another one's. */
    public static int lock(ResourceLocation kind) {
        return spared.filter(kind::equals).isPresent() ? 0 : (int) Math.max(0, lockUntil - ticks);
    }
}
