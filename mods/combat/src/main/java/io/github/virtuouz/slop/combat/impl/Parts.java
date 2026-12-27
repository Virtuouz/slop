package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.core.api.perf.Perf;

/** The larger parts of this mod. For {@code /slop perf}. */
public final class Parts {
    public static final Perf.Part SWINGS = part("swings and hits");
    public static final Perf.Part STRIKES = part("hits of moves");
    public static final Perf.Part ROLLS = part("rolls");
    public static final Perf.Part BLOCKS = part("blocks");
    public static final Perf.Part STAMINA = part("stamina");
    public static final Perf.Part WEIGHT = part("armor weight");
    public static final Perf.Part STAGGER = part("stagger bars");
    public static final Perf.Part SHOWS = part("moves shown to others");

    private Parts() {}

    private static Perf.Part part(String name) {
        return Perf.part(SlopCombat.MOD_ID, name);
    }
}
