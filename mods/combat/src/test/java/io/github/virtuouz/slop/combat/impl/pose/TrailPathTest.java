package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet.Hands;
import io.github.virtuouz.slop.combat.impl.pose.TrailPath.Cut;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class TrailPathTest {
    private static final float LENGTH = 20;
    private static final double HIT = 9;

    /** The tip of the shipped hammer in its heavy attack, so long after the hit. */
    private static Vec3 tip(BodyMotion body, double after) {
        double[] pose = body.at(10 + HIT + after);
        Skeleton at =
                Skeleton.of(pose, new Gait().at(0), 1, 0, 0, false, 1, Holding.BOTH, LENGTH, 0);
        Vector3f tip = Skeleton.fist(at.hand(), -1).fma(LENGTH, at.blade()).div(16);
        return new Vec3(tip.x, tip.y, tip.z);
    }

    private static BodyMotion hammer() throws Exception {
        String file = "/assets/slop_combat/slop_combat/animation/hammer.json";
        try (var in = TrailPathTest.class.getResourceAsStream(file)) {
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            var body = new BodyMotion();
            body.use(0, AnimationSet.read(JsonParser.parseString(json).getAsJsonObject()));
            body.swing(10, new BodyMotion.Blow(Hands.BOTH, 0, true, HIT, 25), null);
            return body;
        }
    }

    /** The sharpest turn of a line over a quarter of a block, in degrees. */
    private static double sharpest(List<Vec3> line) {
        List<Vec3> even = new ArrayList<>(List.of(line.getFirst()));
        for (Vec3 point : line) {
            if (point.distanceTo(even.getLast()) >= 0.12) even.add(point);
        }
        double most = 0;
        for (int i = 1; i < even.size() - 1; i++) {
            Vec3 in = even.get(i).subtract(even.get(i - 1));
            Vec3 out = even.get(i + 1).subtract(even.get(i));
            double cosine = Math.clamp(in.normalize().dot(out.normalize()), -1, 1);
            most = Math.max(most, Math.toDegrees(Math.acos(cosine)) * 0.25 / out.length());
        }
        return most;
    }

    @Test
    void theCornerOfTheHeavyHammerIsRoundedOff() throws Exception {
        BodyMotion body = hammer();
        List<Vec3> blade = new ArrayList<>();
        for (int i = 0; i <= 200; i++) blade.add(tip(body, -2.6 + i * 0.01));
        // Sixty pictures a second, wherever they fall.
        for (int phase = 0; phase < 6; phase++) {
            var path = new TrailPath();
            List<Vec3> raw = new ArrayList<>();
            for (double t = -2.6 + phase / 18.0; t <= -0.6; t += 1 / 3.0) {
                Vec3 tip = tip(body, t);
                raw.add(tip);
                path.add(new Cut(t, tip, tip));
            }
            List<Vec3> trail = new ArrayList<>();
            path.draw(true, (from, to) -> trail.add(to.tip()));
            assertEquals(raw.getLast(), trail.getLast(), "The trail ends on the blade");
            double turn = sharpest(trail);
            assertTrue(turn < 15, "Turns " + turn + " degrees, the blade " + sharpest(blade));
            for (Vec3 point : trail) {
                double off = blade.stream().mapToDouble(point::distanceTo).min().orElseThrow();
                assertTrue(off < 0.3, "Off the blade by " + off);
            }
        }
        assertTrue(sharpest(blade) > 18, "The pose has no corner any more");
    }

    @Test
    void oldAndDoubledSamplesGo() {
        var path = new TrailPath();
        for (int i = 0; i < 5; i++) path.add(new Cut(i, Vec3.ZERO, new Vec3(i, 0, 0)));
        path.add(new Cut(4, Vec3.ZERO, new Vec3(9, 0, 0)));
        path.forget(3);
        List<Cut> drawn = new ArrayList<>();
        path.draw(false, (from, to) -> drawn.add(to));
        assertEquals(1, drawn.size());
        assertEquals(9, drawn.getFirst().tip().x);
        path.forget(4);
        assertFalse(path.drawable());
    }
}
