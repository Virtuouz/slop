package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.FxParams;

/** A travelling impulse followed by a slow return to the floor. */
public record RubblePlan(
        Curve radius,
        Curve lift,
        float hollow,
        float tilt,
        float delay,
        float duration,
        int pieces,
        float throwSide)
        implements FxKinds.Plan {
    public boolean covers() {
        return false;
    }

    static RubblePlan read(FxParams p) throws FxMistake {
        return new RubblePlan(
                p.curve("radius", 2),
                p.curve("lift", .4F),
                p.number("hollow", .55F, 0, 8),
                p.number("tilt", .65F, 0, 1),
                p.number("delay", .7F, 0, 4),
                p.number("duration", 30, 2, 40),
                p.whole("pieces", 20, 1, 32),
                p.number("throw_side", 0, 0, 1));
    }

    public double rise(double age, double distance) {
        double start = delay * distance;
        if (age <= start || age >= duration) return 0;
        double t = (age - start) / (duration - start);
        return Math.sin(Math.min(1, 9 * t) * Math.PI / 2)
                * Math.pow(1 - t * t, 2)
                * (.38 + .62 * Math.exp(-Math.max(0, t - .29) * 12));
    }
}
