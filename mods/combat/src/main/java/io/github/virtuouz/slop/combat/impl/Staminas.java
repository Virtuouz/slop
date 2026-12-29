package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.impl.net.StaminaMessage;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Everyone's stamina, and keeping each player's bar up to date. */
public final class Staminas {
    // Kept until the server stops, so that leaving, dying or changing worlds refills nothing.
    private static final Map<UUID, StaminaPool> POOLS = new HashMap<>();
    private static final Map<UUID, StaminaMessage> SENT = new HashMap<>();

    private Staminas() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.STAMINA.server(
                        server -> server.getPlayerList().getPlayers().forEach(Staminas::sync)));
        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> SENT.remove(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            POOLS.clear();
            SENT.clear();
        });
    }

    public static double get(ServerPlayer player) {
        CombatConfig config = CombatConfig.get();
        StaminaPool pool = POOLS.get(player.getUUID());
        if (pool == null || player.isCreative()) {
            return config.staminaMax();
        }
        return pool.get(
                player.server.getTickCount(),
                config.staminaMax(),
                config.perTick(),
                config.delayTicks());
    }

    public static boolean spend(ServerPlayer player, double cost) {
        if (player.isCreative()) {
            return true;
        }
        CombatConfig config = CombatConfig.get();
        return POOLS.computeIfAbsent(player.getUUID(), id -> new StaminaPool())
                .spend(
                        player.server.getTickCount(),
                        cost,
                        config.staminaMax(),
                        config.perTick(),
                        config.delayTicks(),
                        ArmorWeight.of(player).staminaDelay());
    }

    private static void sync(ServerPlayer player) {
        var stack = player.getUseItem();
        if (stack.getItem() instanceof DrawnBow bow
                && player.getTicksUsingItem() > bow.drawTicks(stack, player.registryAccess())
                && !spend(player, 1)) {
            player.stopUsingItem();
        }
        CombatConfig config = CombatConfig.get();
        StaminaMessage now =
                new StaminaMessage(
                        (float) get(player),
                        (float) config.staminaMax(),
                        (float) config.heavyCost(),
                        config.holdTicks());
        if (!now.equals(SENT.get(player.getUUID()))
                && ServerPlayNetworking.canSend(player, StaminaMessage.TYPE)) {
            ServerPlayNetworking.send(player, now);
            SENT.put(player.getUUID(), now);
        }
    }
}
