package io.github.virtuouz.slop.biomes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.util.Mth;

/**
 * One landform in each piece of a rare land, such as a basin, a crater, a plateau or a short
 * canyon.
 *
 * @param profile heights from the middle outward, empty for the game's own hills
 * @param terraces how high each is: half of it is a slope, half a level step. Zero for even slopes.
 * @param stretch how many times longer than wide it is
 */
public record Shape(List<Point> profile, double terraces, double stretch) {
    /**
     * @param at blocks from the middle, across
     * @param height blocks above or below the land around
     */
    public record Point(double at, double height) {
        private static final Codec<Point> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Codec.doubleRange(0, FARTHEST)
                                                        .fieldOf("at")
                                                        .forGetter(Point::at),
                                                Codec.doubleRange(-HIGHEST, HIGHEST)
                                                        .fieldOf("height")
                                                        .forGetter(Point::height))
                                        .apply(instance, Point::new)));
    }

    private static final double FARTHEST = 200;
    private static final double HIGHEST = 48;
    public static final Shape NONE = new Shape(List.of(), 0, 1);

    static final Codec<Shape> CODEC =
            Fields.strict(
                            RecordCodecBuilder.<Shape>mapCodec(instance ->
                                    instance.group(
                                                    Fields.optional(
                                                                    Point.CODEC.listOf(0, 16),
                                                                    "profile",
                                                                    List.of())
                                                            .forGetter(Shape::profile),
                                                    Fields.optional(
                                                                    Codec.doubleRange(0, 16),
                                                                    "terraces",
                                                                    0.0)
                                                            .forGetter(Shape::terraces),
                                                    Fields.optional(
                                                                    Codec.doubleRange(1, 4),
                                                                    "stretch",
                                                                    1.0)
                                                            .forGetter(Shape::stretch))
                                            .apply(instance, Shape::new)))
                    .validate(Shape::checked);

    private static DataResult<Shape> checked(Shape shape) {
        List<Point> points = shape.profile;
        if (points.isEmpty()) {
            return DataResult.success(shape);
        }
        for (int i = 1; i < points.size(); i++) {
            if (points.get(i).at <= points.get(i - 1).at) {
                return DataResult.error(() -> "profile: each point has to be farther out");
            }
        }
        if (points.getFirst().at != 0 || points.getLast().height != 0 || points.size() < 2) {
            return DataResult.error(() -> "profile: has to begin at 0 and end at height 0");
        }
        return DataResult.success(shape);
    }

    public boolean isNone() {
        return profile.isEmpty();
    }

    /** From the middle to the rim, across. */
    public double radius() {
        return profile.isEmpty() ? 0 : profile.getLast().at;
    }

    public double height(double at) {
        for (int i = 1; i < profile.size(); i++) {
            Point to = profile.get(i);
            if (at < to.at) {
                Point from = profile.get(i - 1);
                double way = Math.max(0, (at - from.at) / (to.at - from.at));
                return stepped(Mth.lerp(way, from.height, to.height));
            }
        }
        return 0;
    }

    private double stepped(double height) {
        if (terraces == 0) {
            return height;
        }
        double steps = height / terraces;
        double whole = Math.floor(steps);
        return (whole + Math.min(1, 2 * (steps - whole))) * terraces;
    }

    /** As it is noted for a world, to see whether the file has changed since. */
    public String text() {
        return isNone() ? "" : " shape " + this;
    }
}
