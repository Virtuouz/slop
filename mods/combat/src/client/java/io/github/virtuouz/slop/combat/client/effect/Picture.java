package io.github.virtuouz.slop.combat.client.effect;

import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import net.minecraft.world.entity.player.Player;

/**
 * What the effects need of whoever draws a player's move. The poses provide it. Until they do, a
 * picture shows the run as it is, and nothing holds it.
 */
public interface Picture {
    /** The moment of the run that is drawn now, a little late while a hit holds the weapon. */
    default double time(Player player, float partial) {
        return ClientRuns.now() - 1 + partial;
    }

    /**
     * The weapon met something, which holds it for a moment. Only the picture waits.
     *
     * @param at when it did, in ticks since the start of the node
     * @param amount duration in game ticks
     */
    default void hold(Player player, double at, double amount) {}
}
