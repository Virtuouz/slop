package io.github.virtuouz.slop.core.api.memory;

/**
 * What is remembered of one thing.
 *
 * @param count how often it happened, 0 if never
 * @param first the game time, in ticks, it first happened, or -1 if never
 * @param last the game time it last happened, or -1 if never
 */
public record Fact(long count, long first, long last) {
    public static final Fact NEVER = new Fact(0, -1, -1);

    public boolean happened() {
        return count > 0;
    }
}
