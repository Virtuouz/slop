package io.github.virtuouz.slop.combat.client.knight;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Root-relative pivots, with absolute rotations in player space. */
public final class KnightMotion {
    private KnightMotion() {}

    public record Pose(Vec3[] points, Quaternionf[] rotations) {
        public Vec3[] landmarks() {
            var result = new Vec3[10];
            int i = 0;
            for (int index : new int[] {6, 13, 9, 16, 3}) result[i++] = points[index];
            result[i++] =
                    points[6].add(
                            new Vec3(rotations[2].transform(new org.joml.Vector3f(0, 1.17f, 0))));
            for (float x : new float[] {-.494f, .494f})
                for (float y : new float[] {-.655f, .655f})
                    result[i++] =
                            points[17].add(
                                    new Vec3(
                                            rotations[3].transform(
                                                    new org.joml.Vector3f(x, y, 0))));
            return result;
        }

        // Keep the authored roll, even as a forearm passes vertically upwards.
        // Only the swing changes when the walking pose replaces a segment.
        Pose oriented() {
            var q = rotations.clone();
            int j = 6;
            for (int i : new int[] {4, 5, 7, 8, 11, 12, 14, 15}) {
                var axis = q[j].transform(new org.joml.Vector3f(0, -1, 0));
                var bone = points[i + 1].subtract(points[i]).toVector3f();
                q[j] = new Quaternionf().rotationTo(axis, bone).mul(q[j]).normalize();
                j++;
            }
            return new Pose(points, q);
        }

        // A knee has a bend plane as well as a direction. Blending thigh and shin
        // independently can straighten it completely when the two planes turn.
        private Quaternionf legFrame(int hip) {
            var axis = points[hip + 2].subtract(points[hip]);
            var pole = points[hip + 1].subtract(points[hip]);
            return new Quaternionf().lookAlong(axis.toVector3f(), pole.toVector3f()).conjugate();
        }

        private void mixLeg(Vec3[] a, int hip, Pose next, double t) {
            double start = points[hip].distanceTo(points[hip + 2]);
            double end = next.points[hip].distanceTo(next.points[hip + 2]);
            double reach = start + (end - start) * t;
            var frame = legFrame(hip).slerp(next.legFrame(hip), (float) t);
            var axis = new Vec3(frame.transform(new org.joml.Vector3f(0, 0, -1)));
            var bend = new Vec3(frame.transform(new org.joml.Vector3f(0, 1, 0)));
            Footwork.bend(a, hip, reach, axis, bend);
        }

        Pose mix(Pose next, double t) {
            var a = new Vec3[19];
            var q = new Quaternionf[14];
            for (int i = 0; i < a.length; i++) a[i] = points[i].lerp(next.points[i], t);
            for (int i = 0; i < q.length; i++)
                q[i] = new Quaternionf(rotations[i]).slerp(next.rotations[i], (float) t);
            // Rotate each bone along its shortest arc and rebuild down the chain.
            mixLeg(a, 7, next, t);
            mixLeg(a, 14, next, t);
            for (int base : new int[] {4, 11}) {
                for (int j = base; j < base + 2; j++) {
                    var u = points[j + 1].subtract(points[j]);
                    var v = next.points[j + 1].subtract(next.points[j]);
                    var turn = new Quaternionf().rotationTo(u.toVector3f(), v.toVector3f());
                    var direction =
                            new Quaternionf().slerp(turn, (float) t).transform(u.toVector3f());
                    a[j + 1] = a[j].add(new Vec3(direction));
                }
            }
            a[10] = a[6];
            a[17] = a[13].add(new Vec3(q[3].transform(new org.joml.Vector3f(0, 0, .215F))));
            return new Pose(a, q);
        }
    }

    static final java.util.Map<String, Pose[]> clips = new java.util.LinkedHashMap<>();

    static {
        try (var in =
                new DataInputStream(
                        new BufferedInputStream(
                                KnightMotion.class.getResourceAsStream("/knight.bin")))) {
            for (int n = 0; n < 35; n++) {
                String name = in.readUTF();
                Pose[] frames = new Pose[in.readUnsignedShort()];
                for (int j = 0; j < frames.length; j++) {
                    var a = new Vec3[19];
                    var q = new Quaternionf[14];
                    for (int i = 0; i < a.length; i++)
                        a[i] = new Vec3(in.readFloat(), in.readFloat(), in.readFloat());
                    for (int i = 0; i < q.length; i++)
                        q[i] =
                                new Quaternionf(
                                                in.readFloat(),
                                                in.readFloat(),
                                                in.readFloat(),
                                                in.readFloat())
                                        .normalize();
                    a[17] = a[13].add(new Vec3(q[3].transform(new org.joml.Vector3f(0, 0, .215F))));
                    frames[j] = new Pose(a, q);
                }
                clips.put(name, frames);
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** Testbed renderer audit. Walk the packed samples without a gameplay clock. */
    public static KnightBody.Preview audit(int sample) {
        for (var entry : clips.entrySet()) {
            if (sample < entry.getValue().length)
                return new KnightBody.Preview(entry.getKey(), sample / 4.);
            sample -= entry.getValue().length;
        }
        return new KnightBody.Preview("Raise", 0);
    }

    static Pose at(String clip, double tick) {
        var frames = clips.get(clip);
        double index = Math.clamp(tick * 4, 0, frames.length - 1);
        int i = (int) index;
        return index == i ? frames[i] : frames[i].mix(frames[i + 1], index - i);
    }
}
