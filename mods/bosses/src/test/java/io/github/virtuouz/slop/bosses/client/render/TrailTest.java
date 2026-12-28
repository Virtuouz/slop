package io.github.virtuouz.slop.bosses.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.DoubleFunction;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class TrailTest {
    private static final Trails.Swing SWING = new Trails.Swing(12, 0.4, 0.5);
    private static final Trails.Limb BODY = new Trails.Limb("head", "hips", 0.4);

    /** A chain of three links and one loose plate, one block in front of a body. */
    private static final Trails BOTH =
            new Trails(
                    List.of(),
                    List.of(BODY),
                    List.of(
                            new Trails.Chains(
                                    List.of(0), List.of(List.of("a", "b", "c")), 0, SWING, 10, 30)),
                    List.of(
                            new Trails.Floating(
                                    List.of(0), List.of("plate"), SWING, 0.6, 40, 0.3)));

    /** She stands, races two blocks ahead while she turns half round, and stands again. */
    private static Trail.Pose races(double time) {
        double share = Math.clamp((time - 0.5) / 0.25, 0, 1);
        return pose(new Vector3d(0, 2, -4 * share), Math.PI * share);
    }

    private static Trail.Pose pose(Vector3d chest, double yaw) {
        Quaterniond turn = new Quaterniond().rotationY(yaw);
        Vector3d[] at = new Vector3d[4];
        Vector3d[] way = new Vector3d[3];
        for (int i = 0; i < 3; i++) {
            at[i] = turn.transform(new Vector3d(0, -0.4 * i, 0.5)).add(chest);
            way[i] = new Vector3d(0, -0.4, 0);
        }
        at[3] = turn.transform(new Vector3d(0, 0, -1)).add(chest);
        Vector3d[][] body = {{new Vector3d(chest), new Vector3d(chest).sub(0, 1, 0)}};
        return new Trail.Pose(at, way, new Quaterniond[] {turn}, body, 0);
    }

    /** What is shown at a moment, at so many frames a second. */
    private static Trail.Off[] shown(
            Trails trails, DoubleFunction<Trail.Pose> moves, int rate, double end) {
        Trail trail = new Trail(trails);
        Trail.Off[] off = {};
        for (int i = 0; i <= Math.round(end * rate); i++) {
            off = trail.show(i / (double) rate, moves.apply(i / (double) rate));
        }
        return off;
    }

    @Test
    void everyFrameRateShowsTheSame() {
        for (double end : new double[] {0.6, 0.7, 0.8, 1, 1.5}) {
            Trail.Off[] usual = shown(BOTH, TrailTest::races, 60, end);
            for (int rate : new int[] {30, 144}) {
                Trail.Off[] other = shown(BOTH, TrailTest::races, rate, end);
                for (int i = 0; i < usual.length; i++) {
                    String what = rate + " a second, part " + i + " at " + end;
                    assertEquals(0, usual[i].way().distance(other[i].way()), 0.05, what);
                    assertEquals(0, angle(usual[i], other[i]), Math.toRadians(4), what);
                }
            }
        }
    }

    private static double angle(Trail.Off one, Trail.Off other) {
        return 2 * Math.acos(Math.min(1, Math.abs(one.turn().dot(other.turn()))));
    }

    @Test
    void allStaysBehindAndSwingsPastAndIsCalmAgain() {
        // Behind is the other way from where she goes, so +z.
        DoubleFunction<Trail.Pose> ahead =
                time -> pose(new Vector3d(0, 2, -4 * Math.clamp((time - 0.5) / 0.25, 0, 1)), 0);
        assertTrue(shown(BOTH, ahead, 60, 0.7)[3].way().z > 0.2);
        double past = 0;
        for (double time = 0.8; time < 1.3; time += 0.05) {
            past = Math.min(past, shown(BOTH, ahead, 60, time)[3].way().z);
        }
        assertTrue(past < -0.03, "past " + past);
        for (Trail.Off off : shown(BOTH, ahead, 60, 2.5)) {
            assertEquals(0, off.way().length(), 0.01);
            assertEquals(0, angle(off, Trail.Off.NONE), 0.01);
        }
    }

    @Test
    void nothingGoesFartherThanItMayOrIntoTheBody() {
        Trail trail = new Trail(BOTH);
        for (int i = 0; i <= 180; i++) {
            Trail.Pose pose = races(i / 60.0);
            Trail.Off[] off = trail.show(i / 60.0, pose);
            for (int link = 0; link < 3; link++) {
                assertTrue(angle(off[link], Trail.Off.NONE) <= Math.toRadians(31 + 30));
            }
            Vector3d plate = new Vector3d(pose.at()[3]).add(off[3].way());
            // One step old, so the body may have come a little nearer.
            assertTrue(
                    Math.hypot(plate.x - pose.body()[0][0].x, plate.z - pose.body()[0][0].z) > 0.2);
            assertTrue(off[3].way().length() <= 1);
        }
    }

    @Test
    void aTeleportAndALongPauseBeginAnew() {
        Trail trail = new Trail(BOTH);
        trail.show(0, pose(new Vector3d(0, 2, 0), 0));
        trail.show(0.1, pose(new Vector3d(0, 2, -2), 0));
        for (Trail.Off off : trail.show(0.12, pose(new Vector3d(50, 2, 0), 0))) {
            assertEquals(Trail.Off.NONE.way(), off.way());
        }
        trail.show(0.2, pose(new Vector3d(51, 2, 0), 0));
        for (Trail.Off off : trail.show(2, pose(new Vector3d(53, 2, 0), 0))) {
            assertEquals(Trail.Off.NONE.way(), off.way());
        }
    }
}
