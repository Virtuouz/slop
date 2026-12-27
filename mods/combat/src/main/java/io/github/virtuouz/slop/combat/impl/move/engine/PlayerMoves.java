package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import net.minecraft.server.level.ServerPlayer;

/**
 * From a player's keys to moves. A stub: no weapon asks for a move yet, so every input is refused
 * and today's swings go on as they are.
 */
public final class PlayerMoves {
    private PlayerMoves() {}

    /**
     * A player's game sent something. Its number was already checked.
     *
     * @return whether it was taken
     */
    public static boolean input(ServerPlayer player, InputMessage message) {
        return false;
    }
}
