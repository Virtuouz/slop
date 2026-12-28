package io.github.virtuouz.slop.bosses.celophane;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.bosses.wound.FreeGround;
import io.github.virtuouz.slop.bosses.wound.FreeGround.Blow;
import io.github.virtuouz.slop.bosses.wound.WoundSpots;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Her barrage can be danced through: there is a way out of it at every moment. */
class WaltzTest {
    // As in celophane.json and slop_wound/sky_fist.json.
    private static final int WARNS = 36;
    private static final int BEAT = 12;
    private static final int STAYS = 10;
    private static final int BARS = 9;
    private static final int AT_ONCE = 4;
    // 0.4 seconds. From 0.5 on the large ring is too wide for whoever stands in its middle.
    private static final int NOTICES = 8;
    private static final double LARGE = 3.2 * 1.9;
    private static final double SMALL = 3.2 * 1.5;
    private static final double APART = 1.5;
    // As in slop_wound/uppercut.json.
    private static final int UP_WARNS = 34;
    private static final int UP_GAP = 14;
    private static final double UPPERCUT = 5.6;
    private static final double ARENA = 14;
    private static final double FIELD = 60;
    private static final Vec3 HER = new Vec3(0, 0, -30);

    /** Rings on players who run about at random, but always the same. */
    private static List<Blow> barrage(int players, long seed) {
        Random random = new Random(seed);
        List<Blow> blows = new ArrayList<>();
        List<Vec3> ones = new ArrayList<>();
        for (int i = 0; i < BARS * Waltz.BEATS; i++) {
            int now = i * BEAT;
            int beat = i % Waltz.BEATS;
            if (beat > 0) {
                for (Vec3 one : ones) {
                    fall(blows, now, Waltz.beside(one, HER, beat, LARGE + SMALL + APART), SMALL);
                }
                continue;
            }
            ones.clear();
            for (int p = 0; p < Math.min(players, AT_ONCE); p++) {
                Vec3 wish =
                        new Vec3(
                                random.nextDouble() * 2 * ARENA - ARENA,
                                0,
                                random.nextDouble() * 2 * ARENA - ARENA);
                Vec3 one = fall(blows, now, wish, LARGE);
                if (one != null) {
                    ones.add(one);
                }
            }
        }
        int last = (BARS * Waltz.BEATS - 1) * BEAT + WARNS;
        for (int i = 0; i < 2; i++) {
            Vec3 wish = new Vec3(random.nextDouble() * 8 - 4, 0, random.nextDouble() * 8 - 4);
            fall(blows, last + i * UP_GAP, wish, UPPERCUT, UP_WARNS);
        }
        return blows;
    }

    private static Vec3 fall(List<Blow> blows, int now, Vec3 wish, double radius) {
        return fall(blows, now, wish, radius, WARNS);
    }

    private static Vec3 fall(List<Blow> blows, int now, Vec3 wish, double radius, int warns) {
        List<WoundSpots.Taken> taken =
                blows.stream()
                        .filter(blow -> blow.radius() == UPPERCUT || blow.falls() + STAYS > now)
                        .map(blow -> new WoundSpots.Taken(blow.at(), blow.radius()))
                        .toList();
        double farthest = (radius == UPPERCUT ? 2 : 1) * (radius + APART) + 6;
        Vec3 at = WoundSpots.find(wish, radius, taken, APART, farthest, one -> one);
        if (at != null) {
            blows.add(new Blow(at, radius, now, now + warns));
        }
        return at;
    }

    @Test
    void whoGoesAtOnceAlwaysGetsOut() {
        FreeGround field = new FreeGround(FIELD);
        for (int players : new int[] {1, 4}) {
            for (long seed = 0; seed < 2; seed++) {
                assertNull(
                        field.trapped(barrage(players, seed), FreeGround.WALK, 0),
                        players + " players, seed " + seed);
            }
        }
    }

    @Test
    void whoSprintsHasTimeToNotice() {
        FreeGround field = new FreeGround(FIELD);
        for (int players : new int[] {1, 4}) {
            for (long seed = 0; seed < 2; seed++) {
                assertNull(
                        field.trapped(barrage(players, seed), FreeGround.SPRINT, NOTICES),
                        players + " players, seed " + seed);
            }
        }
    }

    /** What is to be learned: go toward her or away from her on one, and the bar passes by. */
    @Test
    void besideTheLineToHerIsWhereTwoAndThreeFall() {
        Vec3 one = new Vec3(5, 0, 3);
        double away = LARGE + SMALL + APART;
        Vec3 toHer = HER.subtract(one).normalize();
        for (int beat = 1; beat < Waltz.BEATS; beat++) {
            Vec3 at = Waltz.beside(one, HER, beat, away);
            assertEquals(away, at.distanceTo(one), 1.0E-9);
            for (int side = -1; side <= 1; side += 2) {
                Vec3 out = one.add(toHer.scale(side * (LARGE + 0.5)));
                assertTrue(out.distanceTo(at) > SMALL + 1, "beat " + beat);
            }
        }
        Vec3 two = Waltz.beside(one, HER, 1, away);
        Vec3 three = Waltz.beside(one, HER, 2, away);
        assertEquals(2 * away, two.distanceTo(three), 1.0E-9);
    }
}
