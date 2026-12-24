package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.api.score.Tiers;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The tiers a request allows, both ends included. */
public record TierRange(int min, int max) {
    private static final Pattern TEXT = Pattern.compile("([1-5])(?:-([1-5]))?");

    public static boolean isValid(int min, int max) {
        return min >= 1 && min <= max && max <= Tiers.COUNT;
    }

    /** Reads {@code 4} or {@code 4-5}. */
    public static Optional<TierRange> parse(String text) {
        Matcher matcher = TEXT.matcher(text);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        int min = Integer.parseInt(matcher.group(1));
        int max = matcher.group(2) == null ? min : Integer.parseInt(matcher.group(2));
        return isValid(min, max) ? Optional.of(new TierRange(min, max)) : Optional.empty();
    }
}
