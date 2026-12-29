package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A step at an edge: what it costs at most, and that the limit changes nothing within it. */
class StepsTest {
    private static final double FINE = 0.05;

    /** Blocks of a floor seen from above, and a body 0.6 wide on it that counts what it asks. */
    private static final class Floor implements Steps.Ground {
        private static final int SIZE = 40;
        private static final double HALF = 0.3 - 1.0E-3;

        private final boolean[][] solid = new boolean[SIZE][SIZE];
        double x;
        double z;
        long asked;

        Floor(Random random, double holes) {
            for (boolean[] row : solid) {
                for (int i = 0; i < SIZE; i++) {
                    row[i] = random.nextDouble() >= holes;
                }
            }
        }

        @Override
        public boolean here() {
            asked++;
            return over(x, z, 0.3);
        }

        @Override
        public boolean at(double byX, double byZ) {
            asked++;
            return over(x + byX, z + byZ, HALF);
        }

        private boolean over(double atX, double atZ, double half) {
            for (int i = floor(atX - half); i <= floor(atX + half); i++) {
                for (int j = floor(atZ - half); j <= floor(atZ + half); j++) {
                    if (i >= 0 && j >= 0 && i < SIZE && j < SIZE && solid[i][j]) {
                        return true;
                    }
                }
            }
            return false;
        }

        private static int floor(double value) {
            // Far out a number is no place on the floor any more.
            return (int) Math.clamp(Math.floor(value), -1.0, (double) SIZE);
        }
    }

    /** As it was before there was a limit, word for word. */
    private static Vec3 before(Vec3 move, Steps.Ground ground) {
        if (ground.at(move.x, move.z) || !ground.here()) {
            return move;
        }
        double x = move.x;
        double z = move.z;
        while (x != 0 && !ground.at(x, 0)) {
            x = less(x);
        }
        while (z != 0 && !ground.at(0, z)) {
            z = less(z);
        }
        while (x != 0 && z != 0 && !ground.at(x, z)) {
            x = less(x);
            z = less(z);
        }
        return new Vec3(x, move.y, z);
    }

    private static double less(double move) {
        return Math.abs(move) <= FINE ? 0 : move - Math.signum(move) * FINE;
    }

    private static double length(Random random) {
        return switch (random.nextInt(6)) {
            // Whole steps of 0.05, where the last one decides.
            case 0 -> random.nextInt(-320, 321) * FINE;
            case 1 -> random.nextDouble(-0.4, 0.4);
            case 2 -> random.nextDouble(-2, 2);
            case 3 -> random.nextBoolean() ? Steps.REACH : -Steps.REACH;
            case 4 -> 0;
            default -> random.nextDouble(-Steps.REACH, Steps.REACH);
        };
    }

    @Test
    void withinReachEveryStepEndsWhereItDidBefore() {
        Random random = new Random(609);
        int cut = 0;
        int whole = 0;
        int stopped = 0;
        for (int floors = 0; floors < 300; floors++) {
            Floor floor = new Floor(random, floors % 3 == 0 ? 0.15 : floors % 3 == 1 ? 0.5 : 0.85);
            for (int i = 0; i < 400; i++) {
                floor.x = random.nextDouble(10, 30);
                floor.z = random.nextDouble(10, 30);
                Vec3 move = new Vec3(length(random), random.nextDouble(-1, 1), length(random));
                Vec3 old = before(move, floor);
                floor.asked = 0;
                Vec3 now = Steps.stayUp(move, floor);
                assertEquals(old, now, "From " + floor.x + ", " + floor.z + " by " + move);
                assertTrue(floor.asked <= 2 + 3 * 321, "Asked " + floor.asked + " times");
                if (now.equals(move)) {
                    whole++;
                } else if (now.x == 0 && now.z == 0) {
                    stopped++;
                } else {
                    cut++;
                }
            }
        }
        // All three kinds are among them, or the comparison says little. Few stop dead.
        assertTrue(cut > 5000 && whole > 5000 && stopped > 20, cut + " " + whole + " " + stopped);
    }

    @Test
    void aStepAtAnEdgeIsCutToTheLastTwentiethOfABlock() {
        // A floor of one row of blocks, x 20 to 21, and a body in its middle.
        Floor floor = new Floor(new Random(1), 1);
        for (int z = 0; z < Floor.SIZE; z++) {
            floor.solid[20][z] = true;
        }
        floor.x = 20.5;
        floor.z = 20.5;
        // Half of the body may stand over the edge: 0.5 to the edge and 0.3 beyond it.
        assertEquals(0.75, Steps.stayUp(new Vec3(3, 0, 0), floor).x, 1.0E-9);
        assertEquals(-0.75, Steps.stayUp(new Vec3(-3, 0, 0), floor).x, 1.0E-9);
        Vec3 longest = Steps.stayUp(new Vec3(16, 0, 5), floor);
        assertEquals(0.75, longest.x, 1.0E-9);
        assertEquals(5, longest.z);
        // Along the row nothing holds it.
        assertEquals(new Vec3(0, -1, 7), Steps.stayUp(new Vec3(0, -1, 7), floor));
    }

    @Test
    void aMoveBeyondReachIsNotLookedAt() {
        Floor floor = new Floor(new Random(2), 0);
        floor.x = 20.5;
        floor.z = 20.5;
        double[] far = {
            Math.nextUp(Steps.REACH),
            17,
            1.0E3,
            1.4E7,
            3.0E7,
            1.0E300,
            Double.MAX_VALUE,
            Double.POSITIVE_INFINITY,
            Double.NaN
        };
        for (double one : far) {
            for (double sign : new double[] {1, -1}) {
                for (Vec3 move :
                        new Vec3[] {
                            new Vec3(sign * one, 0.5, 0),
                            new Vec3(0.3, 0.5, sign * one),
                            new Vec3(sign * one, 0.5, -sign * one)
                        }) {
                    assertFalse(Steps.reaches(move), "" + move);
                    assertEquals(new Vec3(0, 0.5, 0), Steps.stayUp(move, floor), "" + move);
                }
            }
        }
        assertEquals(0, floor.asked, "The ground was asked");
    }

    @Test
    void theLongestStepAsksAFewHundredTimesAndTheOldWayAskedWithoutEnd() {
        // Nothing to stand on but the block under the body.
        Floor floor = new Floor(new Random(3), 1);
        floor.solid[20][20] = true;
        floor.x = 20.5;
        floor.z = 20.5;
        Vec3 longest = new Vec3(Steps.REACH, 0, -Steps.REACH);
        assertTrue(Steps.reaches(longest));
        assertEquals(before(longest, floor), Steps.stayUp(longest, floor));
        floor.asked = 0;
        Steps.stayUp(longest, floor);
        assertTrue(floor.asked > 600 && floor.asked <= 2 + 3 * 321, "Asked " + floor.asked);
        // 1000 blocks, as from a rider's place to the middle of the world: 20 times for each block.
        floor.asked = 0;
        before(new Vec3(1000, 0, 0), floor);
        assertTrue(floor.asked > 19_000, "Asked " + floor.asked);
        floor.asked = 0;
        Steps.stayUp(new Vec3(1000, 0, 0), floor);
        assertEquals(0, floor.asked);
    }
}
