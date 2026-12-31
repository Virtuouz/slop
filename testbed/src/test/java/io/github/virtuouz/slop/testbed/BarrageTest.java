package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BarrageTest {
    @Test
    void crossAboveCrown() {
        assertTrue(gap(860) > 2);
        assertTrue(gap(876) < .3);
        assertTrue(gap(898) > 2);
    }

    private double gap(double f) {
        return Barrage.jaw(f, -1, Barrage.follow(f, -1))
                .pivot()
                .distanceTo(Barrage.jaw(f, 1, Barrage.follow(f, 1)).pivot());
    }

    @Test
    void bothStreamsTrailTheRunner() {
        var sides = new HashSet<Integer>();
        for (var shot : Barrage.STREAM) {
            var jaw = Barrage.jaw(shot.release(), shot.side(), Vec3.ZERO);
            assertEquals(jaw.muzzle(), shot.from());
            assertEquals(jaw.target(), shot.to());
            assertTrue(shot.to().x > Barrage.step(shot.hit()) + 1);
            assertTrue(shot.to().z > 1);
            if (shot.release() <= 1155 && shot.hit() > 1155) sides.add(shot.side());
        }
        assertEquals(2, sides.size());
    }
}
