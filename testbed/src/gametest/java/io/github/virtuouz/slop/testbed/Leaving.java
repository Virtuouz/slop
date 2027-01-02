package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.impl.networking.server.ServerNetworkingImpl;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Takes a test's player out the way a real one leaves. Taken off the list only, they'd stay in
 * memory with their progress, because every mod clears its own state when a player disconnects.
 */
final class Leaving {
    private Leaving() {}

    static void leave(ServerPlayer player) {
        // A lost connection tells the mods first. Nothing closes the connection of a test's player,
        // so that has to happen here.
        ServerNetworkingImpl.getAddon(player.connection).handleDisconnect();
        player.connection.onDisconnect(new DisconnectionDetails(Component.literal("gone")));
    }
}
