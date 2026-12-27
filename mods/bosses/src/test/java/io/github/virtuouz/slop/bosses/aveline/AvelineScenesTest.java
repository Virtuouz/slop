package io.github.virtuouz.slop.bosses.aveline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.bosses.beast.Drawn;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.entity.Look;
import org.junit.jupiter.api.Test;

/** What is heard comes when it is seen. */
class AvelineScenesTest {
    private static final double SCALE = 0.3175;

    private final Drawn drawn = new Drawn("aveline");

    private double[] piece(String piece, double tick) {
        return drawn.bounds(
                bone -> bone.equals("s3_ash_" + piece), "death", Math.max(0, tick) / 20, SCALE);
    }

    @Test
    void everyPieceStrikesTheGroundWithItsSound() {
        for (AvelineMoments.Drop drop : AvelineMoments.DROPS) {
            double[] lands = piece(drop.piece(), drop.tick());
            assertEquals(0, lands[1], 0.12, drop.piece() + " lies there");
            double before = piece(drop.piece(), drop.tick() - 3)[1];
            assertTrue(before > 0.25, drop.piece() + " still falls: " + before);
            assertEquals(drop.right(), (lands[0] + lands[3]) / 2, 0.4, drop.piece() + " right");
            assertEquals(drop.ahead(), (lands[2] + lands[5]) / 2, 0.4, drop.piece() + " ahead");
        }
    }

    @Test
    void herBodyStaysForAllOfHerDeath() {
        double settings = BossConfig.DEFAULT.bosses().aveline().deathSeconds();
        assertEquals(drawn.seconds("death") + Look.blendTicks("death") / 20.0, settings, 0.01);
    }
}
