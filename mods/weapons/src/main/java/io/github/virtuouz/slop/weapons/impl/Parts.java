package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.weapons.SlopWeapons;

/** The larger parts of this mod. For {@code /slop perf}. */
public final class Parts {
    public static final Perf.Part EFFECTS = part("weapon effects");
    public static final Perf.Part GEMS = part("gems");
    public static final Perf.Part SETTINGS = part("settings sync");

    private Parts() {}

    private static Perf.Part part(String name) {
        return Perf.part(SlopWeapons.MOD_ID, name);
    }
}
