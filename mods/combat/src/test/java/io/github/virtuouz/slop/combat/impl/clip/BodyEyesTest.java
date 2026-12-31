package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.pose.OwnArm;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class BodyEyesTest {
    @Test
    void bodyAloneSuppliesBothArmsAndMirrorsTheFreeHand() throws IOException {
        var file =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/test/resources/eye/middle.gltf");
        var packed = ClipCompiler.compile(Files.readAllBytes(file));
        var clip = new Clip(packed.clip().orElseThrow().body(), Map.of());
        for (double t = 8; t <= 21; t += .25) {
            var right = BodyEyes.sample(clip, packed.path(), null, t, false, 1, .7F, 1.6F);
            var left = BodyEyes.sample(clip, packed.path(), null, t, true, 1, .7F, 1.6F);
            var joints = Drawing.joints(clip, t, false);
            var forearm =
                    joints.other()
                            .point(new Vector3f(1, 9, 0))
                            .sub(joints.other().point(new Vector3f(1, 4, 0)))
                            .normalize()
                            .mul(-1, -1, 1);
            assertTrue(forearm.distance(right.other().forearm()) < .001F);
            assertEquals(right.other().fist().x, -left.other().fist().x, .001);
            assertEquals(right.main().fist().x, -left.main().fist().x, .001);
            for (var quad : OwnArm.bent(right.other(), -1, 1, false).quads()) {
                assertTrue(quad.normal().isFinite());
            }
        }
    }

    @Test
    void fullArcKeepsTheHeadInFrontAndBothFistsOnOneHaft() {
        for (int side : new int[] {-1, 1}) {
            for (int i = 0; i < 360; i++) {
                var turn = new Quaternionf().rotationX((float) Math.toRadians(i));
                var along = new Vector3f(0, 0, -1);
                var main = new OwnHold(new Vector3f(.2F * side, -.3F, .2F), along, turn);
                var other =
                        new OwnHold(
                                new Vector3f(main.fist()).fma(-.45F, main.blade()), along, turn);
                var view = BodyEyes.frame(main, other, side, .2F, 1.875F, 1.3F, 1.78F);
                var head = new Vector3f(view.main().fist()).fma(1.3F, main.blade());
                assertTrue(side * head.x > 1);
                assertTrue(Math.abs(head.y) + 1 < (-head.z - 1) * 1.3F);
                assertTrue(Math.abs(head.x) + 1 < (-head.z - 1) * 1.3F * 1.78F);
                assertTrue(
                        new Vector3f(view.other().fist())
                                        .fma(.45F, main.blade())
                                        .distance(view.main().fist())
                                < 1e-5F);
            }
        }
    }
}
