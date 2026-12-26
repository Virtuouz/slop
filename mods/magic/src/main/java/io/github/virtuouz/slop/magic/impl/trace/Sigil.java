package io.github.virtuouz.slop.magic.impl.trace;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;

/**
 * A sign to trace in one line, from its first point to its last. Points are pairs from -1 to 1: to
 * the right and down.
 */
public final class Sigil {
    private static final int MOST_POINTS = 64;
    private static final double SHORTEST = 1;
    private static final double LONGEST = 14;

    public static final Codec<Sigil> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.<Sigil>create(i ->
                                    i.group(
                                                    DataCodecs.number("points", -1, 1)
                                                            .listOf(2, 2)
                                                            .listOf(2, MOST_POINTS)
                                                            .fieldOf("points")
                                                            .forGetter(sigil -> sigil.points),
                                                    Codec.BOOL
                                                            .optionalFieldOf("smooth", false)
                                                            .forGetter(sigil -> sigil.smooth))
                                            .apply(i, Sigil::new))
                            .validate(Sigil::check),
                    "points",
                    "smooth");

    private final List<List<Double>> points;
    private final boolean smooth;
    private final Course course;

    public Sigil(List<List<Double>> points, boolean smooth) {
        this.points = List.copyOf(points);
        this.smooth = smooth;
        this.course = course(Judge.STEP);
    }

    private static DataResult<Sigil> check(Sigil sigil) {
        double length = sigil.course.length();
        return length >= SHORTEST && length <= LONGEST
                ? DataResult.success(sigil)
                : DataResult.error(() ->
                        "points: the line must be from "
                                + SHORTEST
                                + " to "
                                + LONGEST
                                + " long, but is "
                                + length);
    }

    /** The line as the judge compares it. */
    public Course course() {
        return course;
    }

    /** The line with places this close, such as for drawing it. */
    public Course course(double step) {
        double[] x = points.stream().mapToDouble(point -> point.get(0)).toArray();
        double[] y = points.stream().mapToDouble(point -> point.get(1)).toArray();
        return smooth ? Course.curved(x, y, step) : Course.straight(x, y, step);
    }
}
