package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class RopeFlightTest {
    @Test
    void shootsTautAndReelsBackSlack() {
        var rest = RopeFlight.at(-1);
        assertEquals(rest.reach(), RopeFlight.at(24).reach());
        for (int i = 0; i <= 96; i++) {
            double tick = i / 4.;
            var shot = RopeFlight.at(tick);
            assertTrue(shot.reach() >= rest.reach() && shot.reach() <= 8);
            if (tick >= 8 && tick <= 12) assertEquals(new RopeFlight(8, 0), shot);
            else assertTrue(shot.sag() > 0);
        }
        assertEquals(4.25, RopeFlight.at(18).reach());
        assertTrue(RopeFlight.at(18).sag() > rest.sag());
    }

    @Test
    void slackKeepsBothEnds() {
        var a = new Vec3(1, 3, 2);
        var b = new Vec3(-2, 5, 7);
        assertEquals(a, RopeFlight.point(a, b, .5, 0));
        assertEquals(b, RopeFlight.point(a, b, .5, 1));
        assertEquals(3.5, RopeFlight.point(a, b, .5, .5).y);
        assertEquals(a.lerp(b, .25), RopeFlight.point(a, b, 0, .25));
    }
}
