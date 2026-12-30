package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.combat.RollDashes;
import net.minecraft.server.level.ServerPlayer;

/** Lets an engine fold the winning post-roll stride into its own movement. */
@FunctionalInterface
public interface RollMotion {
    enum Result {
        /** No move owns this swing. Use the usual dash. */
        DEFAULT,
        /** The move owns the step but cannot use the offer. Spend nothing. */
        DECLINED,
        /** The move took the distance. Notify the winning stride once. */
        TAKEN
    }

    /** Blocks already account for the target gap. */
    Result offer(ServerPlayer player, double blocks);

    /** Call just after signalling a paid roll. Applies only to its first swing. */
    static void route(ServerPlayer player, RollMotion motion) {
        RollDashes.route(player, motion);
    }
}
