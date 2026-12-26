package io.github.virtuouz.slop.bosses.called;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** How a called creature gets to a player, with its numbers. See {@link Moves}. */
public interface Move {
    ResourceLocation type();

    /** For one creature, which may change it first, as to let it float. */
    Steps start(CalledCreature creature);

    /** What it remembers of its way. */
    interface Steps {
        /** Called in each tick in which it is on its way. */
        void towards(ServerPlayer prey);

        /** Called instead while it stays where it is. */
        void stop();
    }
}
