package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.pillar.PillarSpec;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Her answer to a crowd when she has nowhere to go: pillars at her feet and in two rings around
 * them, so that standing by her is made unsafe in another way.
 */
final class AnswerAttack extends PillarAttack<AnswerAttack.Numbers> {
    /**
     * @param radius of the inner ring. The other is two blocks farther out
     */
    record Numbers(double radius, PillarSpec pillar) {
        private static final Numbers USUAL = new Numbers(2.5, DanceSettings.DEFAULT.pillar());

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "radius",
                                                        Codec.doubleRange(0, 128),
                                                        USUAL.radius)
                                                .forGetter(Numbers::radius),
                                        Settings.setting(
                                                        "pillar",
                                                        PillarSpec.codec(USUAL.pillar),
                                                        USUAL.pillar)
                                                .forGetter(Numbers::pillar))
                                .apply(i, Numbers::new));
    }

    AnswerAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    PillarSpec pillar() {
        return settings.pillar();
    }

    @Override
    protected boolean begin() {
        hers.forgetCrowd();
        startDancing();
        boss.play("dance_end", END_TICKS);
        return true;
    }

    @Override
    protected void act() {
        if (isDancing()) {
            boss.followers().hold(2);
        }
        if (tick == RING_TICK + 1) {
            double near = settings.radius() * boss.getScale();
            call(boss.position());
            circle(near, 8);
            circle(near + 2 * boss.getScale(), 13);
        }
        if (tick == END_TICKS) {
            stopDancing();
        } else if (tick > END_TICKS) {
            finish();
        }
    }
}
