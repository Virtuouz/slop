package io.github.virtuouz.slop.weapons.api.score;

import io.github.virtuouz.slop.core.api.gear.score.Checks;
import io.github.virtuouz.slop.core.api.gear.score.EffectShare;
import io.github.virtuouz.slop.core.api.gear.score.Price;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The score of a weapon is its total power from 0 to 1. Effects and priced parts take a share of
 * the budget, and what is left is damage, so a weapon with effects hits less hard than a plain one
 * of the same score. A material that takes damage pays that way for what it gives, too.
 *
 * <p>A priced part, such as a long handle, only takes its share here; what it gives is in its own
 * data.
 */
public final class Scores {
    // So that shares such as 0.06 and 0.34 may fill the limit exactly.
    private static final double ROUNDING = 1e-9;

    private Scores() {}

    /**
     * The stats of a weapon.
     *
     * @throws IllegalArgumentException if a number is out of range, or the shares that can't shrink
     *     are over the limit
     */
    public static WeaponStats build(
            ScoreSettings settings,
            double score,
            WeaponBase base,
            List<Double> partShares,
            List<EffectShare> effects) {
        if (!(score >= 0 && score <= 1)) {
            throw new IllegalArgumentException("score: must be from 0 to 1, but is " + score);
        }
        return ofPower(settings, settings.curve().budget(score), base, partShares, effects);
    }

    /**
     * The same for a weapon whose power is known, such as by its material.
     *
     * @param power in points, before the server's {@code power_scale}
     */
    public static WeaponStats ofPower(
            ScoreSettings settings,
            double power,
            WeaponBase base,
            List<Double> partShares,
            List<EffectShare> effects) {
        Checks.positive("power", power);
        double shrink = shrink(settings, partShares, effects);
        double budget = power * settings.powerScale();
        double hitsPerSecond = base.hitsPerSecond();

        double left = budget;
        for (double share : partShares) {
            left -= share * budget;
        }
        List<WeaponStats.Strength> strengths = new ArrayList<>(effects.size());
        for (EffectShare effect : effects) {
            double share = effect.rolled() ? effect.share() * shrink : effect.share();
            double price = price(effect.price(), hitsPerSecond);
            // Points above the maximum stay with the damage.
            double value = Math.min(share * budget / price, effect.maximum());
            left -= value * price;
            strengths.add(new WeaponStats.Strength(effect.price(), value));
        }
        return new WeaponStats(
                left * base.damageFactor() * base.materialFactor() / hitsPerSecond,
                hitsPerSecond,
                strengths);
    }

    /**
     * Like {@link #ofPower}, but a broken weapon becomes a plain tier I weapon of its type and
     * {@code log} hears why.
     */
    public static WeaponStats buildOrPlain(
            ScoreSettings settings,
            double power,
            WeaponBase base,
            List<Double> partShares,
            List<EffectShare> effects,
            Consumer<String> log) {
        try {
            return ofPower(settings, power, base, partShares, effects);
        } catch (IllegalArgumentException e) {
            log.accept(e.getMessage());
            return build(settings, 0, base, List.of(), List.of());
        }
    }

    /**
     * The score of a weapon with these stats, the opposite of {@link #build}. Also rates vanilla
     * and other mods' weapons; what is weaker or stronger than the curve gives 0 or 1.
     *
     * @param damageFactor of the weapon type, times that of its materials; 1 for other weapons
     */
    public static double evaluate(
            ScoreSettings settings,
            WeaponStats stats,
            double damageFactor,
            List<Double> partShares) {
        Checks.notNegative("damage", stats.damage());
        Checks.positive("attack_speed", stats.attackSpeed());
        Checks.positive("damage_factor", damageFactor);
        double parts = sum("part share", partShares);
        if (parts >= 1) {
            throw new IllegalArgumentException("part share: must be below 1, but is " + parts);
        }
        double points = stats.damage() * stats.attackSpeed() / damageFactor;
        for (WeaponStats.Strength effect : stats.effects()) {
            Checks.notNegative("effect strength", effect.value());
            points += effect.value() * price(effect.price(), stats.attackSpeed());
        }
        return settings.curve().score(points / (1 - parts) / settings.powerScale());
    }

    /**
     * Checks that the shares of the parts and of a named item's fixed effects are within the limit,
     * for loading data.
     *
     * @throws IllegalArgumentException if they aren't
     */
    public static void checkFixedShares(
            ScoreSettings settings, List<Double> partShares, List<EffectShare> effects) {
        double fixed = sum("part share", partShares);
        for (EffectShare effect : effects) {
            Checks.notNegative("effect share", effect.share());
            if (!effect.rolled()) {
                fixed += effect.share();
            }
        }
        if (fixed > settings.maxShare() + ROUNDING) {
            throw new IllegalArgumentException(
                    "shares: fixed shares add up to "
                            + fixed
                            + ", the limit is "
                            + settings.maxShare());
        }
    }

    /** The factor for every rolled share that keeps all shares within the limit. */
    private static double shrink(
            ScoreSettings settings, List<Double> partShares, List<EffectShare> effects) {
        checkFixedShares(settings, partShares, effects);
        double fixed = sum("part share", partShares);
        double rolled = 0;
        for (EffectShare effect : effects) {
            if (!(effect.maximum() >= 0)) {
                throw new IllegalArgumentException(
                        "effect maximum: must be at least 0, but is " + effect.maximum());
            }
            if (effect.rolled()) {
                rolled += effect.share();
            } else {
                fixed += effect.share();
            }
        }
        double room = Math.max(0, settings.maxShare() - fixed);
        return rolled > room ? room / rolled : 1;
    }

    private static double sum(String name, List<Double> shares) {
        double sum = 0;
        for (double share : shares) {
            Checks.notNegative(name, share);
            sum += share;
        }
        return sum;
    }

    private static double price(Price price, double hitsPerSecond) {
        double points = price.pointsPerUnit(hitsPerSecond);
        Checks.positive("price", points);
        return points;
    }
}
