package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.named;
import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.util.List;
import java.util.Optional;

/**
 * One swing.
 *
 * @param shape where it hits
 * @param hitAt when it hits, as a part of the duration
 * @param duration how long it takes, where 1 is {@code 20 / attack speed} ticks
 * @param damage a factor on the weapon's damage
 * @param stagger points for a dedicated bar
 * @param knockPoints ordinary knockdown points, or -1 for the weapon family default
 * @param pose how it looks, where that should differ from what its shape says
 * @param hitTicks the hit comes no later than this many ticks into the swing, however slow the
 *     weapon; 0 for no such limit
 * @param step how it carries the attacker over the ground, if it does
 * @param choices what the player can make of it with the movement keys, if anything
 */
public record Attack(
        HitShape shape,
        double hitAt,
        double duration,
        double damage,
        double stagger,
        PoseHint pose,
        int hitTicks,
        Optional<Step> step,
        Optional<Choices> choices,
        double knockPoints) {
    public Attack(
            HitShape shape,
            double hitAt,
            double duration,
            double damage,
            double stagger,
            PoseHint pose,
            int hitTicks,
            Optional<Step> step,
            Optional<Choices> choices) {
        this(shape, hitAt, duration, damage, stagger, pose, hitTicks, step, choices, -1);
    }

    public static final Codec<Attack> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<Attack>mapCodec(i ->
                                    i.group(
                                                    named("shape", HitShapes.CODEC)
                                                            .fieldOf("shape")
                                                            .forGetter(Attack::shape),
                                                    number("hit_at", 0, 1)
                                                            .fieldOf("hit_at")
                                                            .forGetter(Attack::hitAt),
                                                    number("duration", 0.1, Track.LONGEST)
                                                            .fieldOf("duration")
                                                            .forGetter(Attack::duration),
                                                    number("damage", 0, 10)
                                                            .fieldOf("damage")
                                                            .forGetter(Attack::damage),
                                                    number("stagger", 0, 1000)
                                                            .optionalFieldOf("stagger", 0.0)
                                                            .forGetter(Attack::stagger),
                                                    named("pose", PoseHint.CODEC)
                                                            .optionalFieldOf("pose", PoseHint.NONE)
                                                            .forGetter(Attack::pose),
                                                    number("hit_ticks", 0, Track.LONGEST)
                                                            .optionalFieldOf("hit_ticks", 0.0)
                                                            .forGetter(a -> (double) a.hitTicks()),
                                                    named("step", Step.CODEC)
                                                            .optionalFieldOf("step")
                                                            .forGetter(Attack::step),
                                                    named("choices", Choices.CODEC)
                                                            .optionalFieldOf("choices")
                                                            .forGetter(Attack::choices),
                                                    number("knock_points", 0, 1000)
                                                            .optionalFieldOf("knock_points", -1.0)
                                                            .forGetter(Attack::knockPoints))
                                            .apply(
                                                    i,
                                                    (shape,
                                                            at,
                                                            duration,
                                                            damage,
                                                            stagger,
                                                            pose,
                                                            ticks,
                                                            step,
                                                            choices,
                                                            knock) ->
                                                            new Attack(
                                                                    shape,
                                                                    at,
                                                                    duration,
                                                                    damage,
                                                                    stagger,
                                                                    pose,
                                                                    (int) Math.round(ticks),
                                                                    step,
                                                                    choices,
                                                                    knock))))
                    .codec();

    public Attack(HitShape shape, double hitAt, double duration, double damage, double stagger) {
        this(shape, hitAt, duration, damage, stagger, PoseHint.NONE);
    }

    public Attack(
            HitShape shape,
            double hitAt,
            double duration,
            double damage,
            double stagger,
            PoseHint pose) {
        this(shape, hitAt, duration, damage, stagger, pose, 0);
    }

    public Attack(
            HitShape shape,
            double hitAt,
            double duration,
            double damage,
            double stagger,
            PoseHint pose,
            int hitTicks) {
        this(
                shape,
                hitAt,
                duration,
                damage,
                stagger,
                pose,
                hitTicks,
                Optional.empty(),
                Optional.empty());
    }

    /** Which of its choices the keys held stand for, or none if it has none. */
    public StepWay choose(Steering held) {
        return choices.map(all -> all.choose(held)).orElse(StepWay.NONE);
    }

    /**
     * What the attack is once the player has chosen: without choices, and with the way of its step
     * settled.
     *
     * @param way one of {@link #choose}
     */
    public Attack toward(StepWay way) {
        if (choices.isEmpty() && step.isEmpty()) {
            return this;
        }
        Choices.Choice choice = choices.map(all -> all.ways().get(way)).orElse(null);
        if (choice == null) {
            return new Attack(
                    shape,
                    hitAt,
                    duration,
                    damage,
                    stagger,
                    pose,
                    hitTicks,
                    step.map(s -> s.toward(way)),
                    Optional.empty(),
                    knockPoints);
        }
        return new Attack(
                choice.shape().orElse(shape),
                choice.hitAt().orElse(hitAt),
                choice.duration().orElse(duration),
                choice.damage().orElse(damage),
                choice.stagger().orElse(stagger),
                choice.pose().orElse(pose),
                choice.hitTicks().map(ticks -> (int) Math.round(ticks)).orElse(hitTicks),
                choice.step().or(() -> step).map(s -> s.toward(way)),
                Optional.empty(),
                knockPoints);
    }

    /** The attack of whoever holds no movement key. */
    public Attack usual() {
        return toward(choose(Steering.NONE));
    }

    /** Everything it can be: each of its choices, or only itself. */
    public List<Attack> variants() {
        return choices.map(all -> all.ways().keySet().stream().map(this::toward).toList())
                .orElseGet(() -> List.of(usual()));
    }

    /** The tick of a swing of {@code length} ticks in which it hits. */
    public int hitTick(double length) {
        double at = hitAt * length;
        return (int) Math.max(1, Math.floor(hitTicks > 0 ? Math.min(at, hitTicks) : at));
    }
}
