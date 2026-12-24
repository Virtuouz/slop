package io.github.virtuouz.slop.combat.api;

import io.github.virtuouz.slop.combat.impl.Staminas;
import net.minecraft.server.level.ServerPlayer;

/**
 * A player's stamina, which heavy attacks cost. It lives on the server only: it comes back on its
 * own a moment after it was last used, and nothing else refills it.
 */
public final class Stamina {
    private Stamina() {}

    /** What the player has now. In creative mode always the maximum. */
    public static double get(ServerPlayer player) {
        return Staminas.get(player);
    }

    /**
     * Takes {@code cost} from the player. Returns false, and takes nothing, if there isn't enough.
     * In creative mode it takes nothing and returns true.
     */
    public static boolean spend(ServerPlayer player, double cost) {
        return Staminas.spend(player, cost);
    }
}
