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
 */
public record Attack(
        HitShape shape,
        double hitAt,
        double duration,
        double damage,
        double stagger,
        PoseHint pose) {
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
                                                            .forGetter(Attack::pose))
                                            .apply(i, Attack::new)))
                    .codec();

    public Attack(HitShape shape, double hitAt, double duration, double damage, double stagger) {
        this(shape, hitAt, duration, damage, stagger, PoseHint.NONE);
    }
}
