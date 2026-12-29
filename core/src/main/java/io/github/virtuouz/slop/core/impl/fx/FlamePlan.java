package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.FxParams;

/** The keys of a {@code slop_core:flame_sheet}, see {@code docs/effects.md}. */
public record FlamePlan(
        boolean wall,
        int plumes,
        float broad,
        float bow,
        float[] lengths,
        float[] curls,
        Curve from,
        Curve to,
        Curve inner,
        Curve outer,
        int wide,
        int high,
        float grainAlong,
        float grainOut,
        Curve speed,
        float churn,
        Curve ragged,
        float tongues,
        float curl,
        float seams,
        Curve inside,
        Curve insideTip,
        Curve insideAlpha,
        Curve edge,
        Curve edgeHot,
        Curve glow,
        Curve alpha,
        int sheets,
        float apart,
        float lag,
        float sway,
        float rise,
        float sweep,
        boolean fold,
        float face,
        float depth,
        int pieces)
        implements FxKinds.Plan {
    @Override
    public boolean covers() {
        return true;
    }

    static FlamePlan read(FxParams p) throws FxMistake {
        float[] pixels = p.numbers("pixels", 96, 40);
        for (float side : pixels) {
            if (side < 8 || side > 256 || side != Math.rint(side)) {
                throw p.mistake("pixels", "two whole numbers from 8 to 256");
            }
        }
        float[] grain = p.numbers("grain", 9, 2.2F);
        if (grain[0] <= 0 || grain[1] <= 0) {
            throw p.mistake("grain", "two numbers above 0");
        }
        String shape = p.word("shape", "fan", "fan", "wall", "plumes");
        boolean plumes = shape.equals("plumes");
        if (plumes) {
            pixels = p.has("pixels") ? pixels : new float[] {32, 72};
            if (pixels[0] * p.whole("plumes", 7, 1, 16) > 512) {
                throw p.mistake("pixels", "all plumes side by side must fit into 512 pixels");
            }
        }
        return new FlamePlan(
                shape.equals("wall"),
                plumes ? p.whole("plumes", 7, 1, 16) : 0,
                p.number("broad", 1, 0.05F, 16),
                p.number("bow", 0, -16, 16),
                lengths(p, "lengths", 0.05F, 1, plumes ? p.whole("plumes", 7, 1, 16) : 0),
                lengths(p, "curls", -4, 4, plumes ? p.whole("plumes", 7, 1, 16) : 0),
                p.curve("from"),
                p.curve("to"),
                p.curve("inner"),
                p.curve("outer"),
                (int) pixels[0],
                (int) pixels[1],
                grain[0],
                grain[1],
                p.curve("speed", 0.02F),
                p.number("churn", 0.02F, 0.0005F, 1),
                p.curve("ragged", 0.6F),
                p.number("tongues", 0.5F, 0, 1),
                p.number("curl", 0, -16, 16),
                p.number("seams", 0, 0, 1),
                p.color("inside", 0x000000),
                p.color("inside_tip", 0x000000),
                p.curve("inside_alpha", 0.95F),
                p.color("edge", 0xff5a1e),
                p.color("edge_hot", 0xffd98a),
                p.curve("glow", 0.5F),
                p.curve("alpha", 1),
                p.whole("sheets", 1, 1, 4),
                p.number("apart", 0.25F, 0, 4),
                p.number("lag", 0, 0, 40),
                p.number("sway", 0, 0, 1),
                p.number("rise", 0, -16, 16),
                p.number("sweep", 0, -16, 16),
                p.flag("fold", false),
                p.number("face", 0, 0, 1),
                shape.equals("fan") ? p.number("depth", 0, 0, 1) : 0,
                p.whole("pieces", 24, 4, 128));
    }

    /** A number for each plume; none given means the engine chooses. */
    private static float[] lengths(FxParams p, String key, float least, float most, int plumes)
            throws FxMistake {
        if (!p.has(key)) {
            return new float[0];
        }
        float[] numbers = p.numbers(key, new float[plumes]);
        for (float number : numbers) {
            if (number < least || number > most) {
                throw p.mistake(key, "numbers from " + least + " to " + most);
            }
        }
        return numbers;
    }
}
