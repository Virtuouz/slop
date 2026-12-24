package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.named;
import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import java.util.Locale;
import java.util.Optional;

/**
 * Changes how one attack looks. Every field may be left out: the pose is then made from the
 * attack's shape, its place in the combo and its length. It never changes what the attack does.
 *
 * @param style which kind of movement
 * @param from the side a swing starts on
 * @param tilt how far a swing falls from where it starts to where it ends, in degrees. Below 0 it
 *     rises
 * @param weight from 0, quick and light, to 1, slow to start and hard to stop
 */
public record PoseHint(
        Optional<Style> style,
        Optional<Side> from,
        Optional<Double> tilt,
        Optional<Double> weight) {
    public static final PoseHint NONE =
            new PoseHint(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

    public enum Style {
        /** From one side to the other. */
        SWEEP,
        /** Down from over the head. */
        OVERHEAD,
        /** Straight ahead. */
        THRUST,
        /** Down from over the head into the ground. */
        SLAM,
        /** All the way around. */
        SPIN,
        /** The game's own arm swing. */
        VANILLA
    }

    /** The main hand's side, or the other one. */
    public enum Side {
        MAIN,
        OFF
    }

    public static final Codec<PoseHint> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<PoseHint>mapCodec(i ->
                                    i.group(
                                                    named("style", oneOf(Style.class))
                                                            .optionalFieldOf("style")
                                                            .forGetter(PoseHint::style),
                                                    named("from", oneOf(Side.class))
                                                            .optionalFieldOf("from")
                                                            .forGetter(PoseHint::from),
                                                    number("tilt", -90, 90)
                                                            .optionalFieldOf("tilt")
                                                            .forGetter(PoseHint::tilt),
                                                    number("weight", 0, 1)
                                                            .optionalFieldOf("weight")
                                                            .forGetter(PoseHint::weight))
                                            .apply(i, PoseHint::new)))
                    .codec();

    private static <E extends Enum<E>> Codec<E> oneOf(Class<E> type) {
        return Codec.STRING.comapFlatMap(
                name -> {
                    for (E value : type.getEnumConstants()) {
                        if (value.name().toLowerCase(Locale.ROOT).equals(name)) {
                            return DataResult.success(value);
                        }
                    }
                    return DataResult.error(() -> "there is no " + name);
                },
                value -> value.name().toLowerCase(Locale.ROOT));
    }
}
