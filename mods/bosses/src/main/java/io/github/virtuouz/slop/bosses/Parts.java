package io.github.virtuouz.slop.bosses;

import io.github.virtuouz.slop.core.api.perf.Perf;

/** The larger parts of this mod. For {@code /slop perf}. */
public final class Parts {
    public static final Perf.Part ARENA_RESET = part("arena reset");
    public static final Perf.Part FIELDS = part("force fields");
    public static final Perf.Part SCENES = part("scenes");
    public static final Perf.Part FOLLOWERS = part("followers");
    public static final Perf.Part CALLED = part("called creatures");
    public static final Perf.Part PLACED = part("placed blocks");
    public static final Perf.Part PILLARS = part("flame pillars");
    public static final Perf.Part SPELLS = part("nun spells");
    public static final Perf.Part ATTACKS = part("boss attacks");
    public static final Perf.Part SHATTER = part("island breaking");
    public static final Perf.Part LARGE = part("large entity search");

    private Parts() {}

    private static Perf.Part part(String name) {
        return Perf.part(SlopBosses.MOD_ID, name);
    }
}
