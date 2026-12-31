package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class FigureClipTest {
    private static FigureClip read(String tracks) {
        return FigureClip.read(
                """
                {"origin":[0,0,0],"tracks":{%s},"parents":{"cape":"chest","hem":"cape"},
                 "boxes":[],"colors":{}}
                """
                        .formatted(tracks));
    }

    @Test
    void movesTheWholeArmAndItsBladeWithTheShoulder() {
        var clip =
                read(
                        """
                        "shoulder_r":[[0,0,0,0,0,0,0,1],[2,0,-2,-2,0,0,0,1]],
                        "head":[[0,0,-1,0,0,0,0,1]],
                        "blade_r":[[0,0,0,-2,0,0,0,1],[2,0,0,-2,0,0,1,0]]
                        """);
        var parts = clip.pose(1);
        assertEquals(-13, parts.get("head").at().y, .001);
        assertEquals(-11, parts.get("arm_r").at().y, .001);
        assertEquals(-2, parts.get("hand_r").at().y, .001);
        assertEquals(-3, parts.get("blade_r").at().z, .001);
        assertEquals(1, parts.get("blade_r").turn().transform(new Vector3f(1, 0, 0)).y, .001);
        assertEquals(-12, clip.pose(9).get("arm_r").at().y, .001);
    }

    @Test
    void independentBootAndClothFollowTheirPivots() {
        var parts =
                read("""
                "hips":[[0,0,-12,0,0,0,0.707107,0.707107]],
                "ankle_l":[[0,0,0,0,0.707107,0,0,0.707107]],
                "cape":[[0,0,1,3,0.707107,0,0,0.707107]],
                "hem":[[0,0,8,0,0,0,0,1]]
                """)
                        .pose(0);
        assertEquals(-10.1, parts.get("leg_l").at().y, .001);
        assertEquals(-1.1, parts.get("foot_l").at().y, .001);
        assertEquals(3, parts.get("foot_l").point(new Vector3f(0, 3, 0)).z, .001);
        assertEquals(11, parts.get("hem").at().z - parts.get("chest").at().z, .001);
    }

    @Test
    void solvesTheSecondFistInTheMovingGripFrame() {
        var parts =
                read("""
                "shoulder_r":[[0,2,-2,0,0,0,0,1]],
                "blade_r":[[0,0,0,0,0.707107,0,0,0.707107]],
                "support":[[0,9,0,0,0,0,0,1]]
                """)
                        .pose(0);
        var socket = parts.get("blade_r").point(new Vector3f(9, 0, 0));
        assertEquals(0, socket.distance(parts.get("hand_l").at()), .01);
    }

    @Test
    void rejectsDuplicateTimeAndBrokenRotation() {
        assertThrows(IllegalArgumentException.class, () -> read("\"head\":[[0,0,0,0,0,0,0,0]]"));
        assertThrows(
                IllegalArgumentException.class,
                () -> read("\"head\":[[0,0,0,0,0,0,0,1],[0,0,0,0,0,0,0,1]]"));
    }
}
