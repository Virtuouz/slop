package io.github.virtuouz.slop.core.api.gear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import io.github.virtuouz.slop.core.api.gear.score.GearScore.Extras;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import org.junit.jupiter.api.Test;

class GearScoreTest {
    @Test
    void craftedIronIsAHundred() {
        assertEquals(100, GearScore.of(1, Extras.NONE, 0, 0));
    }

    @Test
    void whatIsBetterScoresMore() {
        double plain = GearScore.of(1.2, Extras.NONE, 1, 0);
        assertTrue(GearScore.of(1.3, Extras.NONE, 1, 0) > plain);
        assertTrue(GearScore.of(1.2, Extras.NONE, 2, 0) > plain);
        assertTrue(GearScore.of(1.2, Extras.NONE, 1, 1) > plain);
        assertTrue(GearScore.of(1.2, new Extras(1.1, 1, 1, 0), 1, 0) > plain);
        assertTrue(GearScore.of(1.2, new Extras(1, 1.1, 1, 0), 1, 0) > plain);
        assertTrue(GearScore.of(1.2, new Extras(1, 1, 1.1, 0), 1, 0) > plain);
        assertTrue(GearScore.of(1.2, new Extras(1, 1, 1, 2), 1, 0) > plain);
    }

    @Test
    void aScoreSaysTheStrengthItNeeds() {
        Extras extras = new Extras(1.05, 1.3, 0.9, 2);
        assertEquals(
                1.37, GearScore.strength(GearScore.of(1.37, extras, 2, 1), extras, 2, 1), 1e-9);
        assertEquals(0, GearScore.strength(5, extras, 3, 2));
    }

    @Test
    void theUsualScoresOfTheSourcesOverlap() {
        ScoreRange chest = GearScore.usual(GearSource.CHEST);
        ScoreRange strong = GearScore.usual(GearSource.STRONG_MOB);
        ScoreRange boss = GearScore.usual(GearSource.BOSS);
        assertTrue(chest.min() < strong.min() && strong.min() < boss.min());
        assertTrue(strong.min() < chest.max() && boss.min() < chest.max());
        assertTrue(chest.max() < strong.max() && strong.max() < boss.max());
    }
}
