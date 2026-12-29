package io.github.virtuouz.slop.bosses.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.GeoBone;

class AvelineTest {
    @Test
    void theLowerPointSupportsHerAndTheScythe() {
        GeoBone hips = new GeoBone(null, "hips", false, 0.0, false, false);
        GeoBone shaft = new GeoBone(null, "scythe", false, 0.0, false, false);
        GeoBone left = new GeoBone(hips, "tip_left", false, 0.0, false, false);
        GeoBone right = new GeoBone(hips, "tip_right", false, 0.0, false, false);
        hips.setPosY(-3);
        shaft.setPosY(7);
        right.setPivotY(9);
        BossModel.supportPoints(left, right, hips, shaft);
        assertEquals(1.6F, Aim.height(left), 0.001F);
        assertEquals(10.6F, Aim.height(right), 0.001F);
        assertEquals(10, shaft.getPosY() - hips.getPosY(), 0.001F);

        // A foot already in the air must not be pulled back down.
        hips.setPosY(4);
        BossModel.supportPoints(right, left, hips, shaft);
        assertEquals(4, hips.getPosY());
    }
}
