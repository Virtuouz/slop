package io.github.virtuouz.slop.combat.client.camera;

import java.util.Comparator;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** Distances are to the near edge of the body. */
record LockRules(int id, double alignment, double distanceSquared) {
    static final int RANGE = 32;

    static final int RELEASE_DEGREES = 25;

    /** See more of a giant from afar, its feet up close, and the underside of a flier. */
    static double aimHeight(double height, double eye, double distance) {
        return Math.clamp(
                eye + distance * .6,
                Math.min(.4, height * .3),
                height * Math.clamp(.62 + (height - 3) * .02, .62, .9));
    }

    boolean inView() {
        return alignment >= Math.cos(Math.PI / 4) && distanceSquared <= RANGE * RANGE;
    }

    @Nullable
    static LockRules choose(List<LockRules> visible) {
        return visible.stream()
                .filter(LockRules::inView)
                .min(
                        Comparator.comparingDouble(LockRules::alignment)
                                .reversed()
                                .thenComparingDouble(LockRules::distanceSquared)
                                .thenComparingInt(LockRules::id))
                .orElse(null);
    }

    /** Screen offsets from the mark, in units of half the screen height. */
    record Offset(int id, double x, double y) {
        private double cost(int right, int up) {
            double along = right * x + up * y;
            double across = right * y - up * x;
            return along > .001 ? along + 4 * across * across / along : Double.POSITIVE_INFINITY;
        }
    }

    @Nullable
    static Offset switchTo(List<Offset> others, int right, int up) {
        boolean auto = right == 0 && up == 0;
        int horizontal = auto ? 1 : right;
        Offset next =
                others.stream()
                        .filter(o -> Double.isFinite(o.cost(horizontal, up)))
                        .min(
                                Comparator.<Offset>comparingDouble(o -> o.cost(horizontal, up))
                                        .thenComparingInt(Offset::id))
                        .orElse(null);
        if (next != null || !auto) {
            return next;
        }
        return others.stream()
                .min(
                        Comparator.comparingDouble(Offset::x)
                                .thenComparingDouble(Offset::y)
                                .thenComparingInt(Offset::id))
                .orElse(null);
    }

    static boolean keep(boolean valid, double distanceSquared, int blindTicks, double manualTurn) {
        return valid
                && distanceSquared <= 40 * 40
                && blindTicks < 6
                && manualTurn < RELEASE_DEGREES;
    }

    static double followTicks(double last, double now, boolean moveTurnsLook) {
        return moveTurnsLook ? 0 : Math.clamp(now - last, 0, 1);
    }

    static double turn(double degrees, double ticks) {
        double shortest = Math.IEEEremainder(degrees, 360);
        return Math.clamp(shortest * (1 - Math.exp(-0.48 * ticks)), -9 * ticks, 9 * ticks);
    }
}
