package io.github.virtuouz.slop.weapons.api.score;

import java.util.function.DoubleUnaryOperator;

/**
 * How much a damage enchantment counts on a weapon. It is worth the same number of power points on
 * every weapon: as many as on a plain sword of vanilla, so Sharpness V is worth 3 x 1.6 = 4.8. A
 * fast weapon therefore gets less per hit and a slow one more.
 *
 * <p>This is the only place that decides it. The score and tier never count enchantments.
 */
public final class EnchantmentPower {
    /** Hits per second of vanilla's swords, with a damage factor of 1. */
    public static final double SWORD_SPEED = 1.6;

    private EnchantmentPower() {}

    /** What one point of damage on a vanilla sword is per hit of this weapon. */
    public static double perHit(WeaponBase base) {
        return SWORD_SPEED * base.damageFactor() / base.hitsPerSecond();
    }

    /**
     * The damage of a hit with enchantments. They are asked about the hit a vanilla sword of the
     * same power would make, and what they add to it is turned back into this weapon's hit. So flat
     * damage is scaled, and a part of the damage stays the same part.
     *
     * @param damage of the hit without enchantments
     * @param perHit see {@link #perHit}; 0 if enchantments add nothing
     * @param enchantments what vanilla makes of a hit's damage
     */
    public static double damage(double damage, double perHit, DoubleUnaryOperator enchantments) {
        if (perHit <= 0) {
            return damage;
        }
        double sword = damage / perHit;
        return damage + (enchantments.applyAsDouble(sword) - sword) * perHit;
    }
}
