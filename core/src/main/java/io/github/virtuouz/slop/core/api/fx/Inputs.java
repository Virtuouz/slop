package io.github.virtuouz.slop.core.api.fx;

import java.util.Set;

/** What the numbers of an effect can follow, by name. See {@code docs/effects.md}. */
@FunctionalInterface
public interface Inputs {
    /** The names every effect has. Those of its {@code values} come on top. */
    Set<String> BUILT_IN =
            Set.of(
                    "age",
                    "start",
                    "end",
                    "life",
                    "left",
                    "strength",
                    "time",
                    "distance",
                    "day",
                    "health",
                    "speed",
                    "hurt");

    /** 0 for a name nobody knows. */
    float get(String name);
}
