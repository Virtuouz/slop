package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Exposure numbers are absolute within the edit. A path's last mark is its exclusive out. */
record MobCast(Map<String, Role> roles, Map<String, Take> takes) {
    record Role(String body, SocketKit kit, boolean iron) {}

    record Take(int first, List<Track> tracks) {}

    record Cue(int frame, String move, int span, boolean loop) {
        Cue {
            if (span <= 0) throw new IllegalArgumentException(move);
        }

        double phase(int now) {
            int age = now - frame;
            return (loop ? age % span : Math.min(age, span)) / (double) span;
        }
    }

    record Mark(Vec3 feet, float yaw) {}

    record Track(String actor, double[][] path, List<Cue> cues) {
        Track {
            if (path.length < 2 || cues.isEmpty() || cues.getFirst().frame > path[0][0])
                throw new IllegalArgumentException(actor);
            double last = Double.NEGATIVE_INFINITY;
            for (double[] p : path) {
                if (p.length != 5 || p[0] <= last) throw new IllegalArgumentException(actor);
                last = p[0];
            }
            last = Double.NEGATIVE_INFINITY;
            for (Cue cue : cues) {
                if (cue.frame <= last) throw new IllegalArgumentException(actor);
                last = cue.frame;
            }
        }

        boolean visible(int f) {
            return f >= path[0][0] && f < path[path.length - 1][0];
        }

        Cue cue(int f) {
            for (Cue c : cues.reversed()) if (f >= c.frame) return c;
            throw new IllegalArgumentException(actor);
        }

        Mark mark(int f) {
            for (int i = 1; i < path.length; i++) {
                double[] a = path[i - 1], b = path[i];
                if (f >= b[0]) continue;
                double t = (f - a[0]) / (b[0] - a[0]);
                return new Mark(
                        new Vec3(a[1], a[2], a[3]).lerp(new Vec3(b[1], b[2], b[3]), t),
                        (float) Math.toRadians(-a[4] - t * (b[4] - a[4])));
            }
            throw new IllegalArgumentException(actor);
        }
    }

    static MobCast load() {
        try (var reader =
                new InputStreamReader(
                        Objects.requireNonNull(
                                MobCast.class.getResourceAsStream("/stand/cast.json")),
                        StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, MobCast.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // The left fist guides the shot. Draw the other fist back beside the jaw.
    static Stance.Solved archer(Stance.Solved pose, float draw) {
        var target = new Vector3f(pose.neck()).add(-3.4f, -1, -3.5f);
        Limb arm = pose.main();
        var pulled = Limb.reach(arm.at(), target, Skeleton.ARM, 4, true, new Vector3f(-1, 0, 1), 0);
        return new Stance.Solved(
                pose.neck(),
                pose.chest(),
                pose.waist(),
                pose.head(),
                arm.mix(pulled, draw),
                pose.other(),
                pose.mainLeg(),
                pose.otherLeg(),
                pose.hips(),
                pose.followed());
    }

    static Clip clip(String name) {
        return MobDance.load(
                switch (name) {
                    case "leap" -> "bone_turn";
                    case "flinch" -> "bone_hit";
                    case "stand" -> "rot_idle";
                    default -> "cast/" + name;
                });
    }
}
