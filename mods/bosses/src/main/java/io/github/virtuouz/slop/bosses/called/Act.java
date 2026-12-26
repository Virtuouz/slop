package io.github.virtuouz.slop.bosses.called;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** What a called creature does to a player it has reached, with its numbers. See {@link Acts}. */
public interface Act {
    ResourceLocation type();

    Doing start(CalledCreature creature);

    /** What one creature remembers of it. */
    interface Doing {
        /**
         * Called in each tick in which it has someone.
         *
         * @return whether it is busy with it, and so stays where it is
         */
        boolean tick(ServerPlayer prey);

        /** It turns to somebody else, or is gone. */
        default void stopped() {}
    }
}
