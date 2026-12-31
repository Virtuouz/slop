package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.List;
import org.junit.jupiter.api.Test;

class MobDanceTest {
    @Test
    void stepsAndCutsMeetTheSameGuard() {
        for (String kind : List.of("bone", "rot")) {
            var idle = Drawing.joints(MobDance.load(kind + "_idle"), 0, false);
            for (String action : List.of("idle", "walk", "cut", "hit")) {
                var clip = MobDance.load(kind + "_" + action);
                for (double tick : List.of(0d, (double) clip.ticks())) {
                    var pose = Drawing.joints(clip, tick, false);
                    assertEquals(idle.main().turn(), pose.main().turn());
                    assertEquals(idle.other().turn(), pose.other().turn());
                    assertEquals(idle.hips().y, pose.hips().y);
                }
                for (double t = 0; t <= clip.ticks(); t += .25) {
                    var pose = Drawing.joints(clip, t, false);
                    assertEquals(24, lowest(pose), .6, kind + " " + action + " " + t);
                }
            }
        }
    }

    private static double lowest(Stance.Solved pose) {
        return Math.max(
                Stance.foot(pose.mainLeg()).sole().y, Stance.foot(pose.otherLeg()).sole().y);
    }

    @Test
    void oneFlightThenHoldTheLanding() {
        var clip = MobDance.load("bone_turn");
        assertTrue(lowest(Drawing.joints(clip, 11, false)) < 8);
        for (double t = 16; t <= clip.ticks(); t += .25) {
            assertEquals(24, lowest(Drawing.joints(clip, t, false)), .1, "landing " + t);
        }
        var club = MobDance.load("rot_club");
        assertTrue(
                Drawing.joints(club, 16, false).neck().y
                        < Drawing.joints(club, 21, false).neck().y);
    }
}
