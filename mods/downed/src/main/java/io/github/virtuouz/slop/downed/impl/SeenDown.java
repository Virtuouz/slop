package io.github.virtuouz.slop.downed.impl;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who is down, as far as this player's game was told. In common code, as what both sides share asks
 * for it. Filled and emptied by the client part.
 */
public final class SeenDown {
    /**
     * @param left seconds
     * @param whole seconds it was at the start
     * @param done how much of the way up is done, from 0 to 1
     * @param takes seconds the way up takes, 0 if nobody helps
     * @param helpers their names
     * @param at when this game heard of it, in its own ticks
     */
    public record Seen(
            float left, float whole, float done, float takes, List<String> helpers, long at) {
        /** The bleeding stands still while somebody else helps. */
        public boolean paused() {
            return !helpers.isEmpty();
        }
    }

    private static final Map<UUID, Seen> ALL = new ConcurrentHashMap<>();

    private SeenDown() {}

    public static Map<UUID, Seen> all() {
        return ALL;
    }
}
