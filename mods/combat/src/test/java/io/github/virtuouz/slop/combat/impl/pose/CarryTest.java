package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.move.Carry;
import io.github.virtuouz.slop.combat.impl.move.Profile.Condition;
import io.github.virtuouz.slop.combat.impl.pose.Locomotion.Role;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class CarryTest {
    private static Locomotion art(String name) throws IOException {
        Path mod = Path.of(System.getProperty("slop.combat.folder"));
        var source = name.equals("hammer") ? "hammer" : "sword";
        var json =
                JsonParser.parseString(
                                Files.readString(
                                        mod.resolve(
                                                "src/main/resources/assets/slop_combat/slop_combat/animation/"
                                                        + source
                                                        + ".json")))
                        .getAsJsonObject();
        boolean pair = name.equals("daggers");
        var section = pair ? json.getAsJsonObject("pair") : json;
        section.add(
                "locomotion",
                JsonParser.parseString(
                        Files.readString(mod.resolve("art/test/stances/" + name + ".json"))));
        var set = AnimationSet.read(json);
        var art = (pair ? set.pair() : set).locomotion();
        assertEquals(
                "air",
                Carry.select(art.rows(), Set.of(Condition.AIR, Condition.SPRINT, Condition.MOVED)));
        assertEquals(
                "low",
                Carry.select(
                        art.rows(),
                        Set.of(Condition.SUPPORTED, Condition.CROUCH, Condition.MOVED)));
        assertEquals(
                "run",
                Carry.select(
                        art.rows(),
                        Set.of(Condition.SUPPORTED, Condition.SPRINT, Condition.MOVED)));
        assertEquals(
                "walk", Carry.select(art.rows(), Set.of(Condition.SUPPORTED, Condition.MOVED)));
        assertEquals(
                "rest", Carry.select(art.rows(), Set.of(Condition.FORWARD, Condition.STOPPED)));
        return art;
    }

    @Test
    void theFreeHandBreathesAndCountersTheBlade() throws IOException {
        var art = art("sword");
        var rest = art.loop("rest", Role.FREE);
        assertTrue(
                rest.at(0, 0, 0, 1)[Channel.EMPTY_ARM.at()]
                        != rest.at(32, 0, 0, 1)[Channel.EMPTY_ARM.at()]);
        assertEquals(0, art.loop("rest", Role.SHIELD).at(0, 0, 0, 0)[Channel.EMPTY_ARM.at() + 3]);
        for (var gait : Set.of("walk", "run")) {
            var loop = art.loop(gait, Role.FREE);
            float[] swing = new float[2];
            for (int i = 0; i < 2; i++) {
                var pose = loop.at(0, .5 * i, 1, 0);
                var body =
                        Skeleton.of(
                                pose,
                                new Gait().at(0),
                                1,
                                0,
                                0,
                                false,
                                1,
                                Holding.ONE,
                                15,
                                0,
                                true);
                var arm = body.balance(pose, 1);
                swing[i] = Skeleton.fist(arm, 1).z - arm.at().z;
            }
            assertTrue(swing[0] > 0 && swing[1] < 0, gait + " " + java.util.Arrays.toString(swing));
        }
        for (var name : art.poses().keySet()) {
            var loop = art.loop(name, Role.FREE);
            for (int i = 0; i <= 64; i++) {
                var pose = loop.at(i, i / 64., 1, 0);
                for (int side : new int[] {-1, 1}) {
                    var body =
                            Skeleton.of(
                                    pose,
                                    new Gait().at(0),
                                    side,
                                    0,
                                    0,
                                    false,
                                    1,
                                    Holding.ONE,
                                    15,
                                    0,
                                    true);
                    var arm = body.balance(pose, side);
                    var offset = Skeleton.fist(arm, side).sub(arm.at());
                    assertTrue(
                            offset.y >= 2 && Math.hypot(offset.x, offset.z) <= 6.5,
                            name + " " + offset);
                    assertEquals(-22, Math.toDegrees(arm.bend().angle()), .001);
                }
            }
        }
    }

    @Test
    void twoFistsFollowTheSameShaftAndTheRunBounces() throws IOException {
        var art = art("hammer");
        var run = art.loop("run", Role.SUPPORT);
        assertTrue(run.at(0, 0, 1, 1)[Channel.BLADE.at() + 1] > 0);
        assertTrue(run.at(0, .5, 1, 1)[Channel.BLADE.at() + 1] < 0);
        for (var name : art.poses().keySet()) {
            for (int i = 0; i < 32; i++) {
                var p = art.loop(name, Role.SUPPORT).at(0, i / 32., 1, 1);
                for (int side : new int[] {-1, 1}) {
                    var body =
                            Skeleton.of(
                                    p,
                                    new Gait().at(0),
                                    side,
                                    0,
                                    0,
                                    false,
                                    1,
                                    Holding.BOTH,
                                    32,
                                    0,
                                    true);
                    var main = Skeleton.fist(body.hand(), -side);
                    var off = Skeleton.fist(body.other(), side);
                    assertTrue(off.sub(main).cross(body.blade()).length() < .01, name);
                    // The study drum spans 28 by 12 pixels across a 30-pixel shaft.
                    var axis = body.blade();
                    var across = Edge.of(axis, body.flat());
                    var depth = new Vector3f(across).cross(axis);
                    float bottom =
                            main.y
                                    + Math.max(18 * axis.y, 30 * axis.y)
                                    + 14 * Math.abs(across.y)
                                    + 6 * Math.abs(depth.y);
                    assertTrue(bottom < 24, name + " drum bottom " + bottom);
                    for (var leg : java.util.List.of(body.front(), body.rear())) {
                        var heel = leg.point(new Vector3f(0, 12, 2)).sub(main);
                        assertTrue(
                                heel.dot(axis) < 18
                                        || Math.abs(heel.dot(across)) > 14
                                        || Math.abs(heel.dot(depth)) > 6,
                                name + " heel " + heel);
                    }
                    var eyes = OwnView.of(p, side, 1.5F, Holding.BOTH, false);
                    assertEquals(eyes.main().grip(), eyes.other().grip());
                }
            }
        }
    }

    @Test
    void reversedDaggerAndLeadingBladeKeepTheirOwnHands() throws IOException {
        var art = art("daggers");
        var p = art.loop("rest", Role.PAIR).at(0, 0, 0, 0);
        assertTrue(p[Channel.BLADE.at() + 1] < 0 && p[Channel.OTHER_BLADE.at() + 1] > 0);
        for (int side : new int[] {1, -1}) {
            var view = OwnView.of(p, side, .75F, Holding.PAIR, true);
            assertTrue(view.main().grip().x * side > 0 && view.other().grip().x * side < 0);
        }
    }
}
