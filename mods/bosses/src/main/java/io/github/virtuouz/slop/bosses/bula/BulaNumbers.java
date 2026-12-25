package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.entity.Boss;

/**
 * What his file says of Bula himself, under {@code boss}.
 *
 * @param shotWorth what a shot or a spell from afar is worth while he hovers
 * @param restHeight blocks above the ground that he sinks to between two attacks
 * @param healthPercentPerExtraPlayer more health for each player after the first
 */
public record BulaNumbers(
        double shotWorth, double restHeight, double healthPercentPerExtraPlayer) {
    private static final BulaNumbers USUAL = new BulaNumbers(0.5, 2.5, 100);

    static final Codec<BulaNumbers> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    BulaAttack.number("shot_worth", 0, 1, USUAL.shotWorth)
                                            .forGetter(BulaNumbers::shotWorth),
                                    BulaAttack.number("rest_height", 0, 6, USUAL.restHeight)
                                            .forGetter(BulaNumbers::restHeight),
                                    BulaAttack.number(
                                                    "health_percent_per_extra_player",
                                                    0,
                                                    1000,
                                                    USUAL.healthPercentPerExtraPlayer)
                                            .forGetter(BulaNumbers::healthPercentPerExtraPlayer))
                            .apply(i, BulaNumbers::new));

    public static BulaNumbers of(Boss boss) {
        BulaNumbers numbers = boss.attacks().numbers(BulaNumbers.class);
        return numbers == null ? USUAL : numbers;
    }
}
