package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.FxParams;
import java.util.ArrayList;
import java.util.List;

/** Repeat a drawing of tapered strokes about the impact. */
public record MarkPlan(
        Curve size,
        Curve length,
        int arms,
        float direction,
        float scatter,
        float lift,
        int bankUntil,
        Curve duration,
        Curve glow,
        Curve glowColor,
        float fade,
        List<Stroke> strokes)
        implements FxKinds.Plan {
    public record Point(float left, float forward, float width) {}

    public record Stroke(int until, List<Point> points) {}

    @Override
    public boolean covers() {
        return true;
    }

    static MarkPlan read(FxParams p) throws FxMistake {
        int arms = p.whole("arms", 1, 1, 16);
        List<Stroke> strokes = new ArrayList<>();
        int segments = 0;
        for (FxParams stroke : p.parts("strokes")) {
            List<Point> points = new ArrayList<>();
            for (FxParams point : stroke.parts("points")) {
                points.add(
                        new Point(
                                point.number("left", 0, -1, 1),
                                point.number("forward", 0, -1, 1),
                                point.number("width", 1, 0, 2)));
                point.done();
            }
            if (points.size() < 2) throw stroke.mistake("points", "at least two points");
            segments += points.size() - 1;
            strokes.add(new Stroke(stroke.whole("until", 2, 0, 2), List.copyOf(points)));
            stroke.done();
        }
        if (segments == 0 || segments * arms > 96)
            throw p.mistake("strokes", "1 to 96 segments counting all arms");
        return new MarkPlan(
                p.curve("size", .12F),
                p.curve("length", 1),
                arms,
                p.number("direction", 0),
                p.number("scatter", 0, 0, 1),
                p.number("lift", .08F, 0, .25F),
                p.whole("bank_until", 0, 0, 2),
                p.curve("duration", 120),
                p.curve("glow", 0),
                p.color("glow_color", 0xffffff),
                p.number("fade", 24, 0, 72000),
                List.copyOf(strokes));
    }
}
