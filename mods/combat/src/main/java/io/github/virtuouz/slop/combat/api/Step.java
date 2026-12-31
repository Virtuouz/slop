package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.named;
import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import java.util.Optional;

/**
 * How an attack carries its attacker over the ground, written as {@code step} in data. Times are
 * told by the attack, so that they fit however fast the weapon is: 0 is the swing's beginning, 1
 * its hit and 2 its end.
 *
 * @param distance how far, in blocks
 * @param from when it begins
 * @param to when it is over
 * @param jump how high it leaves the ground, in blocks
 * @param way where to; without it, the way the player chose, or forward
 * @param dash whether it is one push of the whole body and no walking: the legs then do only what
 *     is drawn for them, and the body keeps facing where the player looks
 */
public record Step(
        double distance, double from, double to, double jump, Optional<StepWay> way, boolean dash) {
    public static final Codec<Step> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<Step>mapCodec(i ->
                                    i.group(
                                                    number("distance", 0, Graph.FARTHEST)
                                                            .fieldOf("distance")
                                                            .forGetter(Step::distance),
                                                    number("from", 0, 2)
                                                            .optionalFieldOf("from", 0.0)
                                                            .forGetter(Step::from),
                                                    number("to", 0, 2)
                                                            .optionalFieldOf("to", 1.0)
                                                            .forGetter(Step::to),
                                                    number("jump", 0, Graph.FARTHEST)
                                                            .optionalFieldOf("jump", 0.0)
                                                            .forGetter(Step::jump),
                                                    named("way", StepWay.CODEC)
                                                            .optionalFieldOf("way")
                                                            .forGetter(Step::way),
                                                    Codec.BOOL
                                                            .optionalFieldOf("dash", false)
                                                            .forGetter(Step::dash))
                                            .apply(i, Step::new)))
                    .codec()
                    .validate(step ->
                            step.to > step.from
                                    ? DataResult.success(step)
                                    : DataResult.error(() -> "\"to\" must be after \"from\""));

    /** The same step with its way settled. */
    Step toward(StepWay chosen) {
        return way.isPresent()
                ? this
                : new Step(
                        distance,
                        from,
                        to,
                        jump,
                        Optional.of(chosen == StepWay.NONE ? StepWay.FORWARD : chosen),
                        dash);
    }

    /** Where it goes. */
    public StepWay goes() {
        return way.orElse(StepWay.FORWARD);
    }
}
