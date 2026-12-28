package io.github.virtuouz.slop.bosses.wound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.virtuouz.slop.bosses.wound.FreeGround.Blow;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Rings keep their distance, and nobody is ever shut in between them. */
class WoundSpotsTest {
    // As in celophane.json and slop_wound/fist.json.
    private static final int WARNS = 24;
    private static final int GAP = 14;
    private static final int STAYS = 40;
    private static final double RADIUS = 4;
    private static final double APART = 1.5;
    private static final double FARTHEST = RADIUS + APART + 6;
    private static final double ARENA = 14;
    private static final int FISTS = 12;
    // As in slop_wound/uppercut.json and the uppercuts of celophane.json.
    private static final int UP_WARNS = 34;
    private static final int UP_GAP = 14;
    private static final double UP_RADIUS = 5.6;
    private static final double UP_FARTHEST = 2 * (UP_RADIUS + APART) + 6;
    private static final int UPPERCUTS = 2;
    // So large that no ring lies at its edge, which would be a wall.
    private static final double FIELD = 34;

    private int uppercuts;

    /** What the attack does with players who run about at random, but always the same. */
    private List<Blow> fists(int players, long seed) {
        int fists = Math.min(FISTS, 2 + players);
        Random random = new Random(seed);
        List<Vec3> at = new ArrayList<>();
        List<Vec3> way = new ArrayList<>();
        for (int i = 0; i < players; i++) {
            at.add(new Vec3(random.nextDouble() * 16 - 8, 0, random.nextDouble() * 16 - 8));
            double angle = random.nextDouble() * Math.PI * 2;
            double speed = random.nextDouble() * FreeGround.SPRINT;
            way.add(new Vec3(Math.cos(angle) * speed, 0, Math.sin(angle) * speed));
        }
        List<Blow> blows = new ArrayList<>();
        for (int i = 0; i < fists; i++) {
            int now = i * GAP;
            List<WoundSpots.Taken> taken =
                    blows.stream()
                            .filter(blow -> blow.falls() + STAYS > now)
                            .map(blow -> new WoundSpots.Taken(blow.at(), blow.radius()))
                            .toList();
            int whom = i % players;
            Vec3 straight = at.get(whom).add(way.get(whom).scale(now + WARNS * 0.5));
            Vec3 wish = new Vec3(turned(straight.x), 0, turned(straight.z));
            Vec3 place = WoundSpots.find(wish, RADIUS, taken, APART, FARTHEST, one -> one);
            if (place == null) {
                continue;
            }
            for (WoundSpots.Taken other : taken) {
                double between = place.distanceTo(other.at()) - RADIUS - other.radius();
                assertEquals(true, between >= APART - 1.0E-9, "too near: " + between);
            }
            blows.add(new Blow(place, RADIUS, now, now + WARNS));
        }
        // As the last one strikes the uppercuts begin, among all the fists that are still stuck.
        int last = (fists - 1) * GAP + WARNS;
        for (int i = 0; i < UPPERCUTS; i++) {
            int now = last + i * UP_GAP;
            List<WoundSpots.Taken> taken =
                    blows.stream()
                            .filter(blow ->
                                    blow.radius() == UP_RADIUS || blow.falls() + STAYS > now)
                            .map(blow -> new WoundSpots.Taken(blow.at(), blow.radius()))
                            .toList();
            int whom = i % players;
            Vec3 straight = at.get(whom).add(way.get(whom).scale(now + UP_WARNS * 0.5));
            Vec3 place =
                    WoundSpots.find(
                            new Vec3(turned(straight.x), 0, turned(straight.z)),
                            UP_RADIUS,
                            taken,
                            APART,
                            UP_FARTHEST,
                            one -> one);
            if (place != null) {
                blows.add(new Blow(place, UP_RADIUS, now, now + UP_WARNS));
                uppercuts++;
            }
        }
        return blows;
    }

    /** They turn round at the edge of the arena. */
    private static double turned(double way) {
        double lap = Math.abs(way + ARENA) % (4 * ARENA);
        return (lap > 2 * ARENA ? 4 * ARENA - lap : lap) - ARENA;
    }

    @Test
    void whoWalksAtOnceAlwaysGetsOut() {
        FreeGround field = new FreeGround(FIELD);
        for (int players : new int[] {1, 2, 4, 20}) {
            for (long seed = 0; seed < 4; seed++) {
                List<Blow> blows = fists(players, seed);
                assertNull(
                        field.trapped(blows, FreeGround.WALK, 0),
                        players + " players, seed " + seed);
            }
        }
        // Rings that found no room would prove nothing.
        assertEquals(4 * 4 * UPPERCUTS, uppercuts);
    }

    @Test
    void whoSprintsHasTimeToNotice() {
        FreeGround field = new FreeGround(FIELD);
        for (int players : new int[] {1, 2, 4, 20}) {
            for (long seed = 0; seed < 4; seed++) {
                List<Blow> blows = fists(players, seed);
                assertNull(
                        field.trapped(blows, FreeGround.SPRINT, 6),
                        players + " players, seed " + seed);
            }
        }
    }

    /** Her fists of before still stand around, and the second one has to find room beside them. */
    @Test
    void bothUppercutsAlwaysFindRoom() {
        for (int players : new int[] {1, 2, 4}) {
            for (long seed = 0; seed < 300; seed++) {
                uppercuts = 0;
                fists(players, seed);
                assertEquals(UPPERCUTS, uppercuts, players + " players, seed " + seed);
            }
        }
    }

    /** The reckoning itself: it has to find a trap where there is one. */
    @Test
    void aTrapIsFound() {
        FreeGround field = new FreeGround(FIELD);
        Vec3 middle = Vec3.ZERO;
        assertNull(field.trapped(List.of(new Blow(middle, 4, 0, 24)), FreeGround.WALK, 0));
        assertNotNull(field.trapped(List.of(new Blow(middle, 6, 0, 24)), FreeGround.WALK, 0));
        assertNotNull(field.trapped(List.of(new Blow(middle, 4, 0, 24)), FreeGround.WALK, 8));
        // Two rings that touch leave no way out between them.
        List<Blow> shut = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * i / 4;
            shut.add(new Blow(new Vec3(Math.cos(angle) * 7, 0, Math.sin(angle) * 7), 4, 0, 24));
        }
        shut.add(new Blow(middle, 4, 0, 24));
        assertNotNull(field.trapped(shut, FreeGround.SPRINT, 0));
    }

    @Test
    void whereThereIsNoRoomNoneIsFound() {
        List<WoundSpots.Taken> taken = List.of(new WoundSpots.Taken(Vec3.ZERO, 20));
        assertNull(WoundSpots.find(Vec3.ZERO, 4, taken, 1.5, 8, one -> one));
        assertNull(WoundSpots.find(Vec3.ZERO, 4, List.of(), 1.5, 8, one -> null));
    }
}
