package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Locale;
import java.util.Optional;

/**
 * How a bow with these limbs shoots, and where its picture has the string: {@code bow} in the file
 * of a part. Places are in pixels of the picture, which is 64 wide.
 *
 * @param arrowSpeed of a full draw, in blocks a tick. The game shows arrows up to 3.9
 * @param snap how little an early release is worth: the power is the drawn part to this
 * @param gripX the middle of the grip from the left
 * @param brace from there to the string at rest
 * @param travel how much further the string comes, which is also how many pictures the draw has
 */
public record Limbs(
        double arrowSpeed,
        double snap,
        int gripX,
        double brace,
        int travel,
        DrawnBow.Stance stance,
        Optional<Far> far) {
    private static final float WIDTH = 64;
    // The arrow lies this far over the middle of the grip.
    private static final float NOCK = 3;

    /** Those of a plain short bow, for limbs that say nothing. */
    public static final Limbs PLAIN =
            new Limbs(3, 1, 22, 10, 16, DrawnBow.Stance.SHORT, Optional.empty());

    /**
     * Damage that grows with the distance, from nothing at {@code from} blocks to all at {@code
     * to}.
     */
    public record Far(double from, double to, double bonus) {
        static final Codec<Far> CODEC =
                DataCodecs.strict(
                        RecordCodecBuilder.<Far>create(i ->
                                        i.group(
                                                        DataCodecs.number("from", 0, 256)
                                                                .fieldOf("from")
                                                                .forGetter(Far::from),
                                                        DataCodecs.number("to", 0, 256)
                                                                .fieldOf("to")
                                                                .forGetter(Far::to),
                                                        DataCodecs.number("bonus", 0, 10)
                                                                .fieldOf("bonus")
                                                                .forGetter(Far::bonus))
                                                .apply(i, Far::new))
                                .validate(far ->
                                        far.to > far.from
                                                ? DataResult.success(far)
                                                : DataResult.error(
                                                        () -> "to: must be more than from")),
                        "from",
                        "to",
                        "bonus");

        public double factor(double blocks) {
            return 1 + bonus * Math.clamp((blocks - from) / (to - from), 0.0, 1.0);
        }
    }

    private static final Codec<DrawnBow.Stance> STANCE =
            Codec.STRING.comapFlatMap(
                    name ->
                            switch (name) {
                                case "short" -> DataResult.success(DrawnBow.Stance.SHORT);
                                case "long" -> DataResult.success(DrawnBow.Stance.LONG);
                                default ->
                                        DataResult.error(() ->
                                                "stance: must be short or long, but is " + name);
                            },
                    stance -> stance.name().toLowerCase(Locale.ROOT));

    static final Codec<Limbs> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.<Limbs>create(i ->
                            i.group(
                                            DataCodecs.number("arrow_speed", 0.1, 3.9)
                                                    .optionalFieldOf(
                                                            "arrow_speed", PLAIN.arrowSpeed)
                                                    .forGetter(Limbs::arrowSpeed),
                                            DataCodecs.number("snap", 0.1, 10)
                                                    .optionalFieldOf("snap", PLAIN.snap)
                                                    .forGetter(Limbs::snap),
                                            Codec.intRange(0, 63)
                                                    .optionalFieldOf("grip_x", PLAIN.gripX)
                                                    .forGetter(Limbs::gripX),
                                            DataCodecs.number("brace", 0, 63)
                                                    .optionalFieldOf("brace", PLAIN.brace)
                                                    .forGetter(Limbs::brace),
                                            Codec.intRange(1, 63)
                                                    .optionalFieldOf("travel", PLAIN.travel)
                                                    .forGetter(Limbs::travel),
                                            STANCE.optionalFieldOf("stance", PLAIN.stance)
                                                    .forGetter(Limbs::stance),
                                            Far.CODEC.optionalFieldOf("far").forGetter(Limbs::far))
                                    .apply(i, Limbs::new)),
                    "arrow_speed",
                    "snap",
                    "grip_x",
                    "brace",
                    "travel",
                    "stance",
                    "far");

    public DrawnBow.Shape shape() {
        return new DrawnBow.Shape(
                gripX / WIDTH, (float) brace / WIDTH, travel / WIDTH, NOCK / WIDTH, stance);
    }
}
