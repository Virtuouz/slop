package io.github.virtuouz.slop.weapons.api.score;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.gear.score.EffectShare;
import io.github.virtuouz.slop.core.api.gear.score.Price;
import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ScoresTest {
    private static final ScoreSettings SETTINGS = ScoreSettings.DEFAULT;
    private static final WeaponBase SWORD = new WeaponBase(1.6, 1, 1.0);
    private static final WeaponBase DAGGER = new WeaponBase(2.0, 1, 0.9);
    private static final WeaponBase HAMMER = new WeaponBase(0.8, 1, 1.1);

    private static WeaponStats plain(double score, WeaponBase base) {
        return Scores.build(SETTINGS, score, base, List.of(), List.of());
    }

    @Test
    void workedExample() {
        List<Double> handle = List.of(0.06);
        WeaponStats stats =
                Scores.build(
                        SETTINGS,
                        0.72,
                        HAMMER,
                        handle,
                        List.of(
                                EffectShare.rolled(0.12, Price.damagePerSecond()),
                                EffectShare.rolled(0.08, Price.perUnit(0.35))));

        assertEquals(16.32, SETTINGS.budget(0.72), 0.005);
        assertEquals(2.45, stats.effects().get(0).value(), 0.005);
        assertEquals(3.73, stats.effects().get(1).value(), 0.005);
        assertEquals(16.61, stats.damage(), 0.005);
        assertEquals(12.08, stats.damage() * 0.8 / 1.1, 0.005);
        assertEquals(4, Tiers.of(0.72));
        assertEquals(0.72, Scores.evaluate(SETTINGS, stats, 1.1, handle), 1e-9);
    }

    @Test
    void plainWeaponTable() {
        double[][] rows = {
            {0.3, 7.0, 5.0, 15.4},
            {0.5, 8.0, 5.8, 17.6},
            {0.9, 12.0, 8.6, 26.4},
        };
        for (double[] row : rows) {
            assertEquals(row[1], plain(row[0], SWORD).damage(), 0.05);
            assertEquals(row[2], plain(row[0], DAGGER).damage(), 0.05);
            assertEquals(row[3], plain(row[0], HAMMER).damage(), 0.05);
        }
    }

    @Test
    void curveRunsThroughItsPoints() {
        for (PowerCurve.Point point : PowerCurve.DEFAULT.points()) {
            assertEquals(point.budget(), PowerCurve.DEFAULT.budget(point.score()), 1e-9);
            assertEquals(point.score(), PowerCurve.DEFAULT.score(point.budget()), 1e-9);
        }
        assertEquals(8.8, PowerCurve.DEFAULT.budget(0.05), 1e-9);
    }

    @Test
    void curveMustRise() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new PowerCurve(
                                List.of(
                                        new PowerCurve.Point(0, 8),
                                        new PowerCurve.Point(0.5, 8),
                                        new PowerCurve.Point(1, 9))));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        new PowerCurve(
                                List.of(new PowerCurve.Point(0, 8), new PowerCurve.Point(0.9, 9))));
    }

    @Test
    void tiersIncludeTheirLowerEnd() {
        assertEquals(1, Tiers.of(0));
        assertEquals(1, Tiers.of(0.19999));
        assertEquals(2, Tiers.of(0.2));
        assertEquals(3, Tiers.of(0.4));
        assertEquals(4, Tiers.of(0.6));
        assertEquals(5, Tiers.of(0.8));
        assertEquals(5, Tiers.of(1));
    }

    @Test
    void borderScoreKeepsItsTierThroughStats() {
        for (int tier = 2; tier <= Tiers.COUNT; tier++) {
            double score = Tiers.score(tier, tier, 0);
            WeaponStats stats = plain(score, HAMMER);
            assertEquals(tier, Tiers.of(Scores.evaluate(SETTINGS, stats, 1.1, List.of())));
        }
    }

    @Test
    void requestedTiersRollEvenly() {
        assertEquals(0.6, Tiers.score(4, 5, 0), 1e-9);
        assertEquals(0.8, Tiers.score(4, 5, 0.5), 1e-9);
        assertEquals(1, Tiers.score(4, 5, Math.nextDown(1.0)), 1e-9);
        for (int tier = 1; tier <= Tiers.COUNT; tier++) {
            assertEquals(tier, Tiers.of(Tiers.score(tier, tier, Math.nextDown(1.0))));
        }
        assertThrows(IllegalArgumentException.class, () -> Tiers.score(5, 4, 0));
        assertThrows(IllegalArgumentException.class, () -> Tiers.score(0, 2, 0));
    }

    @Test
    void rolledSharesShrinkToTheLimit() {
        Price price = Price.perUnit(1);
        WeaponStats stats =
                Scores.build(
                        SETTINGS,
                        0.5,
                        SWORD,
                        List.of(0.1),
                        List.of(EffectShare.rolled(0.4, price), EffectShare.rolled(0.2, price)));
        // 0.3 is left for the effects, so both get half.
        assertEquals(0.2 * 12.8, stats.effects().get(0).value(), 1e-9);
        assertEquals(0.1 * 12.8, stats.effects().get(1).value(), 1e-9);
        assertEquals(0.6 * 12.8 / 1.6, stats.damage(), 1e-9);
    }

    @Test
    void namedSharesDontShrinkAndMayNotBeOverTheLimit() {
        Price price = Price.perUnit(1);
        WeaponStats stats =
                Scores.build(
                        SETTINGS,
                        0.5,
                        SWORD,
                        List.of(0.06),
                        List.of(EffectShare.named(0.34, price), EffectShare.rolled(0.1, price)));
        assertEquals(0.34 * 12.8, stats.effects().get(0).value(), 1e-9);
        assertEquals(0, stats.effects().get(1).value(), 1e-9);

        List<EffectShare> tooMuch = List.of(EffectShare.named(0.35, price));
        assertThrows(
                IllegalArgumentException.class,
                () -> Scores.checkFixedShares(SETTINGS, List.of(0.06), tooMuch));
        assertThrows(
                IllegalArgumentException.class,
                () -> Scores.build(SETTINGS, 0.5, SWORD, List.of(0.06), tooMuch));
    }

    @Test
    void unusedPointsGoBackToDamage() {
        EffectShare swiftness = EffectShare.rolled(0.2, Price.perUnit(10)).withMaximum(0.1);
        WeaponStats stats = Scores.build(SETTINGS, 0.5, SWORD, List.of(), List.of(swiftness));
        assertEquals(0.1, stats.effects().get(0).value(), 1e-9);
        // 1 point is spent instead of 2.56.
        assertEquals((12.8 - 1) / 1.6, stats.damage(), 1e-9);
        assertEquals(0.5, Scores.evaluate(SETTINGS, stats, 1, List.of()), 1e-9);
    }

    @Test
    void powerScaleScalesTheBudgetButNotTheScore() {
        ScoreSettings doubled = new ScoreSettings(PowerCurve.DEFAULT, 2, 0.4);
        WeaponStats stats = Scores.build(doubled, 0.5, SWORD, List.of(), List.of());
        assertEquals(16, stats.damage(), 1e-9);
        assertEquals(0.5, Scores.evaluate(doubled, stats, 1, List.of()), 1e-9);
    }

    @Test
    void attackSpeedIsLimited() {
        assertEquals(2.0, new WeaponBase(1.8, 1.5, 1).hitsPerSecond());
        assertEquals(0.5, new WeaponBase(0.6, 0.5, 1).hitsPerSecond());
        WeaponStats fast = plain(0.5, new WeaponBase(4, 1, 1));
        assertEquals(2.0, fast.attackSpeed());
        assertEquals(6.4, fast.damage(), 1e-9);
    }

    @Test
    void otherWeaponsAreRated() {
        assertEquals(0.5, rate(8, 1.6), 1e-9); // netherite sword
        assertEquals(0.3, rate(7, 1.6), 1e-9); // diamond sword
        assertEquals(0, rate(4, 1.6), 1e-9); // wooden sword
        assertEquals(1, rate(100, 1.6), 1e-9);
        // Faster than the limit of our own weapons, and rated by what it does.
        assertEquals(0.5, rate(3.2, 4), 1e-9);
    }

    private static double rate(double damage, double attackSpeed) {
        return Scores.evaluate(SETTINGS, WeaponStats.plain(damage, attackSpeed), 1, List.of());
    }

    @Test
    void numbersThatAreNotFiniteOrNegativeAreRejected() {
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -0.1}) {
            assertThrows(IllegalArgumentException.class, () -> new WeaponBase(bad, 1, 1));
            assertThrows(IllegalArgumentException.class, () -> new WeaponBase(1, bad, 1));
            assertThrows(IllegalArgumentException.class, () -> new WeaponBase(1, 1, bad));
            assertThrows(IllegalArgumentException.class, () -> Price.perUnit(bad));
            assertThrows(
                    IllegalArgumentException.class,
                    () -> new ScoreSettings(PowerCurve.DEFAULT, bad, 0.4));
            assertThrows(
                    IllegalArgumentException.class,
                    () -> new ScoreSettings(PowerCurve.DEFAULT, 1, bad));
            assertThrows(IllegalArgumentException.class, () -> plain(bad, SWORD));
            assertThrows(
                    IllegalArgumentException.class,
                    () -> Scores.build(SETTINGS, 0.5, SWORD, List.of(bad), List.of()));
        }
    }

    @Test
    void brokenWeaponBecomesPlainTierOne() {
        EffectShare broken = EffectShare.rolled(Double.NaN, Price.perUnit(1));
        List<String> log = new ArrayList<>();
        WeaponStats stats =
                Scores.buildOrPlain(
                        SETTINGS,
                        SETTINGS.curve().budget(0.9),
                        HAMMER,
                        List.of(),
                        List.of(broken),
                        log::add);
        assertEquals(plain(0, HAMMER), stats);
        assertEquals(1, log.size());
        assertTrue(log.getFirst().startsWith("effect share"), log.getFirst());
    }

    @Test
    void randomWeaponsGiveBackTheirScore() {
        Random random = new Random(70);
        for (int i = 0; i < 10_000; i++) {
            ScoreSettings settings =
                    new ScoreSettings(PowerCurve.DEFAULT, 0.25 + random.nextDouble() * 3, 0.4);
            WeaponBase base =
                    new WeaponBase(
                            0.4 + random.nextDouble() * 2,
                            0.7 + random.nextDouble() * 0.6,
                            0.5 + random.nextDouble());
            double score = random.nextDouble();
            List<Double> parts = new ArrayList<>();
            for (int p = random.nextInt(3); p > 0; p--) {
                parts.add(random.nextDouble() * 0.15);
            }
            List<EffectShare> effects = new ArrayList<>();
            for (int e = random.nextInt(4); e > 0; e--) {
                Price price =
                        random.nextBoolean()
                                ? Price.damagePerSecond()
                                : Price.perUnit(0.05 + random.nextDouble() * 20);
                EffectShare effect = EffectShare.rolled(random.nextDouble() * 0.3, price);
                if (random.nextBoolean()) {
                    effect = effect.withMaximum(random.nextDouble() * 3);
                }
                effects.add(effect);
            }

            WeaponStats stats = Scores.build(settings, score, base, parts, effects);
            assertTrue(stats.damage() > 0);
            assertEquals(score, Scores.evaluate(settings, stats, base.damageFactor(), parts), 0.01);
        }
    }
}
