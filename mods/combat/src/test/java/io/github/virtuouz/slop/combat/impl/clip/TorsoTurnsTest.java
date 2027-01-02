package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import java.nio.file.Files;
import java.nio.file.Path;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class TorsoTurnsTest {
    @Test
    void packedClipsKeepBothFistsAndLimitTwist() throws Exception {
        Path art = Path.of(System.getProperty("slop.combat.folder"), "art");
        for (String source : new String[] {"trial", "clips"}) {
            try (var files = Files.walk(art.resolve(source))) {
                for (Path file : files.filter(p -> p.toString().endsWith(".gltf")).toList()) {
                    var compiled = ClipCompiler.compile(Files.readAllBytes(file));
                    if (compiled.clip().isEmpty()) continue;
                    Clip clip = Clip.read(compiled.clip().get().write());
                    Quaternionf last = null;
                    for (double t = 0; t <= clip.ticks(); t += .25) {
                        var pose = Drawing.joints(clip, t, false);
                        var belt = pose.waist().end(new Quaternionf(pose.chest()));
                        var relative = new Quaternionf(pose.chest()).conjugate().mul(belt);
                        double angle = 2 * Math.atan2(Math.abs(relative.y), Math.abs(relative.w));
                        assertTrue(angle <= Math.toRadians(75), file + " twist at " + t);
                        var middle = pose.waist().rotation(8);
                        if (last != null && file.endsWith("wheel.gltf"))
                            assertTrue(Math.abs(middle.dot(last)) > .85f, file + " waist at " + t);
                        last = middle;
                        for (var hand : Graph.Side.values()) {
                            boolean right = hand == Graph.Side.MAIN;
                            var fist =
                                    (right ? pose.main() : pose.other())
                                            .point(new Vector3f(right ? -1 : 1, 9, 0));
                            var ref = Drawing.place(SupportBake.fist(clip, hand, t), false);
                            // A pre-waist clip stores its root directly in world blocks.
                            if (!clip.body().containsKey("waist")) {
                                var at = clip.body().get("hips").at(t).place();
                                ref.add(
                                        Drawing.place(at, false)
                                                .sub(Drawing.place(at.mul(.9375), false)));
                            }
                            assertTrue(
                                    fist.distance(ref) * .9375 / 16 <= .002,
                                    file + " " + hand + " grip at " + t);
                        }
                    }
                }
            }
        }
    }
}
