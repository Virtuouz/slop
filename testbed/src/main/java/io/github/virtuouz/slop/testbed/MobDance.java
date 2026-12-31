package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Bake the stand's foot and shoulder marks into ordinary Combat joint tracks. */
final class MobDance {
    private final Map<String, List<Track.Key>> keys = new HashMap<>();

    private MobDance() {}

    static Clip load(String name) {
        try (var file =
                Objects.requireNonNull(
                        MobDance.class.getResourceAsStream("/stand/" + name + ".dance"), name)) {
            var rows =
                    new String(file.readAllBytes(), StandardCharsets.UTF_8)
                            .lines()
                            .filter(line -> !line.isBlank() && !line.startsWith("#"))
                            .map(line ->
                                    Arrays.stream(line.strip().split("\\s+"))
                                            .mapToDouble(Double::parseDouble)
                                            .toArray())
                            .toList();
            var dance = new MobDance();
            for (int i = 1; i < rows.size(); i++) {
                double[] a = rows.get(i - 1), b = rows.get(i);
                if (a.length != 24 || b.length != 24 || b[0] <= a[0])
                    throw new IllegalArgumentException(name + " row " + i);
                for (double t = a[0]; t < b[0]; t += .25) {
                    double[] pose = new double[a.length];
                    double u = (t - a[0]) / (b[0] - a[0]);
                    for (int j = 0; j < a.length; j++) {
                        double f = j <= 1 || j == 23 ? u : u * u * (3 - 2 * u);
                        pose[j] = a[j] + (b[j] - a[j]) * f;
                    }
                    // Transfer weight through double support when the planted foot changes.
                    for (int foot : new int[] {19, 22}) {
                        int other = 41 - foot;
                        if (a[foot] > 0 && b[other] > 0 && a[other] == 0 && b[foot] == 0) {
                            pose[foot] = a[foot] * Math.max(0, 1 - 2 * u);
                            pose[other] = b[other] * Math.max(0, 2 * u - 1);
                        }
                    }
                    // Reset after touchdown without playing the arc backward.
                    if (b[23] < a[23]) pose[23] = 0;
                    dance.pose(pose);
                }
            }
            dance.pose(rows.getLast());
            Map<String, Track> body = new HashMap<>();
            dance.keys.forEach((joint, list) -> body.put(joint, new Track(list)));
            return Clip.read(new Clip(body, Map.of()).write());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static float rad(double degrees) {
        return (float) Math.toRadians(degrees);
    }

    private void key(String joint, double[] p, Quaternionf q) {
        boolean hips = joint.equals("hips");
        keys.computeIfAbsent(joint, ignored -> new ArrayList<>())
                .add(
                        new Track.Key(
                                (float) p[0],
                                0,
                                hips ? (float) p[3] / 16 : 0,
                                hips ? (float) p[1] : 0,
                                q.x,
                                -q.y,
                                -q.z,
                                q.w));
    }

    private void pose(double[] p) {
        double yaw = p[2], twist = p[5];
        // Ten ticks from takeoff to landing, with the knees pulling up separately.
        float rise = (float) (56 * p[23] * (1 - p[23]));
        var hips = p.clone();
        hips[3] += rise;
        key("hips", hips, new Quaternionf().rotateY(rad(yaw)));
        key("waist", p, new Quaternionf().rotationYXZ(rad(yaw + twist * .5), rad(p[4] * .5), 0));
        key("chest", p, new Quaternionf().rotationYXZ(rad(yaw + twist), rad(p[4]), rad(p[6])));
        key(
                "head",
                p,
                new Quaternionf()
                        .rotationYXZ(rad(yaw + twist * .25), rad(p[4] * .45), rad(p[6] * .7)));
        side(p, "_r", -1, 7, 17);
        side(p, "_l", 1, 12, 20);
    }

    private void side(double[] p, String suffix, int side, int arm, int foot) {
        key(
                "arm" + suffix,
                p,
                new Quaternionf()
                        .rotationY(rad(p[2] + p[arm]))
                        .rotateZ(rad(-side * p[arm + 2]))
                        .rotateX(rad(-p[arm + 1])));
        key("elbow" + suffix, p, new Quaternionf().rotationX(rad(-p[arm + 3])));
        key("wrist" + suffix, p, new Quaternionf().rotationX(rad(p[arm + 4])));
        Vector3f target =
                new Vector3f(
                        (float) (side * (p[foot] - 1.9)),
                        (float) (p[3] - p[foot + 2]),
                        (float) -p[foot + 1]);
        Limb leg =
                Limb.reach(
                        new Vector3f(), target, 12, 6, false, new Vector3f(side * .24f, 0, -1), 0);
        key("leg" + suffix, p, new Quaternionf().rotationY(rad(p[2])).mul(leg.turn()));
        key("knee" + suffix, p, new Quaternionf().rotationX(leg.bend().angle()));
    }
}
