package io.github.virtuouz.slop.combat.impl.clip;

import static io.github.virtuouz.slop.combat.impl.clip.Gltf.require;

import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Check the reduced paths against the joints a client actually unpacks. */
public final class SupportBake {
    private SupportBake() {}

    static Support bake(Support.Art art, Clip clip, BladePath path) {
        var support = sample(art, clip);
        validate(support, clip, path);
        return support;
    }

    /** A companion pose uses the same weapon sockets but lifts its feet at different times. */
    public static Support step(Support.Art art, Clip clip) {
        var sampled = sample(art, clip);
        List<Support.Span> spans = new ArrayList<>();
        for (String foot : List.of("right_toe", "left_toe")) {
            var keys = sampled.feet().get(foot).keys();
            double from = 0;
            boolean down = keys.getFirst().place().y < .002;
            for (var key : keys) {
                boolean next = key.place().y < .002;
                if (next != down || key.tick() == clip.ticks()) {
                    spans.add(
                            new Support.Span(
                                    foot,
                                    down ? Support.Mode.PIVOT : Support.Mode.RELEASE,
                                    from,
                                    key.tick()));
                    from = key.tick();
                    down = next;
                }
            }
        }
        return new Support(
                new Support.Art(
                        art.version(),
                        art.root(),
                        spans,
                        art.sockets(),
                        art.entries(),
                        art.cosmetic(),
                        art.strike(),
                        art.solid(),
                        art.cues()),
                sampled.pelvis(),
                sampled.feet());
    }

    private static Support sample(Support.Art art, Clip clip) {
        require(art.root().ticks() == clip.ticks(), "root duration must match clip");
        Map<String, List<Track.Key>> rows = new TreeMap<>();
        var times = new TreeSet<Double>();
        for (double t = 0; t <= clip.ticks(); t += .25) times.add(t);
        // A full revolution can hide between two identical quarter-tick poses.
        for (var key : clip.body().get("hips").keys()) {
            double t = key.tick();
            if (times.add(t)) times.add(Math.floor(t * 4) / 4 + .125);
        }
        // A fast knee turn can carry a heel off the chord even when the hips
        // barely move. Refine only intervals that would fail interpolation.
        for (double t = .125; t < clip.ticks(); t += .25) {
            if (times.contains(t)) continue;
            var before = body(clip, t - .125);
            var after = body(clip, t + .125);
            for (var entry : body(clip, t).entrySet()) {
                var a = before.get(entry.getKey());
                var b = after.get(entry.getKey());
                var mid =
                        new Track.Pose(
                                a.place().lerp(b.place(), .5),
                                new Quaterniond(a.turn()).slerp(b.turn(), .5));
                if (!matches(mid, entry.getValue())) {
                    times.add(t);
                    break;
                }
            }
        }
        for (double t : times) {
            for (var entry : body(clip, t).entrySet()) {
                var p = entry.getValue().place();
                var q = entry.getValue().turn();
                rows.computeIfAbsent(entry.getKey(), k -> new ArrayList<>())
                        .add(
                                new Track.Key(
                                        (float) t,
                                        (float) p.x,
                                        (float) p.y,
                                        (float) p.z,
                                        (float) q.x,
                                        (float) q.y,
                                        (float) q.z,
                                        (float) q.w));
            }
        }
        Track pelvis = new Track(rows.remove("pelvis"));
        Map<String, Track> feet = new TreeMap<>();
        rows.forEach((name, keys) -> feet.put(name, new Track(keys)));
        return new Support(art, pelvis, feet);
    }

    private static Map<String, Track.Pose> body(Clip clip, double tick) {
        var joints = clip.body();
        var hips = joints.get("hips").at(tick);
        var pelvis = new Track.Pose(hips.place().mul(16 * Support.PIXEL), hips.turn());
        Map<String, Track.Pose> body = new TreeMap<>();
        body.put("pelvis", pelvis);
        for (int side : new int[] {-1, 1}) {
            String suffix = side < 0 ? "_r" : "_l";
            var start = Rig.turn(pelvis.turn()).transform(new Vector3f(side * 1.9f, 0, 0));
            var thigh = Rig.turn(joints.get("leg" + suffix).at(tick).turn());
            var knee = Rig.turn(joints.get("knee" + suffix).at(tick).turn());
            float angle = (float) Math.IEEEremainder(2 * Math.atan2(knee.x, knee.w), 2 * Math.PI);
            var leg = new Limb(start, thigh, new Bend(angle, 6, 0));
            var end = leg.end();
            var turn = new Quaterniond(end.x, -end.y, -end.z, end.w).normalize();
            for (int z : new int[] {-2, 2}) {
                var p = leg.point(new Vector3f(0, 12, z));
                String name = (side < 0 ? "right" : "left") + (z < 0 ? "_toe" : "_heel");
                var point = new Vector3d(p.x, -p.y, -p.z).mul(Support.PIXEL).add(pelvis.place());
                body.put(name, new Track.Pose(point, turn));
            }
        }
        return body;
    }

