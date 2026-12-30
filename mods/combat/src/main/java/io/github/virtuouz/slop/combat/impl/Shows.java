package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.impl.net.ActionMessage;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * Tells players' games what they can't see by themselves of a weapon's block: that another player
 * has one up, and that one was perfect, also the player's own.
 */
public final class Shows {
    // Whose block the others were last told is up.
    private static final Set<UUID> UP = new HashSet<>();

    private Shows() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.SHOWS.server(
                        server -> server.getPlayerList().getPlayers().forEach(Shows::tick)));
        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> UP.remove(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> UP.clear());
        // Someone who only now comes near a blocking player.
        EntityTrackingEvents.START_TRACKING.register((entity, watcher) -> {
            if (entity instanceof ServerPlayer player
                    && Blocks.isUp(player)
                    && ServerPlayNetworking.canSend(watcher, ActionMessage.TYPE)) {
                ServerPlayNetworking.send(watcher, block(player, true));
            }
        });
        CombatSignals.PERFECT_BLOCK.register((defender, source, prevented) -> {
            if (defender instanceof ServerPlayer player)
                impact(
                        player,
                        Blocks.isUp(player) ? ActionMessage.PERFECT : ActionMessage.SHIELD_PERFECT,
                        0);
        });
    }

    static void impact(ServerPlayer player, int kind, float prevented) {
        ActionMessage message =
                new ActionMessage(
                        player.getId(), kind, BlockRules.heavy(prevented) ? 1 : 0, 0, 0, 0);
        ActionMessage.showOthers(player, message);
        if (ServerPlayNetworking.canSend(player, ActionMessage.TYPE))
            ServerPlayNetworking.send(player, message);
    }

    private static void tick(ServerPlayer player) {
        boolean up = Blocks.isUp(player);
        if (up ? UP.add(player.getUUID()) : UP.remove(player.getUUID())) {
            ActionMessage.showOthers(player, block(player, up));
        }
    }

    private static ActionMessage block(ServerPlayer player, boolean up) {
        return new ActionMessage(player.getId(), ActionMessage.BLOCK, up ? 1 : 0, 0, 0, 0);
    }
}
