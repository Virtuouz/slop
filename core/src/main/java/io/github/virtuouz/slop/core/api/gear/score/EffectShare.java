package io.github.virtuouz.slop.core.api.gear.score;

/**
 * An effect that takes part of the budget. The numbers are checked where the stats are built,
 * because they may come from a broken item.
 *
 * @param share of the budget, such as 0.12
 * @param maximum the most strength the effect can have; {@link Double#POSITIVE_INFINITY} if it has
 *     none
 * @param rolled whether the share shrinks when all shares are too much; false for named items
 */
public record EffectShare(double share, Price price, double maximum, boolean rolled) {
    public static EffectShare rolled(double share, Price price) {
        return new EffectShare(share, price, Double.POSITIVE_INFINITY, true);
    }

    public static EffectShare named(double share, Price price) {
        return new EffectShare(share, price, Double.POSITIVE_INFINITY, false);
    }

    public EffectShare withMaximum(double most) {
        return new EffectShare(share, price, most, rolled);
    }
}
