package io.github.virtuouz.slop.combat.impl.move;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet;
import io.github.virtuouz.slop.combat.impl.pose.BodyMotion;
import io.github.virtuouz.slop.combat.impl.pose.Holding;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.OwnView;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/** Offline view reference. Keep the engine's own timing, wrist and edge interpolation. */
public final class EyeReference {
    private EyeReference() {}

    private static Graph.Blow blow(int tick, String swing) {
        String json =
                """
                {"id":"cut","track":"main","edge":"blade","radius":0.1,"damage":1,
                 "at":[0,62],"contact":%d,"swing":"%s"}
                """
                        .formatted(tick, swing);
        return Graph.Blow.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static float[] point(Vector3f v) {
        return new float[] {v.x, v.y, v.z};
    }

    private static float[][] pose(OwnHold a, OwnHold b) {
        return new float[][] {
            point(a.fist()),
            point(a.blade()),
            point(a.flat()),
            point(a.forearm()),
            point(b.fist()),
            point(b.forearm())
        };
    }

    private static OwnHold hand(OwnView.Held h) {
        return new OwnHold(
                h.arm().fist(),
                h.arm().forearm(),
                Stance.turned(h.blade(), new Vector3f(h.blade()).cross(h.flat())));
    }

    private static float[][] sample(double[] p, int side) {
        var v = OwnView.of(p, side, 1, Holding.BOTH, false);
        return pose(hand(v.main()), hand(v.other()));
    }

    public static void main(String[] args) throws Exception {
        var stock =
                AnimationSet.read(
                        JsonParser.parseString(Files.readString(Path.of(args[0])))
                                .getAsJsonObject());
        var a = new BodyMotion.Blow(AnimationSet.Hands.MAIN, 0, false, 7, 25);
        var b = new BodyMotion.Blow(AnimationSet.Hands.MAIN, 1, false, 7, 25);
        // BodyMotion builds Flow with the neighbouring parts and adds the standing recovery.
        var combo = new BodyMotion();
        combo.eyes(true);
        combo.use(-2, stock);
        var loop = new BodyMotion();
        loop.eyes(true);
        loop.use(-2, stock);
        var old = new EyeSwing.Motion(stock);
        var pair = List.of(blow(12, "right"), blow(32, "fall_left"));
        var slam = List.of(blow(19, "fall_right"));
        var rows = new ArrayList<Object>();
        for (int i = -8; i <= 336; i++) {
            double t = i / 4.;
            if (i % 4 == 0) combo.tick(t, false);
            if (i == 0) combo.swing(t, a, b);
            if (i == 96) combo.hold(t, t, b, null, 0);
            if (i == 100) combo.swing(t, b, null);
            if (i % 4 == 0) loop.tick(t, false);
            if (i == 0) loop.swing(t, a, b);
            if (i == 96) loop.hold(t, t, b, null, 0);
            if (i == 100) loop.swing(t, b, a);
            if (i == 196) loop.hold(t, t, a, null, 0);
            if (i == 200) loop.swing(t, a, b);
            double[] p = combo.at(t);
            var hands =
                    t < 43
                            ? old.sample(pair, t, 62, false, true, .38f)
                            : old.sample(slam, t - 43, 41, false, true, .38f);
            rows.add(
                    Map.of(
                            "combo",
                            sample(p, 1),
                            "loop",
                            sample(loop.at(t), 1),
                            "old",
                            pose(hands[0], hands[1])));
        }
        Files.writeString(
                Path.of(args[1]),
                new Gson().toJson(Map.of("ready", sample(stock.ready(), 1), "rows", rows)));
    }
}
