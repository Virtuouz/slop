package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class EyeSwingTest {
    private static Graph.Blow blow(double tick, String swing) {
        var json =
                JsonParser.parseString(
                                """
                                {"id":"cut","track":"main","edge":"blade","radius":0.1,"damage":1,
                                 "at":[0,40],"contact":%s}
                                """
                                        .formatted(tick))
                        .getAsJsonObject();
        if (swing != null) json.addProperty("swing", swing);
        return Graph.Blow.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    private static EyeSwing.Motion stock() throws IOException {
        var file =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/main/resources/assets/slop_combat/slop_combat/animation/hammer.json");
        return new EyeSwing.Motion(
                AnimationSet.read(
                        JsonParser.parseString(Files.readString(file)).getAsJsonObject()));
    }

    private static Vector3f head(
            EyeSwing.Motion motion,
            List<Graph.Blow> blows,
            double t,
            boolean both,
            boolean mirror) {
        float reach = both ? .38F : .73F;
        var hand = motion.sample(blows, t, 62, mirror, both, reach)[0];
        return new Vector3f(hand.fist()).fma(reach, hand.blade());
    }

    @Test
    void headCrossesAtContactWithEitherGripAndEitherMainArm() throws IOException {
        var motion = stock();
        for (var swing : EyeSwing.values()) {
            var blows = List.of(blow(12, Codecs.name(swing)));
            for (boolean both : new boolean[] {true, false}) {
                for (boolean mirror : new boolean[] {true, false}) {
                    var before = head(motion, blows, 11, both, mirror);
                    var after = head(motion, blows, 13, both, mirror);
                    assertEquals(0, head(motion, blows, 12, both, mirror).x, .001);
                    assertTrue(before.x * after.x < 0);
                    if (swing == EyeSwing.FALL_LEFT || swing == EyeSwing.FALL_RIGHT)
                        assertTrue(before.y > after.y);
                }
            }
        }
    }

    @Test
    void tiltMovesBothFistsWithTheDrumWithoutRollingTheWrist() throws IOException {
        var motion = stock();
        for (int side : new int[] {1, -1}) {
            var flat = List.of(blow(12, side > 0 ? "right" : "left"));
            var tilted = List.of(blow(12, side > 0 ? "fall_right" : "fall_left"));
            var centre = head(motion, flat, 12, true, false);
            for (double t : new double[] {9, 12, 15}) {
                var expected =
                        head(motion, flat, t, true, false)
                                .sub(centre)
                                .rotateZ(side * (float) Math.toRadians(36))
                                .add(centre);
                assertTrue(expected.distance(head(motion, tilted, t, true, false)) < .001);
                var a = motion.sample(flat, t, 62, false, true, .38F);
                var b = motion.sample(tilted, t, 62, false, true, .38F);
                for (int i = 0; i < 2; i++) {
                    assertEquals(a[i].weapon(), b[i].weapon());
                    assertEquals(a[i].forearm(), b[i].forearm());
                }
                assertEquals(
                        a[0].fist().distance(a[1].fist()), b[0].fist().distance(b[1].fist()), .001);
            }
        }
    }

    @Test
    void alternatingCutsJoinOnLeftAndReturnToCarryForSlam() throws IOException {
        var motion = stock();
        var blows = List.of(blow(12, "right"), blow(32, "fall_left"));
        var slam = List.of(blow(19, "fall_right"));
        var rest = head(motion, blows, 0, true, false);
        assertEquals(rest, head(motion, blows, 43, true, false));
        assertEquals(rest, head(motion, slam, 0, true, false));
        assertTrue(head(motion, blows, 22, true, false).x < 0);
        var last = rest;
        for (int i = 1; i <= 84 * 20; i++) {
            double t = i / 20.;
            var at =
                    t < 43
                            ? head(motion, blows, t, true, false)
                            : head(motion, slam, t - 43, true, false);
            if (t == 12 || t == 32 || t == 62) assertEquals(0, at.x, .001);
            assertTrue(at.distance(last) < .1, "jump at " + t);
            last = at;
        }
    }

    @Test
    void noChoiceLeavesTheBodyInCharge() throws IOException {
        var motion = stock();
        assertNull(motion.sample(List.of(blow(12, null)), 12, 24, false, true, .86F));
        assertNull(motion.sample(List.of(), 0, 24, false, false, .73F));
    }

    @Test
    void compactSwingCrossesAtContact() throws IOException {
        var motion = stock().compact;
        for (var swing : EyeSwing.values()) {
            var blows = List.of(blow(6.5, Codecs.name(swing)));
            for (boolean both : new boolean[] {true, false}) {
                for (boolean mirror : new boolean[] {true, false}) {
                    float length = both ? EyeSwing.LENGTH : .73F;
                    var hands = motion.sample(blows, 6.5, 18, mirror, both, length);
                    var head = new Vector3f(hands[0].fist()).fma(.81F * length, hands[0].blade());
                    assertEquals(0, head.x, 1e-5);
                    assertTrue(head.y <= 1e-5);
                    if (both) assertEquals(.28F, hands[0].fist().distance(hands[1].fist()), 1e-5);
                }
            }
            var before = motion.point(blows, 6.4, 18);
            var after = motion.point(blows, 6.6, 18);
            switch (swing) {
                case THRUST -> {
                    assertTrue(before.z < .34F);
                    assertTrue(after.z < .34F);
                }
                case DOWN -> assertTrue(before.y > 0 && after.y < 0);
                default -> assertTrue(before.x * after.x < 0);
            }
        }
    }
}
