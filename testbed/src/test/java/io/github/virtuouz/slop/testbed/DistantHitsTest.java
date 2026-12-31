package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class DistantHitsTest {
    @Test
    void sidewaysCheckAndGatherPrecedeClosure() {
        var path = DistantHits.RUNNER;
        var a = DistantHits.mark(path, 791).feet();
        var b = DistantHits.mark(path, 803).feet();
        var c = DistantHits.mark(path, 814).feet();
        assertTrue(Math.abs(a.x - b.x) < .1 && b.z > a.z);
        assertTrue(c.x < b.x - 2 && c.z > b.z);
        var hurt = DistantHits.hurt();
        var beam = DistantHits.beam();
        for (int f = 829; f <= 881; f++) {
            var p = hurt.pose(f);
            for (String foot : new String[] {"leg_r", "leg_l"}) {
                var sole = p.get(foot).point(new Vector3f(0, 12, 0));
                assertEquals(0, sole.y, .4);
            }
        }
        var open = beam.pose(860);
        var shut = beam.pose(876);
        assertTrue(open.get("west").at().distance(open.get("east").at()) > 30);
        assertTrue(shut.get("west").at().distance(shut.get("east").at()) < 1);
    }

    @Test
    void gripsStayOnBothPlayersThroughThePullback() {
        var scene = Scene.load("s09");
        var runner = DistantHits.hurt();
        var knight = DistantHits.beam();
        for (int i = 0; scene.time(i) < scene.end(); i++) {
            float frame = DistantHits.FIRST + i;
            var p = runner.pose(frame);
            var s = knight.pose(frame);
            assertEquals(p.get("hand_r").at(), p.get("blade_r").at());
            assertEquals(p.get("hand_l").at(), p.get("blade_l").at());
            assertEquals(s.get("hand_r").at(), s.get("blade_r").at());
        }
    }
}
