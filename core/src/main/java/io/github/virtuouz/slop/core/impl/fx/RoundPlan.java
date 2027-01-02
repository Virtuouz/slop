package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.FxParams;

/** A disc, or a band whose leading edge travels at speed blocks per tick. */
public record RoundPlan(
        Curve radius,
        float rim,
        Curve fill,
        Curve color,
        float speed,
        Curve width,
        float fade,
        int pieces,
        float ragged)
        implements FxKinds.Plan {
    @Override
    public boolean covers() {
        return true;
    }

    static RoundPlan disc(FxParams p) throws FxMistake {
        return new RoundPlan(
                p.curve("radius"),
                p.number("rim", 1, 0, 1),
                p.curve("fill", 1),
                p.color("color", 0xffffff),
                0,
                Curve.of(0),
                0,
                p.whole("pieces", 48, 12, 96),
                0);
    }

    static RoundPlan wave(FxParams p) throws FxMistake {
        return new RoundPlan(
                p.curve("radius"),
                1,
                p.curve("alpha", 1),
                p.color("color", 0xffffff),
                p.number("speed", .25F, .001F, 8),
                p.curve("width", .3F),
                p.number("fade", 4, 0, 72000),
                p.whole("pieces", 64, 12, 96),
                p.number("ragged", 0, 0, 1));
    }

    public float fadeAt(float radius, float age) {
        if (speed == 0) return 1;
        float left = radius / speed - age;
        if (left <= 0) return 0;
        return fade == 0 ? 1 : Math.min(1, left / fade);
    }
}
