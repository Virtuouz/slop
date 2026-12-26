package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Her answer to a crowd when she has nowhere to go: the rings of her dance, but the first burns the
 * ground at her feet. So whoever stands by her has to step out of it, and in again before the next.
 */
final class AnswerAttack extends FlameAttack<AnswerAttack.Numbers> {
    record Numbers(FireRings rings) {
        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "rings",
                                                        FireRings.codec(FireRings.FROM_HER_FEET),
                                                        FireRings.FROM_HER_FEET)
                                                .forGetter(Numbers::rings))
                                .apply(i, Numbers::new));
    }

    AnswerAttack(Start<Numbers> start) {
        super(start);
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
            sendRings(settings.rings());
        }
        burnRings();
        if (tick == END_TICKS) {
            stopDancing();
        } else if (tick == END_TICKS + 1) {
            letGo();
        }
        if (tick > END_TICKS && ringsOver()) {
            finish();
        }
    }
}
