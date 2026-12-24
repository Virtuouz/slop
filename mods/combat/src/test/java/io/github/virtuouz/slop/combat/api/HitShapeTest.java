package io.github.virtuouz.slop.combat.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Yaw 0 looks toward +z and yaw 90 toward -x, as in the game. */
class HitShapeTest {
    private static final Vec3 EYES = new Vec3(0, 1.62, 0);

    /** A small cube around a point at eye height. */
    private static AABB at(double x, double z) {
        return AABB.ofSize(new Vec3(x, 1.62, z), 0.02, 0.02, 0.02);
    }

    /** A point at a distance and an angle from straight ahead (yaw 0). */
    private static AABB polar(double distance, double degrees) {
        double a = Math.toRadians(degrees);
        return at(-Math.sin(a) * distance, Math.cos(a) * distance);
    }

    private static boolean hits(HitShape shape, AABB box) {
        return shape.hits(EYES, 0, 0, box);
    }

    @Test
    void arcEndsAtItsReachAndAngle() {
        Arc arc = new Arc(3, 90, 3);
        assertTrue(hits(arc, polar(2.95, 0)));
        assertFalse(hits(arc, polar(3.05, 0)));
        for (int side : new int[] {-1, 1}) {
            assertTrue(hits(arc, polar(2, side * 44)));
            assertFalse(hits(arc, polar(2, side * 46)));
        }
        assertFalse(hits(arc, polar(2, 180)));
    }

    @Test
    void arcFollowsTheYaw() {
        Arc arc = new Arc(3, 60, 3);
        assertTrue(arc.hits(EYES, 90, 0, at(-2, 0)));
        assertFalse(arc.hits(EYES, 90, 0, at(2, 0)));
        assertTrue(arc.hits(EYES, -90, 0, at(2, 0)));
        assertTrue(arc.hits(EYES, 450, 0, at(-2, 0)));
    }

    @Test
    void arcTouchesABoxWhoseMiddleIsOutside() {
        // A wide box whose nearest point is to the side, but which reaches into the slice.
        assertTrue(hits(new Arc(3, 30, 3), new AABB(0.3, 1, 2, 4, 2, 2.5)));
        // The attacker stands inside the box.
        assertTrue(hits(new Arc(3, 30, 3), new AABB(-1, 0, -1, 1, 2, 1)));
    }

    @Test
    void arcsWiderThanHalfACircleLeaveAGapBehind() {
        Arc arc = new Arc(3, 270, 3);
        assertTrue(hits(arc, polar(2, 134)));
        assertFalse(hits(arc, polar(2, 136)));
        assertTrue(hits(new Arc(3, 360, 3), polar(2, 180)));
    }

    @Test
    void arcAgreesWithSamplingTheBox() {
        Random random = new Random(63);
        for (int test = 0; test < 3000; test++) {
            Arc arc = new Arc(1 + random.nextDouble() * 3, 5 + random.nextDouble() * 350, 3);
            double x = random.nextDouble() * 8 - 4;
            double z = random.nextDouble() * 8 - 4;
            AABB box =
                    new AABB(x, 1, z, x + random.nextDouble() * 2, 2, z + random.nextDouble() * 2);
            // Standing inside the box always hits, and the samples would miss that.
            boolean sampled = x <= 0 && box.maxX >= 0 && z <= 0 && box.maxZ >= 0;
            for (int i = 0; i <= 100 && !sampled; i++) {
                for (int j = 0; j <= 100 && !sampled; j++) {
                    double px = box.minX + box.getXsize() * i / 100;
                    double pz = box.minZ + box.getZsize() * j / 100;
                    double angle = Math.toDegrees(Math.atan2(-px, pz));
                    sampled =
                            Math.hypot(px, pz) <= arc.reach() && Math.abs(angle) <= arc.angle() / 2;
                }
            }
            if (sampled) {
                assertTrue(hits(arc, box), arc + " " + box);
            } else if (hits(arc, box)) {
                // Only a corner between the sample points may be missed by sampling.
                assertTrue(hits(box, arc, 0.05), arc + " " + box);
            }
        }
    }

    /** Whether the hit is so marginal that a slightly smaller slice would miss. */
    private static boolean hits(AABB box, Arc arc, double margin) {
        return !hits(new Arc(arc.reach() - margin, Math.max(1, arc.angle() - 8), 3), box);
    }

    @Test
    void arcIsABandThatTiltsWithTheLook() {
        Arc arc = new Arc(3, 90, 2);
        AABB low = new AABB(-0.2, 0, 2, 0.2, 0.4, 2.4);
        AABB high = new AABB(-0.2, 3, 2, 0.2, 3.5, 2.4);
        assertFalse(hits(arc, low));
        assertFalse(hits(arc, high));
        assertTrue(arc.hits(EYES, 0, 30, low));
        assertTrue(arc.hits(EYES, 0, -30, high));
        assertFalse(arc.hits(EYES, 0, -30, low));
    }

    @Test
    void circleSurroundsItsMiddle() {
        Circle circle = new Circle(2, 0, 3);
        assertTrue(hits(circle, polar(1.95, 180)));
        assertFalse(hits(circle, polar(2.05, 180)));
        Circle slam = new Circle(1, 2, 3);
        assertTrue(hits(slam, at(0, 2.9)));
        assertFalse(hits(slam, at(0, 0.9)));
        assertTrue(slam.hits(EYES, 90, 0, at(-2, 0)));
        assertFalse(hits(circle, at(0, 1).move(0, 2, 0)));
        assertEquals(3, slam.range());
    }

    @Test
    void lineFollowsTheLook() {
        Line line = new Line(3, 0.5);
        assertTrue(hits(line, at(0.24, 2)));
        assertFalse(hits(line, at(0.3, 2)));
        assertTrue(hits(line, at(0, 2.95)));
        assertFalse(hits(line, at(0, 3.05)));
        assertFalse(hits(line, at(0, -1)));
        AABB above = AABB.ofSize(new Vec3(0, 3.62, 0), 0.1, 0.1, 0.1);
        assertFalse(hits(line, above));
        assertTrue(line.hits(EYES, 0, -90, above));
    }

    @Test
    void shapesCanReachFurther() {
        for (HitShape shape : new HitShape[] {new Arc(3, 90, 3), new Line(3, 0.5)}) {
            assertFalse(hits(shape, at(0, 3.4)));
            assertTrue(hits(shape.longer(0.5), at(0, 3.4)));
        }
        assertTrue(hits(new Circle(3, 0, 3).longer(0.5), at(0, 3.4)));
    }
}
