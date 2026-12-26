package io.github.virtuouz.slop.core.api.gear.score;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The {@link GearScore}s a request allows, both ends included. */
public record ScoreRange(double min, double max) {
    /** More than any piece has. */
    public static final double MOST = 1000;

    private static final Pattern TEXT = Pattern.compile("(\\d{1,4})(?:-(\\d{1,4}))?");

    // Files from before there was a score ask for steps from 1 to 5. These are the scores of what
    // they gave then.
    private static final double[] OLD_LEAST = {0, 115, 130, 170, 205};
    private static final double[] OLD_MOST = {115, 130, 165, 210, MOST};

    public static final Codec<ScoreRange> CODEC =
            Codec.DOUBLE
                    .listOf(2, 2)
                    .comapFlatMap(
                            list ->
                                    isValid(list.get(0), list.get(1))
                                            ? DataResult.success(
                                                    new ScoreRange(list.get(0), list.get(1)))
                                            : DataResult.error(() ->
                                                    "score: must be [least, most] from 0 to "
                                                            + (int) MOST
                                                            + ", but is "
                                                            + list),
                            range -> List.of(range.min, range.max));

    private static final Codec<ScoreRange> OLD =
            Codec.INT
                    .listOf(2, 2)
                    .comapFlatMap(
                            list ->
                                    list.get(0) >= 1
                                                    && list.get(0) <= list.get(1)
                                                    && list.get(1) <= OLD_LEAST.length
                                            ? DataResult.success(old(list.get(0), list.get(1)))
                                            : DataResult.error(() ->
                                                    "tiers: must be [lowest, highest] from 1 to 5,"
                                                            + " but is "
                                                            + list),
                            range -> List.of(1, OLD_LEAST.length));

    /** The field {@code score}. The {@code tiers} of older files are still read. */
    public static final MapCodec<Optional<ScoreRange>> FIELD =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    CODEC.optionalFieldOf("score").forGetter(range -> range),
                                    OLD.optionalFieldOf("tiers")
                                            .forGetter(range -> Optional.empty()))
                            .apply(i, (score, old) -> score.or(() -> old)));

    /** The scores that the steps from 1 to 5 of older files stand for. */
    public static ScoreRange old(int lowest, int highest) {
        return new ScoreRange(OLD_LEAST[lowest - 1], OLD_MOST[highest - 1]);
    }

    private static boolean isValid(double min, double max) {
        return min >= 0 && min <= max && max <= MOST;
    }

    public boolean contains(double score) {
        // A score worked out again may miss an end by a rounding error.
        return score >= min - 1e-6 && score <= max + 1e-6;
    }

    /** How far a score is from the nearer end, or 0 within. */
    public double away(double score) {
        return contains(score) ? 0 : Math.max(min - score, score - max);
    }

    /** Reads {@code 150} or {@code 150-200}. */
    public static Optional<ScoreRange> parse(String text) {
        Matcher matcher = TEXT.matcher(text);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        double min = Integer.parseInt(matcher.group(1));
        double max = matcher.group(2) == null ? min : Integer.parseInt(matcher.group(2));
        return isValid(min, max) ? Optional.of(new ScoreRange(min, max)) : Optional.empty();
    }
}
