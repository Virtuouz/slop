package io.github.virtuouz.slop.combat.impl.weapon;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WinchTest {
    private final Winch.Line line = new Winch.Line(11.6, 12, .20);

    private Winch.Line.Step step(Vec3 p, Vec3 v, double length, double side, boolean release) {
        return line.step(p, v, length, 0, 0, side, 0, release, (a, b) -> true);
    }

    @Test
    void passiveSwing() {
        Vec3 p = new Vec3(5, -3, 0), v = new Vec3(0, 0, .43);
        double length = p.length();
        for (int i = 0; i < 80; i++) {
            double energy = .5 * v.lengthSqr() + .08 * p.y;
            var s = line.step(p, v, length, i, 0, 0, 0, false, (a, b) -> true, false);
            v = s.velocity();
            p = p.add(v);
            assertTrue(s.attached());
            assertTrue(p.length() <= length + 1e-8);
            assertTrue(.5 * v.lengthSqr() + .08 * p.y <= energy + 1e-7);
        }
    }

    @Test
    void mirrored() {
        Vec3 p = new Vec3(0, -5, 2);
        var a = step(p, Vec3.ZERO, 6, 1, false);
        var b = step(p, Vec3.ZERO, 6, -1, false);
        assertEquals(a.velocity().multiply(-1, 1, 1), b.velocity());
        assertTrue(a.velocity().x > 0);
    }

    @Test
    void releaseKeepsMomentum() {
        var v = new Vec3(.52, .21, -.14);
        var result = step(new Vec3(0, -5, 0), v, 6, 1, true);
        assertFalse(result.attached());
        assertEquals(v, result.velocity());
    }

    @Test
    void sweptWall() {
        var result =
                line.step(
                        new Vec3(-.2, -4, 0),
                        new Vec3(.6, 0, 0),
                        6,
                        2,
                        0,
                        0,
                        0,
                        false,
                        (a, b) -> a.x * b.x > 0);
        assertFalse(result.attached());
        assertEquals(Vec3.ZERO, result.velocity());
    }

    @Test
    void payoutLimit() {
        var p = new Vec3(0, 0, -14);
        var result = line.step(p, new Vec3(0, 0, -.9), 14, 0, 0, 0, -1, false, (a, b) -> true);
        assertTrue(p.add(result.velocity()).length() <= 14);
        assertTrue(result.length() <= 14);
    }

    @Test
    void immutableServerBudget() {
        for (double start : new double[] {2, 12})
            for (double extra : new double[] {.10, .20, .25}) {
                var rope = new Winch.Line(start, 12, extra);
                double length = start;
                for (int i = 0; i < 96; i++) {
                    var p = new Vec3(0, 0, -length);
                    var s =
                            rope.step(
                                    p,
                                    Vec3.ZERO,
                                    length,
                                    i,
                                    0,
                                    0,
                                    i % 24 < 6 ? 1 : -1,
                                    false,
                                    (a, b) -> true);
                    length = s.length();
                    assertTrue(length <= start + 12 * extra);
                    assertTrue(rope.valid(p.add(s.velocity()).length(), s.velocity().length(), i));
                    assertFalse(rope.valid(start + 12 * extra + .001, 0, i));
                }
            }
        assertThrows(IllegalArgumentException.class, () -> new Winch.Line(4, 12, .26));
        assertFalse(line.valid(3, .96, 1));
        assertFalse(line.valid(3, 0, 100));
    }

    @Test
    void softStop() {
        Vec3 p = new Vec3(0, -13.64, 0), v = new Vec3(0, -.24, 0);
        double length = p.length();
        for (int i = 0; i < 3; i++) {
            var s = line.step(p, v, length, i, 0, 0, -1, false, (a, b) -> true);
            assertTrue(s.attached());
            assertTrue(Math.abs(s.velocity().y - v.y) < .125);
            v = s.velocity();
            length = s.length();
            p = p.add(v);
        }
        assertTrue(Math.abs(v.y) < .08);
    }

    @Test
    void localSteeringDuringThreeTickRoundTrip() {
        // The server reports limits and the bite once. No corrections are available for 150 ms.
        Vec3 p = new Vec3(0, -6, -4), v = new Vec3(.2, .2, 0);
        double length = p.length();
        for (int i = 0; i < 3; i++) {
            var s = line.step(p, v, length, i, 0, 1, 0, false, (a, b) -> true);
            assertTrue(s.velocity().x > v.x);
            assertTrue(s.velocity().distanceTo(v) < .15);
            p = p.add(s.velocity());
            v = s.velocity();
            length = s.length();
            assertTrue(line.valid(p.length(), v.length(), i));
        }
    }

    @Test
    void checkEveryPacketAgainstTheSameLatch() {
        var rope = new Winch.Line(8, 10, .2);
        assertTrue(rope.valid(9.6, .8, 99));
        assertFalse(rope.valid(10.1, .5, 99));
        assertFalse(rope.valid(9.6, 1, 99));
        assertFalse(rope.valid(9.6, 0, 100));
        assertFalse(rope.valid(Double.NaN, 0, 99));
    }
}
