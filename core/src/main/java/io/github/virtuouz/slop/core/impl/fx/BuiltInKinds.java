package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.FxKinds;

/** The kinds the core brings. */
public final class BuiltInKinds {
    public static final String BURST = "slop_core:burst";
    public static final String RING = "slop_core:ring";
    public static final String DISC = "slop_core:disc";
    public static final String MARK = "slop_core:mark";
    public static final String RUBBLE = "slop_core:rubble";
    public static final String FIRE = "slop_core:fire";
    public static final String FLAME_SHEET = "slop_core:flame_sheet";
    public static final String SPARKS = "slop_core:sparks";
    private static boolean done;

    private BuiltInKinds() {}

    public static synchronized void register() {
        if (!done) {
            done = true;
            FxKinds.register(BURST, BurstPlan::read);
            FxKinds.register(RING, p -> p.has("radius") ? RoundPlan.wave(p) : RingPlan.read(p));
            FxKinds.register(DISC, RoundPlan::disc);
            FxKinds.register(MARK, MarkPlan::read);
            FxKinds.register(RUBBLE, RubblePlan::read);
            FxKinds.register(FIRE, FirePlan::read);
            FxKinds.register(FLAME_SHEET, FlamePlan::read);
            FxKinds.register(SPARKS, SparksPlan::read);
        }
    }
}
