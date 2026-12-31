package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import io.github.virtuouz.slop.combat.impl.move.Timing;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Stage directions in world coordinates. All times are in ticks, including fractional marks. */
record Scene(
        long seed,
        double end,
        int fps,
        String aspect,
        boolean letterbox,
        List<Actor> actors,
        List<Key> camera,
        List<Slow> slow,
        List<Shake> shake,
        List<CourtLight> lights,
        List<Drawing> figures) {
    record Drawing(String name, double from, FigureClip clip, Map<String, String> props) {
        Drawing {
            if (props != null && !props.isEmpty()) {
                var mounts = new java.util.LinkedHashMap<String, String>();
                if (clip.props() != null) mounts.putAll(clip.props());
                mounts.putAll(props);
                clip =
                        new FigureClip(
                                clip.origin(),
                                clip.tracks(),
                                clip.parents(),
                                clip.boxes(),
                                clip.colors(),
                                mounts);
            }
        }
    }

    record Actor(
            String name,
            String type,
            double[] at,
            float yaw,
            String skin,
            boolean slim,
            Map<String, String> gear,
            List<Action> actions) {}

    record Action(
            double t,
            String op,
            double duration,
            double[] by,
            double degrees,
            double height,
            String move,
            String node,
            double offset,
            double speed,
            List<double[]> clock,
            boolean planted) {
        double progress(double time) {
            return time < t ? 0 : duration == 0 ? 1 : Math.min(1, (time - t) / duration);
        }

        Vec3 travel(double time) {
            double u = progress(time);
            return switch (op) {
                case "walk" -> point(by).scale(u);
                case "knock" -> point(by).scale(u * (2 - u)).add(0, 4 * height * u * (1 - u), 0);
                case "jump" ->
                        (by == null ? Vec3.ZERO : point(by).scale(u))
                                .add(0, 4 * height * u * (1 - u), 0);
                case "stagger" -> point(by).scale(Math.sin(Math.PI * u));
                default -> Vec3.ZERO;
            };
        }

        // Corners are [elapsed scene ticks, node tick]. Equal node ticks hold a pose.
        Timing timing(double length) {
            if (speed < 0 || offset < 0 || offset > length)
                throw new IllegalArgumentException(move);
            var file = new ArrayList<>(List.of(offset));
            var real = new ArrayList<>(List.of(0.0));
            if (clock != null)
                for (var key : clock) {
                    if (key[0] <= real.getLast() || key[1] < file.getLast() || key[1] > length)
                        throw new IllegalArgumentException("Bad clock for " + move);
                    real.add(key[0]);
                    file.add(key[1]);
                }
            if (op.equals("hold")) {
                if (duration <= 0) throw new IllegalArgumentException("Hold needs duration");
                real.add(real.getLast() + duration);
                file.add(file.getLast());
            } else if (file.getLast() < length) {
                real.add(real.getLast() + (length - file.getLast()) / (speed == 0 ? 1 : speed));
                file.add(length);
            }
            return new Timing(List.copyOf(file), List.copyOf(real));
        }
    }

    record Slow(double t, double until, double rate) {}

    record Shake(double t, double duration, double amount) {}

    record Key(
            double t,
            double[] eye,
            double[] at,
            double[] angles,
            double fov,
            double roll,
            boolean cut,
            boolean linear) {
        Vec3 target() {
            if (at != null) return point(at);
            double yaw = Math.toRadians(angles[0]), pitch = Math.toRadians(angles[1]);
            return point(eye)
                    .add(
                            -Math.sin(yaw) * Math.cos(pitch),
                            -Math.sin(pitch),
                            Math.cos(yaw) * Math.cos(pitch));
        }
    }

    record View(Vec3 eye, Vec3 at, double fov, double roll) {}

    static Scene load(String name) {
        if (!name.matches("[a-z0-9_-]+")) throw new IllegalArgumentException(name);
        try (var reader =
                new InputStreamReader(
                        Objects.requireNonNull(
                                Scene.class.getResourceAsStream("/stage/" + name + ".json"), name),
                        StandardCharsets.UTF_8)) {
            Scene scene = new Gson().fromJson(reader, Scene.class);
            scene.validate();
            return scene;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void validate() {
        if (end <= 0
                || (fps != 30 && fps != 60)
                || !List.of("16:9", "4:3", "9:16").contains(aspect))
            throw new IllegalArgumentException("Bad scene duration, fps or aspect");
        if (lights != null) lights.forEach(CourtLight::validate);
        double last = -1;
        for (Key k : camera) {
            if (k.t <= last || k.fov <= 0 || k.fov >= 180 || k.target().equals(point(k.eye)))
                throw new IllegalArgumentException("Bad camera key at " + k.t);
            last = k.t;
        }
        if (camera.getFirst().t != 0)
            throw new IllegalArgumentException("Camera must start at zero");
        last = 0;
        if (slow != null)
            for (Slow s : slow) {
                if (s.t < last || s.until <= s.t || s.rate < 1 || s.rate > 20)
                    throw new IllegalArgumentException("Bad slow span at " + s.t);
                last = s.until;
            }
        for (Actor actor : actors) {
            last = 0;
            for (Action a : actor.actions) {
                if (a.t < last
                        || a.duration < 0
                        || !List.of(
                                        "move", "hold", "turn", "walk", "jump", "knock", "stagger",
                                        "hit")
                                .contains(a.op))
                    throw new IllegalArgumentException(actor.name + " at " + a.t);
                last = a.t;
            }
        }
    }

    static Vec3 point(double[] p) {
        return new Vec3(p[0], p[1], p[2]);
    }

    // Integrate in presentation seconds, splitting frames which straddle a rate change.
    double time(int frame) {
        double seconds = frame / (double) fps;
        double t = 0;
        if (slow != null)
            for (Slow s : slow) {
                if (seconds <= (s.t - t) / 20) break;
                seconds -= (s.t - t) / 20;
                if (seconds <= (s.until - s.t) / s.rate) return s.t + seconds * s.rate;
                seconds -= (s.until - s.t) / s.rate;
                t = s.until;
            }
        return t + seconds * 20;
    }

    float rate(double time) {
        if (slow != null)
            for (Slow s : slow) if (time >= s.t && time < s.until) return (float) s.rate;
        return 20;
    }

    View view(double time) {
        Key a = camera.getFirst(), b = a;
        for (Key key : camera) {
            if (key.t > time) {
                if (!key.cut) b = key;
                break;
            }
            a = b = key;
        }
        double u = a == b ? 0 : (time - a.t) / (b.t - a.t);
        if (!a.linear) u = u * u * (3 - 2 * u);
        Vec3 eye = point(a.eye).lerp(point(b.eye), u);
        Vec3 at = a.target().lerp(b.target(), u);
        if (a.angles != null && b.angles != null) {
            double yaw = Math.toRadians(a.angles[0] + u * (b.angles[0] - a.angles[0]));
            double pitch = Math.toRadians(a.angles[1] + u * (b.angles[1] - a.angles[1]));
            at =
                    eye.add(
                            -Math.sin(yaw) * Math.cos(pitch),
                            -Math.sin(pitch),
                            Math.cos(yaw) * Math.cos(pitch));
        }
        if (shake != null)
            for (Shake s : shake) {
                double elapsed = time - s.t;
                if (elapsed >= 0 && elapsed < s.duration) {
                    Random random = new Random(seed ^ Double.doubleToLongBits(s.t));
                    double scale = s.amount * (1 - elapsed / s.duration);
                    eye =
                            eye.add(
                                    scale * Math.sin(elapsed * 6 + random.nextDouble() * 6),
                                    scale * Math.cos(elapsed * 8 + random.nextDouble() * 6),
                                    0);
                }
            }
        return new View(eye, at, a.fov + u * (b.fov - a.fov), a.roll + u * (b.roll - a.roll));
    }
}
