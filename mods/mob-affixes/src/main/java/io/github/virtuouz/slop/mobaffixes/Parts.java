package io.github.virtuouz.slop.mobaffixes;

import io.github.virtuouz.slop.core.api.perf.Perf;

/** The larger parts of this mod. For {@code /slop perf}. */
public final class Parts {
    public static final Perf.Part KEYWORDS = part("keywords");
    public static final Perf.Part TITLE_MOVES = part("title moves");
    public static final Perf.Part ABILITIES = part("abilities");
    public static final Perf.Part SPELLS = part("spells and delayed hits");
    public static final Perf.Part TARGETS = part("target choice");
    public static final Perf.Part BOSS_FIGHT = part("boss fight records");
    public static final Perf.Part BOSS_BARS = part("boss bars");
    public static final Perf.Part BODIES = part("bodies");
    public static final Perf.Part SIZES = part("size and trampling");
    public static final Perf.Part HITBOXES = part("hitboxes");
    public static final Perf.Part PARTICLES = part("tier particles");
    public static final Perf.Part APPEARING = part("appearing");
    public static final Perf.Part DAMAGE = part("damage hooks");
    public static final Perf.Part WEBS = part("temporary webs");
    public static final Perf.Part NETWORK = part("network");

    private Parts() {}

    private static Perf.Part part(String name) {
        return Perf.part(SlopMobAffixes.MOD_ID, name);
    }
}
