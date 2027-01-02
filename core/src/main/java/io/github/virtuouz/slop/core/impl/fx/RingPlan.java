package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.FxParams;

/** The keys of a {@code slop_core:ring}, see {@code docs/effects.md}. */
public record RingPlan(
        String texture,
        Curve inner,
        Curve outer,
        boolean light,
        Curve color,
        Curve alpha,
        float repeat,
        Curve spin,
        Curve gapAt,
        Curve gapWidth,
        float gapSoft,
        float wobble,
        float wobbleTicks,
        float face,
        Curve pitch,
        float depth,
        float lag,
        float sway,
        int pieces)
        implements FxKinds.Plan {
    @Override
    public boolean covers() {
        return !light;
    }

    static RingPlan read(FxParams p) throws FxMistake {
        String texture = p.text("texture");
        if (!texture.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw p.mistake(
                    "texture", "a picture like \"my_pack:effect/rim\", not \"" + texture + "\"");
        }
        FxParams gap = p.part("gap");
        Curve at = Curve.of(0), width = Curve.of(0);
        float soft = 0;
        if (gap != null) {
            at = gap.curve("at", 0);
            width = gap.curve("width");
            soft = gap.number("soft", 0, 0, 180);
            gap.done();
        }
        float[] wobble = p.numbers("wobble", 0, 40);
        if (wobble[1] <= 0) {
            throw p.mistake("wobble", "[blocks, ticks] with ticks above 0");
        }
        return new RingPlan(
                texture,
                p.curve("inner"),
                p.curve("outer"),
                p.word("blend", "light", "light", "cover").equals("light"),
                p.color("color", 0xffffff),
                p.curve("alpha", 1),
                p.number("repeat", 1, 0.01F, 64),
                p.curve("spin", 0),
                at,
                width,
                soft,
                wobble[0],
                wobble[1],
                p.number("face", 0, 0, 1),
                p.curve("pitch", 0),
                p.number("depth", 0, 0, 1),
                p.number("lag", 0, 0, 40),
                p.number("sway", 0, 0, 1),
                p.whole("pieces", 48, 6, 256));
    }
}
