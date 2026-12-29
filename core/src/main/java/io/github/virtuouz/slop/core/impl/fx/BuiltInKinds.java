package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.FxKinds;

/** The kinds the core brings. */
public final class BuiltInKinds {
    public static final String RING = "slop_core:ring";
    public static final String FIRE = "slop_core:fire";
    public static final String FLAME_SHEET = "slop_core:flame_sheet";
    private static boolean done;

    private BuiltInKinds() {}

    public static synchronized void register() {
        if (!done) {
            done = true;
            FxKinds.register(RING, RingPlan::read);
            FxKinds.register(FIRE, FirePlan::read);
            FxKinds.register(FLAME_SHEET, FlamePlan::read);
        }
    }
}
