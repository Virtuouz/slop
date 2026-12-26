package io.github.virtuouz.slop.core.api.gear.score;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.List;

/** Something rolled evenly between two numbers, written as {@code [least, most]}. */
public record Range(double min, double max) {
    /** Always 1, for what isn't rolled. */
    public static final Range ONE = new Range(1, 1);

    /**
     * @param name the field, for the message
     * @param least the lowest number allowed
     * @param most the highest
     */
    public static Codec<Range> codec(String name, double least, double most) {
        return Codec.DOUBLE
                .listOf(2, 2)
                .comapFlatMap(
                        list -> {
                            Range range = new Range(list.get(0), list.get(1));
                            return range.min >= least && range.min <= range.max && range.max <= most
                                    ? DataResult.success(range)
                                    : DataResult.error(() ->
                                            name
                                                    + ": must be [least, most] from "
                                                    + least
                                                    + " to "
                                                    + most
                                                    + ", but is "
                                                    + list);
                        },
                        range -> List.of(range.min, range.max));
    }

    /**
     * @param roll a random number from 0 up to, not including, 1
     */
    public double at(double roll) {
        return min + roll * (max - min);
    }

    public double clamp(double value) {
        return Math.clamp(value, min, max);
    }

    /** What part of this range is also in the other one, from 0 to 1. */
    public double sharedWith(Range other) {
        if (min == max) {
            return min >= other.min && min <= other.max ? 1 : 0;
        }
        return Math.max(0, Math.min(max, other.max) - Math.max(min, other.min)) / (max - min);
    }
}
