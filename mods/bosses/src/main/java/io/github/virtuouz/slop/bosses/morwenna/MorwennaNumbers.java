package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * What her file says of Morwenna herself, under {@code boss}.
 *
 * @param closeRange players this near make her leave
 * @param closeSeconds after being that near for so long
 * @param closeDamageShare or after losing this share of her health to them in a few seconds
 * @param nuns what her nuns cast, and when she raises them
 */
public record MorwennaNumbers(
        double closeRange, double closeSeconds, double closeDamageShare, NunSettings nuns) {
    private static final MorwennaNumbers USUAL =
            new MorwennaNumbers(7, 4, 0.06, NunSettings.DEFAULT);

    static final Codec<MorwennaNumbers> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "close_range",
                                                    Codec.doubleRange(0, 128),
                                                    USUAL.closeRange)
                                            .forGetter(MorwennaNumbers::closeRange),
                                    Settings.setting(
                                                    "close_seconds",
                                                    Codec.doubleRange(0, 600),
                                                    USUAL.closeSeconds)
                                            .forGetter(MorwennaNumbers::closeSeconds),
                                    Settings.setting(
                                                    "close_damage_share",
                                                    Codec.doubleRange(0.001, 1),
                                                    USUAL.closeDamageShare)
                                            .forGetter(MorwennaNumbers::closeDamageShare),
                                    Settings.setting("nuns", NunSettings.CODEC, USUAL.nuns)
                                            .forGetter(MorwennaNumbers::nuns))
                            .apply(i, MorwennaNumbers::new));

    static MorwennaNumbers of(Boss boss) {
        MorwennaNumbers numbers = boss.attacks().numbers(MorwennaNumbers.class);
        return numbers == null ? USUAL : numbers;
    }
}
