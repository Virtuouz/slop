package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

class HammerPoseTest {
    private static final float PIXEL = .9375f / 16;

    @Test
    void pickupKeepsTheSameArcAcrossHalfATurn() throws Exception {
        var file =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "art/trial/hammer/inputs/left.gltf");
        var baked = ClipCompiler.compile(Files.readAllBytes(file));
        var clip = baked.clip().orElseThrow();
        var support = baked.support().orElseThrow();
        var start = Drawing.joints(clip, 0, false);
        var arm = start.other();
        var turn = new Quaternionf(arm.turn()).rotateX((float) Math.PI);
        var player = new DrawnMotion();
        Quaternionf previous = null;
        for (int i = -1; i <= 1; i++) {
            var opposite = new Limb(arm.at(), new Quaternionf(turn).rotateX(.01f * i), arm.bend());
            var guard =
                    new Stance.Solved(
                            start.neck(),
                            start.chest(),
                            start.waist(),
                            start.head(),
                            start.main(),
                            opposite,
                            start.mainLeg(),
                            start.otherLeg(),
                            start.hips(),
                            0);
            var pose =
                    player.sample(
                            clip,
                            support,
                            0,
                            false,
                            guard,
                            .5f,
                            0,
                            i * .25,
                            0,
                            new Matrix4f(),
                            Vec3.ZERO);
            if (previous != null) assertTrue(Math.abs(previous.dot(pose.other().turn())) > .999);
            previous = pose.other().turn();
        }
    }

    @Test
    void replay() throws Exception {
        Path trial = Path.of(System.getProperty("slop.combat.folder"), "art/trial/hammer");
        for (String take :
                List.of(
                        "inputs/left",
                        "inputs/back",
                        "inputs/crouch",
                        "main/main",
                        "main/main_slam",
                        "inputs/forward",
                        "inputs/right",
                        "inputs/jump",
                        "inputs/sprint",
                        "inputs/sprintjump",
                        "special/special")) {
            byte[] data = Files.readAllBytes(trial.resolve(take + ".gltf"));
            var baked = ClipCompiler.compile(data);
            var packed = Clip.read(baked.clip().orElseThrow().write());
            Map<String, Track> keys = new TreeMap<>();
            Gltf.read(data)
                    .getFirst()
                    .nodes()
                    .forEach((name, track) -> {
                        if (!name.startsWith("track_")) keys.put(name, new Track(track));
                    });
            var source = new Clip(keys, Map.of());
            // Exercise both readers. The old channels describe a solved rig,
            // while the measured stations are exported independently.
            var legacy = Clip.read(new Clip(packed.body(), packed.own()).write());
            var measured = baked.clip().orElseThrow();
            assertTrue(measured.take() != null);
            for (int mode = 0; mode < 3; mode++) {
                for (boolean target : List.of(false, true)) {
                    play(take, source, legacy, baked, mode, target);
                    play(take, measured, packed, baked, mode, target);
                }
            }
        }
    }

    // Blender contact marks on the game clock. The second clip starts at drawing tick 43.
    private static double[] contacts(String name) {
        return switch (name) {
            case "inputs/left" -> new double[] {9.75};
            case "inputs/right" -> new double[] {10.25};
            case "inputs/forward" -> new double[] {10};
            case "inputs/back" -> new double[] {7.75};
            case "inputs/crouch" -> new double[] {9.25};
            case "inputs/jump" -> new double[] {13.75};
            case "inputs/sprint" -> new double[] {12.5};
            case "inputs/sprintjump" -> new double[] {27.25};
            case "main/main" -> new double[] {8, 32 / 1.5};
            case "main/main_slam" -> new double[] {19 / 1.5};
            case "special/special" -> new double[] {33.5, 44.5, 53.5, 61 + 1. / 6, 115 / 1.5};
            default -> throw new IllegalArgumentException(name);
        };
    }

    private static void play(
            String take,
            Clip source,
            Clip packed,
            ClipCompiler.Compiled baked,
            int mode,
            boolean target) {
        DrawnMotion player = new DrawnMotion();
        var support = baked.support().orElseThrow();
        var halt = new Halt();
        double rate = take.startsWith("inputs") ? 1 : 1.5;
        double[] hits = contacts(take);
        int next = 0;
        List<Vector4f> prevTurn = null, prevSpeed = null, prevAcceleration = null;
        List<Vector3f> last = null, before = null, prior = null;
        for (double time = 0; time <= packed.ticks() / rate; time += .25) {
            if (target && next < hits.length && time >= hits[next]) halt.bite(hits[next++], 1);
            double picture = time - halt.behind(time);
            double tick = picture * rate;
            var root = support.art().root().at(tick).place();
            float yaw = mode == 2 ? (float) (.5 * Math.sin(picture * .12)) : 0;
            var origin = new Vec3(root.x, root.y, root.z + (mode == 1 ? .06 * picture : 0));
            var model =
                    new Matrix4f().rotateY(yaw).scale(PIXEL, -PIXEL, -PIXEL).translate(0, -24, 0);
            var shown =
                    player.sample(
                            packed, support, tick, false, null, 1, 0, picture, 0, model, origin);
            var original = stations(source, tick);
            var expected = points(original);
            var uncorrected = points(stations(packed, tick));
            var actual = points(shown);
            for (int i = 0; i < actual.size(); i++) {
                var correction = actual.get(i).sub(expected.get(i)).mul(PIXEL);
                String where =
                        take
                                + " mode "
                                + mode
                                + " target "
                                + target
                                + " at "
                                + tick
                                + " joint "
                                + i;
                // Walking and turning can displace a planted boot or its releasing leg.
                // Check the packed result before any such correction on every frame too.
                assertTrue(uncorrected.get(i).distance(expected.get(i)) * PIXEL <= .015, where);
                if (i < 9 || mode == 0)
                    assertTrue(
                            correction.length() <= .015, where + " error " + correction.length());
                if (prior != null) {
                    var a = new Vector3f(last.get(i)).fma(-2, before.get(i)).add(prior.get(i));
                    var b = new Vector3f(correction).fma(-2, last.get(i)).add(before.get(i));
                    float jump = Math.min(a.length(), b.length());
                    assertTrue(
                            jump <= .025 || a.dot(b) >= -.5 * a.length() * b.length(),
                            where + " jump " + jump);
                }
            }
            var turns = rotations(shown);
            var reference = rotations(original);
            List<Vector4f> frame = new ArrayList<>(),
                    speed = new ArrayList<>(),
                    acceleration = new ArrayList<>();
            for (int i = 0; i < turns.size(); i++) {
                var q = new Quaternionf(turns.get(i)).div(reference.get(i));
                var v = new Vector4f(q.x, q.y, q.z, q.w);
                frame.add(v);
                if (prevTurn == null) continue;
                if (v.dot(prevTurn.get(i)) < 0) v.negate();
                var velocity = new Vector4f(v).sub(prevTurn.get(i));
                speed.add(velocity);
                if (prevSpeed == null) continue;
                var b = new Vector4f(velocity).sub(prevSpeed.get(i));
                acceleration.add(b);
                if (prevAcceleration == null) continue;
                var a = prevAcceleration.get(i);
                double jump = Math.toDegrees(2 * Math.min(a.length(), b.length()));
                assertTrue(
                        jump <= 8 || a.dot(b) >= -.5 * a.length() * b.length(),
                        take + " rotation " + i + " at " + tick + " jump " + jump);
            }
            prevTurn = frame;
            prevSpeed = speed.isEmpty() ? null : speed;
            prevAcceleration = acceleration.isEmpty() ? null : acceleration;
            prior = before;
            before = last;
            last = actual;
        }
    }

    private static Stance.Solved stations(Clip clip, double tick) {
        return clip.take() == null
                ? Drawing.joints(clip, tick, false)
                : clip.take().pose(tick, false);
    }

    private static List<Quaternionf> rotations(Stance.Solved p) {
        var result = new ArrayList<Quaternionf>();
        result.add(p.head());
        result.add(p.chest());
        result.add(p.waist().end(new Quaternionf(p.chest())));
        for (var limb : List.of(p.main(), p.other(), p.mainLeg(), p.otherLeg())) {
            result.add(limb.turn());
            result.add(limb.end());
        }
        return result;
    }

    private static List<Vector3f> points(Stance.Solved pose) {
        var result = new ArrayList<Vector3f>();
        result.add(new Vector3f(pose.hips()));
        result.add(new Vector3f(pose.neck()));
        result.add(pose.head().transform(new Vector3f(0, -8, 0)).add(pose.neck()));
        for (int x : new int[] {-1, 1}) {
            var arm = x < 0 ? pose.main() : pose.other();
            result.add(new Vector3f(arm.at()));
            result.add(arm.point(new Vector3f(x, 4, 0)));
            result.add(arm.point(new Vector3f(x, 9, 0)));
        }
        for (var leg : List.of(pose.mainLeg(), pose.otherLeg())) {
            result.add(new Vector3f(leg.at()));
            result.add(leg.point(new Vector3f(0, 6, 0)));
            result.add(leg.point(new Vector3f(0, 12, -2)));
        }
        return result;
    }
}
