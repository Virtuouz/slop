package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.named;
import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * An attack that the player directs with the movement keys held as it begins, written as {@code
 * choices} in data.
 *
 * @param usual the choice of whoever holds no key, or one without a choice
 * @param ways what each way changes about the attack
 */
public record Choices(StepWay usual, Map<StepWay, Choice> ways) {
    /** What one way changes. Whatever is left out stays as the attack has it. */
    public record Choice(
            Optional<HitShape> shape,
            Optional<Double> hitAt,
            Optional<Double> hitTicks,
            Optional<Double> duration,
            Optional<Double> damage,
            Optional<Double> stagger,
            Optional<PoseHint> pose,
            Optional<Step> step) {
        public static final Codec<Choice> CODEC =
                DataCodecs.strict(
                                RecordCodecBuilder.<Choice>mapCodec(i ->
                                        i.group(
                                                        named("shape", HitShapes.CODEC)
                                                                .optionalFieldOf("shape")
                                                                .forGetter(Choice::shape),
                                                        number("hit_at", 0, 1)
                                                                .optionalFieldOf("hit_at")
                                                                .forGetter(Choice::hitAt),
                                                        number("hit_ticks", 0, Track.LONGEST)
                                                                .optionalFieldOf("hit_ticks")
                                                                .forGetter(Choice::hitTicks),
                                                        number("duration", 0.1, Track.LONGEST)
                                                                .optionalFieldOf("duration")
                                                                .forGetter(Choice::duration),
                                                        number("damage", 0, 10)
                                                                .optionalFieldOf("damage")
                                                                .forGetter(Choice::damage),
                                                        number("stagger", 0, 1000)
                                                                .optionalFieldOf("stagger")
                                                                .forGetter(Choice::stagger),
                                                        named("pose", PoseHint.CODEC)
                                                                .optionalFieldOf("pose")
                                                                .forGetter(Choice::pose),
                                                        named("step", Step.CODEC)
                                                                .optionalFieldOf("step")
                                                                .forGetter(Choice::step))
                                                .apply(i, Choice::new)))
                        .codec();
    }

    public static final Codec<Choices> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<Choices>mapCodec(i ->
                                    i.group(
                                                    named("usual", StepWay.CODEC)
                                                            .fieldOf("usual")
                                                            .forGetter(Choices::usual),
                                                    named("forward", Choice.CODEC)
                                                            .optionalFieldOf("forward")
                                                            .forGetter(c -> c.of(StepWay.FORWARD)),
                                                    named("back", Choice.CODEC)
                                                            .optionalFieldOf("back")
                                                            .forGetter(c -> c.of(StepWay.BACK)),
                                                    named("left", Choice.CODEC)
                                                            .optionalFieldOf("left")
                                                            .forGetter(c -> c.of(StepWay.LEFT)),
                                                    named("right", Choice.CODEC)
                                                            .optionalFieldOf("right")
                                                            .forGetter(c -> c.of(StepWay.RIGHT)))
                                            .apply(i, Choices::of)))
                    .codec()
                    .validate(choices ->
                            choices.ways.containsKey(choices.usual)
                                    ? DataResult.success(choices)
                                    : DataResult.error(() ->
                                            "usual: there is no choice \""
                                                    + choices.usual.key()
                                                    + "\""));

    public Choices {
        Map<StepWay, Choice> sorted = new EnumMap<>(StepWay.class);
        sorted.putAll(ways);
        ways = Collections.unmodifiableMap(sorted);
    }

    private static Choices of(
            StepWay usual,
            Optional<Choice> forward,
            Optional<Choice> back,
            Optional<Choice> left,
            Optional<Choice> right) {
        Map<StepWay, Choice> ways = new EnumMap<>(StepWay.class);
        forward.ifPresent(choice -> ways.put(StepWay.FORWARD, choice));
        back.ifPresent(choice -> ways.put(StepWay.BACK, choice));
        left.ifPresent(choice -> ways.put(StepWay.LEFT, choice));
        right.ifPresent(choice -> ways.put(StepWay.RIGHT, choice));
        return new Choices(usual, ways);
    }

    private Optional<Choice> of(StepWay way) {
        return Optional.ofNullable(ways.get(way));
    }

    /**
     * The choice of the keys held. Of two at once the one to the side counts: whoever runs at an
     * enemy and wants past them keeps running.
     */
    StepWay choose(Steering held) {
        return ways.containsKey(held.across())
                ? held.across()
                : ways.containsKey(held.along()) ? held.along() : usual;
    }
}
