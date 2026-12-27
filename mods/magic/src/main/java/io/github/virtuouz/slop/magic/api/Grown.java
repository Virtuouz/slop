package io.github.virtuouz.slop.magic.api;

import java.util.Set;

/**
 * How strong a spell is this time, and which of its numbers that changes.
 *
 * @param strength 1 for a clean cast with crafted items
 */
public record Grown(Set<Grows> grows, double strength) {
    public Grown {
        grows = Set.copyOf(grows);
    }

    /** The number as it is this time: multiplied if the spell grows in this, else as written. */
    public double of(Grows sort, double value) {
        return grows.contains(sort) ? value * strength : value;
    }

    public int ticks(double seconds) {
        return (int) Math.round(of(Grows.TIME, seconds) * 20);
    }
}
