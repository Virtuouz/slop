package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class JoltTest {
    private static final double LENGTH = 20;

    private final HurtReaction reaction = new HurtReaction();
    private final Jolt jolt = new Jolt(2);

    /** As the renderer asks, {@code hit} being how long ago the last one was. */
    private void frame(double time, double hit, boolean free, boolean walks) {
        boolean plays = reaction.plays((int) Math.max(10 - hit, 0), free, jolt.finished(time));
        jolt.update(plays, plays && reaction.begins(), walks, time, LENGTH);
    }

    @Test
    void aHitOnTheWayIsAddedToTheWalk() {
        frame(100, 10, true, true);
        assertFalse(jolt.added());
        assertEquals(0, jolt.share());
        frame(101, 0, true, true);
        assertTrue(jolt.added());
        assertEquals(0, jolt.at(), "from its first frame, where it hasn't moved anything");
        frame(111, 10, true, true);
        assertEquals(10, jolt.at());
        assertEquals(1, jolt.share());
        frame(120, 19, true, true);
        assertEquals(0.5F, jolt.share(), "fades out");
        frame(121, 20, true, true);
        assertFalse(jolt.added());
        assertEquals(0, jolt.share());
    }

    @Test
    void steadyBlowsNeitherFreezeNorRestartIt() {
        double furthest = 0;
        int begun = 0;
        for (double tick = 0; tick < 100; tick += 0.5) {
            double before = jolt.at();
            frame(100 + tick, tick % 5, true, true);
            assertTrue(jolt.added());
            if (jolt.at() < before) {
                assertTrue(before >= LENGTH - 0.5, "broken off at " + before);
                begun++;
            }
            furthest = Math.max(furthest, jolt.at());
        }
        assertEquals(4, begun);
        assertEquals(LENGTH - 0.5, furthest);
    }

    @Test
    void stoppingDoesNotBreakIt() {
        frame(100, 0, true, true);
        frame(105, 5, true, true);
        frame(105.5, 5, true, false);
        assertTrue(jolt.added(), "the legs would jump into the whole body's");
        assertEquals(5.5, jolt.at());
        assertEquals(1, jolt.share());
    }

    @Test
    void walkingOffTakesItAlong() {
        frame(100, 0, true, false);
        assertFalse(jolt.added());
        // The body blends into it for two ticks first.
        frame(107, 7, true, false);
        assertEquals(5, jolt.at());
        assertEquals(0, jolt.share());
        // Whatever the blend into the walk takes away is added, so that both together stay the
        // same.
        frame(108, 8, true, true);
        assertTrue(jolt.added());
        assertEquals(0, jolt.share());
        frame(109, 9, true, true);
        assertEquals(0.5F, jolt.share());
        assertEquals(7, jolt.at());
        frame(110, 10, true, true);
        assertEquals(1, jolt.share());
    }

    @Test
    void aMoveComesFirst() {
        frame(100, 0, true, true);
        frame(105, 5, true, true);
        frame(106, 6, false, true);
        assertFalse(jolt.added());
        assertEquals(0.5F, jolt.share(), "gone when the body has blended into the move");
        frame(107, 7, false, true);
        assertEquals(0, jolt.share());
        frame(108, 8, true, true);
        assertEquals(0, jolt.share(), "not again for the same hit");
    }

    private static Map<String, String> model(String... bones) {
        Map<String, String> parents = new HashMap<>();
        for (String bone : bones) {
            String[] pair = bone.split("<");
            parents.put(pair[0], pair.length == 1 ? "" : pair[1]);
        }
        return parents;
    }

    @Test
    void theLegsAndWhatCarriesThemStayWithTheWalk() {
        Map<String, String> person =
                model(
                        "root",
                        "body<root",
                        "torso<body",
                        "head<torso",
                        "leg_left<body",
                        "shin_left<leg_left",
                        "chain<shin_left",
                        "skirt<body");
        assertEquals(
                Set.of("torso", "head", "skirt"), Jolt.moved(person, Optional.empty(), Set.of()));
        // Beside the legs, the hips would come off them.
        Map<String, String> creeper = model("root", "body<root", "torso<body", "leg_front<root");
        assertEquals(Set.of("torso"), Jolt.moved(creeper, Optional.empty(), Set.of()));
        assertEquals(
                Set.of("legend"),
                Jolt.moved(model("legend", "foot_1"), Optional.empty(), Set.of()));
    }

    @Test
    void anArmOnTheGroundLetsTheChestMove() {
        Map<String, String> crawler =
                model("body", "torso<body", "head<torso", "arm<torso", "hand<arm", "leg<body");
        assertEquals(Set.of("torso", "head"), Jolt.moved(crawler, Optional.empty(), Set.of("arm")));
        assertEquals(
                Set.of("head"), Jolt.moved(crawler, Optional.of(Set.of("arm", "leg")), Set.of()));
    }

    @Test
    void aLookCanNameWhatStays() {
        Map<String, String> crawler =
                model("root", "body<root", "seg_1<body", "seg_2<body", "arm<seg_2", "leg<seg_1");
        assertEquals(
                Set.of("seg_1", "leg"),
                Jolt.moved(crawler, Optional.of(Set.of("seg_2")), Set.of()));
        assertEquals(crawler.keySet(), Jolt.moved(crawler, Optional.of(Set.of()), Set.of()));
        assertEquals(
                Set.of("body", "head"),
                Jolt.moved(model("body", "head<body"), Optional.empty(), Set.of()),
                "it hovers");
    }
}
