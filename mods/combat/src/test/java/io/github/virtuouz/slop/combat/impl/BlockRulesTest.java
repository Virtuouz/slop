package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The plan's values. */
class BlockRulesTest {
    @Test
    void recoilUsesPreventedDamage() {
        assertEquals(false, BlockRules.heavy(Math.nextDown(6F)));
        assertEquals(true, BlockRules.heavy(6F));
    }

    private static final Vec3 SOUTH = new Vec3(0, 0, 1);

    private static boolean inFront(double degrees, double angle) {
        double turn = Math.toRadians(degrees);
        Vec3 source = new Vec3(Math.sin(turn) * 3, 5, Math.cos(turn) * 3);
        return BlockRules.inFront(SOUTH, Vec3.ZERO, source, angle);
    }

    @Test
    void aPerfectBlockIsRaisedJustBefore() {
        assertTrue(BlockRules.perfect(105, 100, true, 0.25));
        assertFalse(BlockRules.perfect(106, 100, true, 0.25));
        assertTrue(BlockRules.perfect(107, 100, true, 0.35));
        assertFalse(BlockRules.perfect(108, 100, true, 0.35));
        assertFalse(BlockRules.perfect(100, 100, false, 0.25));
    }

    @Test
    void aRaiseSoonAfterLoweringIsNeverPerfect() {
        assertFalse(BlockRules.fresh(109, 100, 0.5));
        assertTrue(BlockRules.fresh(110, 100, 0.5));
    }

    @Test
    void costsGrowWithTheDamageUpToTheMost() {
        assertEquals(11, BlockRules.cost(BlockSettings.DEFAULT, 6));
        assertEquals(40, BlockRules.cost(BlockSettings.DEFAULT, 100));
    }

    @Test
    void whatMakesBlocksBetterHasALimit() {
        BlockSettings settings = BlockSettings.DEFAULT;
        assertEquals(0.4, BlockRules.leak(settings, 0.6, 1), 1e-9);
        assertEquals(0.24, BlockRules.leak(settings, 0.6, 0.75 * 0.8), 1e-9);
        // However much comes together, a fifth gets through, and it costs half.
        assertEquals(0.2, BlockRules.leak(settings, 0.6, 0.01), 1e-9);
        assertEquals(0.2, BlockRules.leak(settings, 0.4, 0), 1e-9);
        assertEquals(5.5, BlockRules.weaponCost(settings, 6, 0), 1e-9);
        assertEquals(6.6, BlockRules.weaponCost(settings, 6, 0.6), 1e-9);
        // A moveset may prevent more by itself, but nothing adds to that.
        assertEquals(0.1, BlockRules.leak(settings, 0.9, 0.5), 1e-9);
        assertEquals(1, BlockRules.leak(settings, 0.6, 5), 1e-9);
    }

    @Test
    void theAngleIsTheWholeOpening() {
        assertTrue(inFront(60, 120));
        assertFalse(inFront(61, 120));
        assertTrue(inFront(-60, 120));
        assertTrue(inFront(90, 180));
        assertFalse(inFront(91, 180));
        assertTrue(inFront(180, 360));
        // Straight from above or below is in front of nothing.
        assertFalse(BlockRules.inFront(SOUTH, Vec3.ZERO, new Vec3(0, 4, 0), 180));
    }
}
