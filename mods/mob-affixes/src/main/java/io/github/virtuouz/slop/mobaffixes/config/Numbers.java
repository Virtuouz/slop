package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;

final class Numbers {
    static final Codec<Double> NOT_NEGATIVE = Codec.doubleRange(0, 1_000_000);
    static final Codec<Double> POSITIVE = Codec.doubleRange(0.0001, 1_000_000);
    static final Codec<Double> PERCENT = Codec.doubleRange(0, 100);
    static final Codec<Double> FRACTION = Codec.doubleRange(0, 1);

    private Numbers() {}
}
