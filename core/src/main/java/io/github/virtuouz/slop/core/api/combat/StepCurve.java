package io.github.virtuouz.slop.core.api.combat;

/** Cumulative distance of Combat's quick push and soft stop. */
public final class StepCurve {
    private StepCurve() {}

    public static double covered(double part) {
        double p = Math.clamp(part, 0, 1);
        return p * p * (6 - 8 * p + 3 * p * p);
    }
}
