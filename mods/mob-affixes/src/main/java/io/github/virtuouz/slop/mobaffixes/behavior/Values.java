package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;

/** A keyword's numbers, read from the config each time so reloads apply. */
public record Values(Keyword keyword) {
    public double get(String name) {
        return SlopMobAffixes.CONFIG.get().value(keyword, name);
    }

    public int whole(String name) {
        return (int) Math.round(get(name));
    }

    /** A value in seconds as game ticks. */
    public int ticks(String name) {
        return (int) Math.round(get(name) * 20);
    }
}