    /** Also use when checking a decoded sidecar against its companion files. */
    public static void validate(Support support, Clip clip, BladePath path) {
        var art = support.art();
        require(
                art.root().ticks() == clip.ticks() && path.ticks() == clip.ticks(),
                "support duration must match clip and path");
        for (var sections : List.of(art.strike(), art.solid())) {
            sections.forEach((name, section) ->
                    require(
                            path.tracks().containsKey(section.track()),
                            name + " missing track " + section.track()));
        }
        for (Graph.Side hand : Graph.Side.values()) {
            if (path.tracks().containsKey(hand.track()))
                require(art.sockets().containsKey(hand), "missing socket " + hand.track());
        }
        var times = new TreeSet<Double>();
        for (double t = 0; t <= clip.ticks(); t += .125) times.add(t);
        support.pelvis().keys().forEach(key -> times.add((double) key.tick()));
        support.feet()
                .values()
                .forEach(foot -> foot.keys().forEach(key -> times.add((double) key.tick())));
        times.addAll(art.entries().values());
        times.addAll(art.cosmetic().values());
        for (var cue : art.cues()) {
            times.add(cue.tick());
            cue.until().ifPresent(times::add);
        }
        for (var span : art.spans()) {
            times.add(span.from());
            times.add(span.to());
        }
        for (double t : times) {
            var actual = body(clip, t);
            actual.forEach((name, pose) -> {
                var sample =
                        (name.equals("pelvis") ? support.pelvis() : support.feet().get(name)).at(t);
                require(matches(sample, pose), name + " interpolation at " + t);
            });
            art.sockets().forEach((hand, socket) -> checkGrip(clip, path, hand, socket, t));
        }
        for (var span : art.spans()) {
            if (span.mode() == Support.Mode.RELEASE) continue;
            var foot = support.feet().get(span.point());
            var anchor = room(art.root(), foot, span.from());
            for (double t : times.subSet(span.from(), true, span.to(), true)) {
                var point = room(art.root(), foot, t);
                require(
                        Math.abs(point.y - anchor.y) <= Support.PIXEL,
                        span.point() + " lifts at " + t);
                if (span.mode() != Support.Mode.SLIDE) {
                    require(
                            point.distance(anchor) <= 3 * Support.PIXEL,
                            span.point() + " drifts at " + t);
                }
            }
        }
    }

    private static boolean matches(Track.Pose sample, Track.Pose pose) {
        return sample.place().distance(pose.place()) <= Support.PIXEL
                && Math.abs(sample.turn().dot(pose.turn())) >= Math.cos(Math.toRadians(1));
    }

    private static Vector3d room(Track root, Track foot, double tick) {
        var at = root.at(tick);
        return at.turn().transform(foot.at(tick).place()).add(at.place());
    }

    private static void checkGrip(
            Clip clip, BladePath path, Graph.Side hand, Support.Socket socket, double t) {
        var track = path.tracks().get(socket.track());
        require(track != null, "missing socket track " + socket.track());
        var weapon = track.at(t);
        var target = weapon.turn().transform(socket.offset().at(t).place()).add(weapon.place());
        require(
                fist(clip, hand, t, target).distance(target) <= Support.PIXEL,
                hand.track() + " grip misses fist at " + t);
    }

    /** A free hand has no weapon track. Follow its packed joints instead. */
    public static Vector3d fist(Clip clip, Graph.Side hand, double t) {
        return fist(clip, hand, t, null);
    }

    private static Vector3d fist(Clip clip, Graph.Side hand, double t, Vector3d target) {
        var joints = clip.body();
        var hips = joints.get("hips").at(t);
        int side = hand == Graph.Side.MAIN ? -1 : 1;
        String suffix = side < 0 ? "_r" : "_l";
        return Rig.fist(
                hips.place(),
                hips.turn(),
                joints.get("chest").at(t).turn(),
                joints.get("arm" + suffix).at(t).turn(),
                joints.get("elbow" + suffix).at(t).turn(),
                side,
                joints.containsKey("waist") ? joints.get("waist").at(t).turn() : null,
                target,
                t);
    }
}
