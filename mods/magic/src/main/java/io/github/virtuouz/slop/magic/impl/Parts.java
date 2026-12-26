package io.github.virtuouz.slop.magic.impl;

import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.magic.SlopMagic;

/** The larger parts of this mod. For {@code /slop perf}. */
public final class Parts {
    public static final Perf.Part CASTING = Perf.part(SlopMagic.MOD_ID, "tracing and casting");
    public static final Perf.Part MISSILES = Perf.part(SlopMagic.MOD_ID, "bolts in flight");
    public static final Perf.Part SETTINGS = Perf.part(SlopMagic.MOD_ID, "settings for players");

    private Parts() {}
}
