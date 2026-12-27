package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** What a player's blade does to whom it meets. A stub: it hurts nobody yet. */
public final class PlayerStrikes {
    private PlayerStrikes() {}

    /** Whether a player's blade may meet this at all. */
    public static boolean aims(ServerPlayer player, Entity target) {
        return Targets.sweptUp(player, target);
    }

    /**
     * Guard, roll, the damage of the hand that struck, and what a hit sets off, which counts by
     * {@link Graph.Blow#share}. Returns whether it hurt.
     */
    public static boolean strike(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        return false;
    }
}
