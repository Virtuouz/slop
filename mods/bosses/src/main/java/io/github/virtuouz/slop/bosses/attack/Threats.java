package io.github.virtuouz.slop.bosses.attack;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** How long ago an attack was last meant for each of those in a fight, so that nobody is left out. */
final class Threats {
    /** In ticks. */
    static final int EVERY = 5;

    private final Map<UUID, Integer> waits = new HashMap<>();

    /** Every so many ticks. Whoever is new waits from now on. */
    void look(List<? extends Entity> there) {
        waits.keySet().retainAll(there.stream().map(Entity::getUUID).toList());
        there.forEach(one -> waits.merge(one.getUUID(), EVERY, Integer::sum));
    }

    void meant(Entity one) {
        waits.computeIfPresent(one.getUUID(), (id, wait) -> 0);
    }

    int waits(Entity one) {
        return waits.getOrDefault(one.getUUID(), 0);
    }

    /** Who has waited longest, of several the first in the list. */
    @Nullable
    <E extends Entity> E longest(List<E> among) {
        // max() would take the last of several.
        return among.stream()
                .min(Comparator.comparingInt((E one) -> -waits(one)))
                .orElse(null);
    }

    void clear() {
        waits.clear();
    }
}
