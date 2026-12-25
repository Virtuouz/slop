package io.github.virtuouz.slop.weapons.api.score;

import io.github.virtuouz.slop.core.api.gear.score.Checks;

/**
 * What the weapon type and handle give a weapon before its score.
 *
 * @param attackSpeed hits per second of the type
 * @param speedFactor of the handle
 * @param damageFactor of the type
 */
public record WeaponBase(double attackSpeed, double speedFactor, double damageFactor) {
    public static final double MIN_ATTACK_SPEED = 0.5;
    // Vanilla ignores most of a hit that lands within 10 ticks of the last one.
    public static final double MAX_ATTACK_SPEED = 2.0;

    public WeaponBase {
        Checks.positive("attack_speed", attackSpeed);
        Checks.positive("speed_factor", speedFactor);
        Checks.positive("damage_factor", damageFactor);
    }

    /** The attack speed the finished weapon has. */
    public double hitsPerSecond() {
        return Math.clamp(attackSpeed * speedFactor, MIN_ATTACK_SPEED, MAX_ATTACK_SPEED);
    }
}
