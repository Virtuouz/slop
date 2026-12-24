package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.named;
import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;

/**
 * One swing.
 *
 * @param shape where it hits
 * @param hitAt when it hits, as a part of the duration
 * @param duration how long it takes, where 1 is {@code 20 / attack speed} ticks
 * @param damage a factor on the weapon's damage
 * @param stagger points it adds to a stagger bar
 * @param pose how it looks, where that should differ from what its shape says
 * @param hitTicks the hit comes no later than this many ticks into the swing, however slow the
 *     weapon; 0 for no such limit
 */
public record Attack(
        HitShape shape,
        double hitAt,
        double duration,
        double damage,
        double stagger,
        PoseHint pose,
        int hitTicks) {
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
                                                    number("duration", 0.1, 10)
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
                                                    number("hit_ticks", 0, 200)
                                                            .optionalFieldOf("hit_ticks", 0.0)
                                                            .forGetter(a -> (double) a.hitTicks()))
                                            .apply(
                                                    i,
                                                    (shape,
                                                            at,
                                                            duration,
                                                            damage,
                                                            stagger,
                                                            pose,
                                                            ticks) ->
                                                            new Attack(
                                                                    shape,
                                                                    at,
                                                                    duration,
                                                                    damage,
                                                                    stagger,
                                                                    pose,
                                                                    (int) Math.round(ticks)))))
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

    /** The tick of a swing of {@code length} ticks in which it hits. */
    public int hitTick(double length) {
        double at = hitAt * length;
        return (int) Math.max(1, Math.floor(hitTicks > 0 ? Math.min(at, hitTicks) : at));
    }
}
