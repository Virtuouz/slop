package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class TerraceMotionTest {
    @Test
    void packedJointsFollowTheDrawingThroughTheChecks() {
        Map<String, List<Track.Key>> rows = new HashMap<>();
        for (int i = 0; i <= 160; i++) {
            float f = i * .5f;
            var stance = TerraceMotion.pose(f);
            var body = stance.solve(1, false, TerraceMotion.braced(f));
            for (String joint : Clip.BODY) {
                Quaternionf q =
                        switch (joint) {
                            case "hips" -> stance.pelvis();
                            case "chest" -> body.chest();
                            case "head" -> body.head();
                            case "arm_r" -> body.main().turn();
                            case "arm_l" -> body.other().turn();
                            case "leg_r" -> body.mainLeg().turn();
                            case "leg_l" -> body.otherLeg().turn();
                            case "elbow_r" ->
                                    new Quaternionf().rotationX(body.main().bend().angle());
                            case "elbow_l" ->
                                    new Quaternionf().rotationX(body.other().bend().angle());
                            case "knee_r" ->
                                    new Quaternionf().rotationX(body.mainLeg().bend().angle());
                            case "knee_l" ->
                                    new Quaternionf().rotationX(body.otherLeg().bend().angle());
                            default -> throw new AssertionError(joint);
                        };
                Vector3f p =
                        joint.equals("hips")
                                ? new Vector3f(body.hips()).sub(0, 24, 0).div(16)
                                : new Vector3f();
                rows.computeIfAbsent(joint, unused -> new ArrayList<>())
                        .add(new Track.Key(i / 3f, p.x, -p.y, -p.z, q.x, -q.y, -q.z, q.w));
            }
        }
        Map<String, Track> tracks = new HashMap<>();
        rows.forEach((name, keys) -> tracks.put(name, new Track(keys)));
        var decoded = Clip.read(new Clip(tracks, Map.of()).write());
        tracks.forEach((name, track) -> {
            for (int i = 0; i <= 320; i++) {
                var drawn = track.at(i / 6.);
                var packed = decoded.body().get(name).at(i / 6.);
                assertTrue(drawn.place().distance(packed.place()) < .001, name);
                assertTrue(Math.abs(drawn.turn().dot(packed.turn())) > .999999, name);
            }
        });
    }
}
