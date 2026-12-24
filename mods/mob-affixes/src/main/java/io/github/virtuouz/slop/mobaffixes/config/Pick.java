package io.github.virtuouz.slop.mobaffixes.config;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/** Whom a boss's move is aimed at, as a {@code <move>_picks} setting. */
public enum Pick {
    /** The one the boss is fighting. */
    MAIN,
    /** The one farthest away. */
    FARTHEST,
    /** A random player who isn't the one the boss is fighting. */
    OTHER,
    /** Where the most players are caught. */
    CLUSTER,
    /** Someone the boss has marked: cursed, in silk, looking at it. */
    MARKED,
    /** Every player in range. A move that can't be split takes the main one of them. */
    ALL;

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    static Optional<Pick> of(String word) {
        return Arrays.stream(values()).filter(pick -> pick.word().equals(word)).findFirst();
    }

    static String words() {
        return Arrays.stream(values()).map(Pick::word).collect(Collectors.joining(", "));
    }
}
