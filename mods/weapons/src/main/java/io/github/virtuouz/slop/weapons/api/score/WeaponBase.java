package io.github.virtuouz.slop.weapons.api.score;

import io.github.virtuouz.slop.core.api.gear.score.Checks;

/**
 * What the weapon type, handle and materials give a weapon before its score.
 *
 * @param attackSpeed hits per second of the type
 * @param speedFactor of the handle
 * @param damageFactor of the type
 * @param materialFactor of the materials, on the damage of a hit alone. What it takes pays for what
 *     the materials give, so the score stays, and effects and enchantments keep their strength
 */
public record WeaponBase(
        double attackSpeed, double speedFactor, double damageFactor, double materialFactor) {
    public static final double MIN_ATTACK_SPEED = 0.5;
    // Vanilla ignores most of a hit that lands within 10 ticks of the last one.
    public static final double MAX_ATTACK_SPEED = 2.0;

    public WeaponBase {
        Checks.positive("attack_speed", attackSpeed);
        Checks.positive("speed_factor", speedFactor);
        Checks.positive("damage_factor", damageFactor);
        Checks.positive("material_factor", materialFactor);
    }

    /** Of materials that take no damage. */
    public WeaponBase(double attackSpeed, double speedFactor, double damageFactor) {
        this(attackSpeed, speedFactor, damageFactor, 1);
    }

    /** The attack speed the finished weapon has. */
    public double hitsPerSecond() {
        return Math.clamp(attackSpeed * speedFactor, MIN_ATTACK_SPEED, MAX_ATTACK_SPEED);
    }
}
