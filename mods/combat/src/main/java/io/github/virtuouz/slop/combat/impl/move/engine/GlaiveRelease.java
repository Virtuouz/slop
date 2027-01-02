package io.github.virtuouz.slop.combat.impl.move.engine;

import net.minecraft.server.level.ServerPlayer;

/** The charge's key-up packet already owns a server clock. Never take client elapsed time. */
public final class GlaiveRelease {
    private GlaiveRelease() {}

    public static double at(ServerPlayer player) {
        return PlayerMoves.state(player).release;
    }
}
