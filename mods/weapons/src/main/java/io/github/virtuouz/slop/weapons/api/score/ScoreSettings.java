package io.github.virtuouz.slop.weapons.api.score;

import io.github.virtuouz.slop.core.api.gear.score.Checks;
import java.util.Objects;

/**
 * The numbers server owners may change.
 *
 * @param powerScale scales the budget of every weapon; the score doesn't change
 * @param maxShare how much of the budget all effects and priced parts may take together
 */
public record ScoreSettings(PowerCurve curve, double powerScale, double maxShare) {
    public static final ScoreSettings DEFAULT = new ScoreSettings(PowerCurve.DEFAULT, 1, 0.4);

    public ScoreSettings {
        Objects.requireNonNull(curve, "curve");
        Checks.positive("power_scale", powerScale);
        Checks.notNegative("max_share", maxShare);
        // A share of 1 would leave no damage, and nothing to read the score back from.
        if (maxShare >= 1) {
            throw new IllegalArgumentException("max_share: must be below 1, but is " + maxShare);
        }
    }

    /** Power points of a weapon with this score. */
    public double budget(double score) {
        return curve.budget(score) * powerScale;
    }
}
