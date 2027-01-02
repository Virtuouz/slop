package io.github.virtuouz.slop.testbed;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Absolute joints and routed line from export_game.py. Times are game ticks. */
enum DartMotion {
    SHORT,
    LONG,
    OUT,
    IN,
    STAB,
    BEHIND,
    VAULT,
    PULL,
    LEDGE,
    MANUAL;

    record Pose(Vec3[] points, Quaternionf[] rotations) {
        // Behind was drawn on the right. Reflect joints and rotations for the left bank.
        Pose mirror() {
            var a = points.clone();
            for (int i = 0; i < a.length; i++) a[i] = a[i].multiply(-1, 1, 1);
            var q = rotations.clone();
            for (int i = 0; i < q.length; i++) {
                var turn = q[i];
                q[i] = new Quaternionf(turn.x, -turn.y, -turn.z, turn.w);
            }
            return new Pose(a, q);
        }

        Pose mix(Pose next, double t) {
            if (t <= 0) return this;
            if (t >= 1) return next;
            var a = new Vec3[44];
            var q = new Quaternionf[5];
            for (int i = 0; i < a.length; i++) a[i] = points[i].lerp(next.points[i], t);
            for (int i = 0; i < q.length; i++)
                q[i] = new Quaternionf(rotations[i]).slerp(next.rotations[i], (float) t);
            // Rotate each bone along its shortest arc and rebuild down the chain.
            for (int base : new int[] {4, 7, 11, 14}) {
                for (int j = base; j < base + 2; j++) {
                    var u = points[j + 1].subtract(points[j]);
                    var v = next.points[j + 1].subtract(next.points[j]);
                    var turn = new Quaternionf().rotationTo(u.toVector3f(), v.toVector3f());
                    var direction =
                            new Quaternionf().slerp(turn, (float) t).transform(u.toVector3f());
                    a[j + 1] = a[j].add(new Vec3(direction));
                }
            }
            var left = a[13].subtract(a[19]);
            for (int j = 19; j <= 24; j++) {
                double r = (j - 19) / 5.;
                a[j] = a[j].add(left.lerp(a[6].subtract(a[24]), r));
            }
            a[19] = a[13];
            a[24] = a[6];
            return new Pose(a, q);
        }
    }

    private Pose[] samples;
    int followUp;
    private int[] contacts;

    static {
        try (var input =
                new DataInputStream(
                        new BufferedInputStream(
                                DartMotion.class.getResourceAsStream("/dart.bin")))) {
            for (var clip : values()) {
                clip.samples = new Pose[input.readUnsignedShort()];
                clip.followUp = input.readUnsignedByte();
                clip.contacts = new int[input.readUnsignedByte()];
                for (int k = 0; k < clip.contacts.length; k++)
                    clip.contacts[k] = input.readUnsignedByte();
                for (int j = 0; j < clip.samples.length; j++) {
                    var a = new Vec3[44];
                    for (int i = 0; i < a.length; i++)
                        a[i] =
                                new Vec3(
                                        input.readShort() * .001,
                                        input.readShort() * .001,
                                        input.readShort() * .001);
                    var q = new Quaternionf[5];
                    for (int i = 0; i < q.length; i++)
                        q[i] =
                                new Quaternionf(
                                                input.readShort() / 30000f,
                                                input.readShort() / 30000f,
                                                input.readShort() / 30000f,
                                                input.readShort() / 30000f)
                                        .normalize();
                    clip.samples[j] = new Pose(a, q);
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static double manualTime(double age) {
        int cut = IN.contacts[1];
        int end = MANUAL.contacts[2];
        return age < cut ? STAB.followUp + (end - STAB.followUp) * age / cut : end + age - cut;
    }

    Pose at(double time) {
        double f = Math.max(0, Math.min(samples.length - 1, time * 3));
        int i = (int) f;
        return i == f ? samples[i] : samples[i].mix(samples[i + 1], f - i);
    }

    static final int[] SHORT_LINKS = {7, 14, 19, 26, 30, 39};
    static final int[] CONTACT = SHORT.contacts;

    int start(int blow) {
        return switch (this) {
            case SHORT -> SHORT_LINKS[blow - 1];
            case LONG -> contacts[blow - 1] - 3;
            case OUT -> contacts[0] - 3;
            default -> 0;
        };
    }

    int length(int blow) {
        return switch (this) {
            case SHORT -> SHORT_LINKS[blow] - start(blow);
            case IN -> followUp;
            default -> 8;
        };
    }
}
