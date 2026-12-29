package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * When Sorrow comes and what it asks for. The reasons for the prices are in docs/graves.md.
 *
 * @param minutes how long it waits for a player, in their played time. 0: it never comes by itself
 * @param calmSeconds how long nobody near may have fought before it comes
 * @param price emeralds for a grave with crafted diamond gear
 * @param priceGrowth how much faster the price rises than the worth: twice the worth costs 2 to the
 *     power of this times as much
 * @param highestPrice the most it ever asks for
 */
public record MerchantRules(
        double minutes, double calmSeconds, int price, double priceGrowth, int highestPrice) {
    public static final MerchantRules DEFAULT = new MerchantRules(10, 10, 24, 2, 192);

    // As many emeralds as blocks of them fill an inventory.
    private static final int MOST = 36 * 64 * 9;

    static final Codec<MerchantRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "minutes",
                                                    Codec.doubleRange(0, 100_000),
                                                    DEFAULT.minutes)
                                            .forGetter(MerchantRules::minutes),
                                    Settings.setting(
                                                    "calm_seconds",
                                                    Codec.doubleRange(0, 3600),
                                                    DEFAULT.calmSeconds)
                                            .forGetter(MerchantRules::calmSeconds),
                                    Settings.setting(
                                                    "price", Codec.intRange(0, MOST), DEFAULT.price)
                                            .forGetter(MerchantRules::price),
                                    Settings.setting(
                                                    "price_growth",
                                                    Codec.doubleRange(0, 10),
                                                    DEFAULT.priceGrowth)
                                            .forGetter(MerchantRules::priceGrowth),
                                    Settings.setting(
                                                    "highest_price",
                                                    Codec.intRange(1, MOST),
                                                    DEFAULT.highestPrice)
                                            .forGetter(MerchantRules::highestPrice))
                            .apply(i, MerchantRules::new));

    /** In emeralds, for a grave that is worth this much, 1 being crafted diamond gear. */
    int priceOf(double worth) {
        return price == 0
                ? 0
                : Math.clamp(Math.round(price * Math.pow(worth, priceGrowth)), 1, highestPrice);
    }
}
