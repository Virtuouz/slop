package io.github.virtuouz.slop.weapons.api.score;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class EnchantmentPowerTest {
    // The shipped types, and a slower and a faster handle.
    private static final List<WeaponBase> BASES =
            List.of(
                    new WeaponBase(1.6, 1, 1),
                    new WeaponBase(2.0, 1, 0.9),
                    new WeaponBase(0.8, 1, 1.1),
                    new WeaponBase(1.6, 0.9, 1),
                    new WeaponBase(0.8, 1.15, 1.1));

    @Test
    void sharpnessIsWorthTheSamePointsOnEveryWeapon() {
        ScoreSettings settings = ScoreSettings.DEFAULT;
        for (int level = 1; level <= 5; level++) {
            double sharpness = 0.5 * level + 0.5;
            for (double score : new double[] {0.1, 0.5, 0.9}) {
                for (WeaponBase base : BASES) {
                    double plain =
                            Scores.build(settings, score, base, List.of(), List.of()).damage();
                    double enchanted =
                            EnchantmentPower.damage(
                                    plain, EnchantmentPower.perHit(base), hit -> hit + sharpness);
                    double points =
                            (enchanted - plain) * base.hitsPerSecond() / base.damageFactor();
                    assertEquals(sharpness * 1.6, points, 1e-9, base + " " + level);
                    assertEquals(
                            sharpness * 1.6 / settings.budget(score),
                            points / settings.budget(score),
                            1e-9);
                }
            }
        }
    }

    @Test
    void aPartOfTheDamageStaysTheSamePart() {
        for (WeaponBase base : BASES) {
            double perHit = EnchantmentPower.perHit(base);
            assertEquals(12, EnchantmentPower.damage(10, perHit, hit -> hit * 1.2), 1e-9);
        }
    }

    @Test
    void aBrokenWeaponGainsNothing() {
        assertEquals(1, EnchantmentPower.damage(1, 0, hit -> hit + 3), 1e-9);
    }
}
