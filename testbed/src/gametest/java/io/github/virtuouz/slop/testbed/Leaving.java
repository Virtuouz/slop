package io.github.virtuouz.slop.testbed;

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
        player.connection.onDisconnect(new DisconnectionDetails(Component.literal("gone")));
    }
}
