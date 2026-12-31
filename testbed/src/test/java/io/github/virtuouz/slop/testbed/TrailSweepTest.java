package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.testbed.TrailSweep.Edge;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class TrailSweepTest {
    private static Edge wheel(double t) {
        double angle = 4 * Math.PI * t;
        Vec3 tip = new Vec3(3 * Math.cos(angle), 3 * Math.sin(angle), t);
        return new Edge(tip.scale(.5), tip);
    }

    @Test
    void twoTurnsPerTickKeepBothFractionalEndsAndFollowTheCircle() {
        var samples = TrailSweep.sample(.13, 1.53, TrailSweepTest::wheel);
        assertEquals(.13, samples.getFirst().time());
        assertEquals(1.53, samples.getLast().time());
        for (int i = 1; i < samples.size(); i++) {
            var a = samples.get(i - 1);
            var b = samples.get(i);
            var mid = wheel((a.time() + b.time()) / 2);
            assertTrue(a.edge().tip().lerp(b.edge().tip(), .5).distanceTo(mid.tip()) <= .001);
            assertTrue(
                    a.edge().inside().lerp(b.edge().inside(), .5).distanceTo(mid.inside()) <= .001);
        }
    }

    @Test
    void noStripAfterTailPassesAndWidthIsInBlocks() {
        assertTrue(TrailSweep.sample(3, 2, TrailSweepTest::wheel).isEmpty());
        assertEquals(.7, wheel(0).point(.7).distanceTo(wheel(0).tip()), 1e-9);
    }
}
