package io.github.virtuouz.slop.bosses.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * After a hit, nothing hurts an entity for a moment, whoever strikes. This gives each attacker that
 * pause for themselves, so that nobody's blow is in the way of another's. What a player owns or has
 * shot counts as theirs, and all that nobody dealt, such as fire, has one pause together.
 *
 * <p>The entity's own pause is always that of whoever hurt it last. The others wait here, no longer
 * than they last.
 */
final class HitPauses {
    private static final Pause NONE = new Pause(0, 0);

    private final Map<UUID, Waiting> others = new HashMap<>();
    @Nullable private UUID last;

    /**
     * @param left ticks, as the entity counts them
     * @param hurt how much the hit took that began it: a stronger one still does the difference
     */
    record Pause(int left, float hurt) {}

    private record Waiting(int until, float hurt) {}

    /**
     * Someone strikes.
     *
     * @param attacker the player whose hit it is, or null
     * @param now a count of ticks
     * @param left the entity's pause as it is now, and {@code hurt} what began it
     * @return the pause that it has from this one's hits
     */
    Pause turnTo(@Nullable UUID attacker, int now, int left, float hurt) {
        if (Objects.equals(attacker, last)) {
            return new Pause(left, hurt);
        }
        others.values().removeIf(one -> one.until <= now);
        if (left > 0) {
            others.put(last, new Waiting(now + left, hurt));
        }
        last = attacker;
        Waiting own = others.remove(attacker);
        return own == null ? NONE : new Pause(own.until - now, own.hurt);
    }

    void clear() {
        others.clear();
        last = null;
    }

    /** How many wait here, besides the one who struck last. */
    int size() {
        return others.size();
    }
}
