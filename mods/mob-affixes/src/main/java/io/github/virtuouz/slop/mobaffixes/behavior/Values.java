package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;

/** A keyword's numbers, read from the config each time so reloads apply. */
public record Values(Keyword keyword, double growth) {
    public Values(Keyword keyword) {
        this(keyword, 1);
    }

    /** Distances of a boss's moves come back grown with the boss. */
    public double get(String name) {
        double value = SlopMobAffixes.CONFIG.get().value(keyword, name);
        return Reach.grows(keyword, name) ? value * growth : value;
    }

    public int whole(String name) {
        return (int) Math.round(get(name));
    }

    /** A value in seconds as game ticks. A warning is never too short to get away in. */
    public int ticks(String name) {
        return Math.max((int) Math.round(get(name) * 20), Reach.leastTicks(this, name));
    }
}
