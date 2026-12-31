package io.github.virtuouz.slop.combat.impl.clip;

import com.google.gson.Gson;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import org.joml.Vector3d;

/** Sample the decoded trial before pickup, collision or client correction. */
public final class HammerSamples {
    private HammerSamples() {}

    private static double[] point(Vector3d p) {
        return new double[] {p.x, p.y, p.z};
    }

    private static double[] pose(Track.Pose pose) {
        var p = pose.place();
        var q = pose.turn();
        return new double[] {p.x, p.y, p.z, q.x, q.y, q.z, q.w};
    }

    public static void main(String[] args) throws IOException {
        var dir = Path.of(args[0]);
        var clip =
                Clip.read(
                        Files.readAllBytes(dir.resolve("assets/sketch/slop_combat/clip/cut.clip")));
        var path = Preview.read(dir, "path/cut", BladePath.CODEC).tracks().get("main");
        var support = Preview.read(dir, "support/cut", Support.CODEC);
        var rows = new ArrayList<Map<String, double[]>>();
        int rate = Integer.parseInt(args[1]);
        for (int i = 0; i <= clip.ticks() * rate; i++) {
            double t = (double) i / rate;
            var row = new TreeMap<String, double[]>();
            clip.body().forEach((name, track) -> row.put(name, pose(track.at(t))));
            support.feet().forEach((name, track) -> row.put(name, pose(track.at(t))));
            row.put("travel", pose(support.art().root().at(t)));
            var hammer = path.at(t);
            row.put("hammer", pose(hammer));
            for (var entry : support.art().sockets().entrySet()) {
                var hand = entry.getKey();
                var offset = entry.getValue().offset().at(t).place();
                row.put(hand.track(), point(hammer.turn().transform(offset).add(hammer.place())));
                row.put(hand.track() + "_fist", point(SupportBake.fist(clip, hand, t)));
            }
            rows.add(row);
        }
        Files.writeString(dir.resolve("packed.json"), new Gson().toJson(rows));
    }
}
