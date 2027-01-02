package io.github.virtuouz.slop.combat.impl.weapon.chainaxe;

import java.util.UUID;

/** Repeated strikes on the first body keep their force. Transfers keep the full pull. */
final class Crowd {
    private UUID first;
    private int last;

    double bite(UUID victim, int tick) {
        if (first == null || tick - last > 60) first = victim;
        last = tick;
        return first.equals(victim) ? 1 : .55;
    }
}
