package io.github.virtuouz.slop.downed.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * One way to get up, such as a friend's hand or an item. It says how long it takes, what it needs
 * and what it costs; the mod counts the time, shows it and breaks it off. Register it with {@link
 * GettingUp#register}.
 */
public interface Way {
    /**
     * Somebody going this way.
     *
     * @param down who is to get up
     * @param helper who does it, the same player if they do it themselves
     * @param with what they hold for it, which may be empty. It is the stack itself, not a copy
     */
    record Attempt(ServerPlayer down, ServerPlayer helper, ItemStack with) {
        public boolean alone() {
            return down == helper;
        }
    }

    /** How long it takes, in ticks. With 0 they are up at once. */
    int ticks(Attempt attempt);

    /** How much of their health they get up with, above 0 up to 1. */
    float health(Attempt attempt);

    /** Whether it can be begun, and in each tick whether it can go on. */
    default boolean possible(Attempt attempt) {
        return true;
    }

    /** Whether it has to be begun again after a hit on either of the two. */
    default boolean brokenByHits() {
        return true;
    }

    /**
     * Takes what it costs, just before they get up.
     *
     * @return false if it can't be paid; they stay down
     */
    default boolean pay(Attempt attempt) {
        return true;
    }
}
