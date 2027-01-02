package io.github.virtuouz.slop.combat.impl.weapon.ultra;

import static org.junit.jupiter.api.Assertions.*;

import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GreatswordPoseTest {
    private static final Path CLIPS =
            Path.of(
                    System.getProperty("slop.combat.folder"),
                    "src/main/resources/assets/slop_combat/slop_combat/clip/ultra_greatsword");

    @Test
    void everyOpeningKeepsBothGripsAndTakesTheHitAboveTheWaist() throws Exception {
        var guard = Clip.read(Files.readAllBytes(CLIPS.resolve("main.clip"))).take();
        try (var files = Files.list(CLIPS)) {
            for (var file : files.toList()) {
                var take = Clip.read(Files.readAllBytes(file)).take();
                for (int side : new int[] {1, -1}) {
                    var ready = guard.pose(0, side < 0);
                    var walk = guard.pose(6, side < 0);
                    var leg = new Limb(walk.mainLeg().at(), walk.mainLeg().turn(), Bend.NONE);
                    var carry = GreatswordPose.carry(ready, leg, leg, .8f, 2, false);
                    assertNotNull(carry.mainLeg().bend().sections());
                    assertNotNull(carry.shifted(carry, carry, 1).otherLeg().bend().sections());
                    assertEquals(
                            .24,
                            Skeleton.fist(carry.main(), -side)
                                            .distance(Skeleton.fist(carry.other(), side))
                                    * .9375
                                    / 16,
                            .002);
                    for (int i = 0; i <= 20; i++) {
                        double tick = (file.endsWith("jump.clip") ? 10 : 0) + i * .25;
                        var pose = take.pose(tick, side < 0);
                        var body = pose.shifted(carry, pose, 1 - i / 20f);
                        var shaft = take.item(pose, tick, side < 0).main().blade();
                        var support = GreatswordPose.grip(body.main(), body.other(), shaft, side);
                        var target =
                                Skeleton.fist(body.main(), -side).fma(-.24f * 16 / .9375f, shaft);
                        assertTrue(target.distance(Skeleton.fist(support, side)) < .001f);
                        var hit = GreatswordPose.trade(body, 1.5f);
                        assertSame(body.mainLeg(), hit.mainLeg());
                        assertSame(body.otherLeg(), hit.otherLeg());
                        assertSame(body.main(), hit.main());
                        assertNotEquals(body.head(), hit.head());
                        assertNotEquals(body.chest(), hit.chest());
                        assertSame(body, GreatswordPose.trade(body, 3));
                    }
                }
            }
        }
    }
}
