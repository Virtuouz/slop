package io.github.virtuouz.slop.weapons.api.score;

import io.github.virtuouz.slop.core.api.gear.score.Price;
import java.util.List;

/**
 * What a weapon does. Nothing is rounded; only the tooltip rounds.
 *
 * @param damage of one hit, all of it, including what a player does without a weapon
 * @param attackSpeed hits per second
 * @param effects in the order they were given
 */
public record WeaponStats(double damage, double attackSpeed, List<Strength> effects) {
    /** How strong one effect is, in its own unit, and what it costs. */
    public record Strength(Price price, double value) {}

    public WeaponStats {
        effects = List.copyOf(effects);
    }

    /** A weapon without effects, such as a vanilla one. */
    public static WeaponStats plain(double damage, double attackSpeed) {
        return new WeaponStats(damage, attackSpeed, List.of());
    }
}
