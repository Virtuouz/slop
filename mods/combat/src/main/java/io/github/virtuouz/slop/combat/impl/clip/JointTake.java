package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Sections;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.io.*;
import java.util.Base64;
import java.util.zip.GZIPInputStream;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Body-space samples in blocks and model rotations. Travel is a separate translation. */
public final class JointTake {
    final int count;
    private final int stride;
    private static final float PIXEL = .9375f / 16;
    private final float[] data;
    private final int last;

    public boolean paired() {
        return count == 20;
    }

    private JointTake(float[] data, int count) {
        this.count = count;
        stride = count * 7 + 3;
        this.data = data;
        last = data.length / stride - 1;
        for (int i = 0; i <= last; i++)
            for (int j = 0; j < count; j++) {
                int offset = i * stride + j * 7 + 3;
                Quaternionf q =
                        new Quaternionf(
                                data[offset], data[offset + 1], data[offset + 2], data[offset + 3]);
                if (!q.isFinite() || Math.abs(q.lengthSquared() - 1) > .002)
                    throw new IllegalArgumentException("Invalid joint rotation");
                int parent =
                        switch (j) {
                            case 0 -> 1;
                            case 1, 3 -> 2;
                            case 5, 6, 8, 9, 10, 12, 13, 15, 16, 17 -> j - 1;
                            default -> j;
                        };
                int prev = i == 0 ? parent * 7 + 3 : offset - stride;
                float dot = 0;
                for (int k = 0; k < 4; k++) dot += data[offset + k] * data[prev + k];
                if (dot < 0) for (int k = 0; k < 4; k++) data[offset + k] = -data[offset + k];
            }
    }

    static JointTake read(DataInputStream in, float ticks, boolean packed) throws IOException {
        return read(in, ticks, packed, 19);
    }

    static JointTake read(DataInputStream in, float ticks, boolean packed, int count)
            throws IOException {
        int stride = count * 7 + 3;
        int n = Math.round(ticks * 4);
        if (n < 1 || n > 65535 || n != ticks * 4)
            throw new IllegalArgumentException("Invalid sample count");
        float[] data = new float[(n + 1) * stride];
        for (int i = 0; i < data.length; i++) {
            data[i] =
                    packed && scale(i, count) != 0
                            ? in.readShort() / scale(i, count)
                            : in.readFloat();
            if (!Float.isFinite(data[i]))
                throw new IllegalArgumentException("Invalid joint component");
        }
        return new JointTake(data, count);
    }

    static JointTake source(String text, float ticks) {
        try (var in =
                new DataInputStream(
                        new GZIPInputStream(
                                new ByteArrayInputStream(Base64.getDecoder().decode(text))))) {
            var result = read(in, ticks, false);
            if (in.read() != -1) throw new IllegalArgumentException("Extra joint samples");
            return result;
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid joint samples", e);
        }
    }

    private static float scale(int index, int count) {
        int stride = count * 7 + 3;
        int k = index % stride;
        if (k < count * 7 && k % 7 >= 3) return 32767;
        // Keep the pelvis and wrists exact. Rounding their difference can add a reversal.
        return k / 7 == 0 || k / 7 == 6 || k / 7 == 13 ? 0 : 1000;
    }

    void write(DataOutputStream out) throws IOException {
        for (int i = 0; i < data.length; i++) {
            if (scale(i, count) == 0) {
                out.writeFloat(data[i]);
                continue;
            }
            int x = Math.round(data[i] * scale(i, count));
            if (x != (short) x) throw new IllegalArgumentException("Joint outside packed range");
            out.writeShort(x);
        }
    }

    private float value(int k, int i) {
        return data[Math.clamp(i, 0, last) * stride + k];
    }

    private float sample(int k, double tick) {
        double t = Math.clamp(tick * 4, 0, last);
        int i = (int) t;
        float u = (float) (t - i);
        float a = value(k, i - 1), b = value(k, i), c = value(k, i + 1), d = value(k, i + 2);
        return b + u * .5f * (c - a + u * (2 * a - 5 * b + 4 * c - d + u * (3 * (b - c) + d - a)));
    }

    public Vector3f position(int j, double t, boolean mirror) {
        int i = j * 7;
        return new Vector3f((mirror ? -1 : 1) * sample(i, t), sample(i + 1, t), sample(i + 2, t));
    }

    public Quaternionf turn(int j, double t, boolean mirror) {
        int i = j * 7 + 3;
        float s = mirror ? -1 : 1;
        return new Quaternionf(
                        sample(i, t), s * sample(i + 1, t), s * sample(i + 2, t), sample(i + 3, t))
                .normalize();
    }

    private Vector3f point(int j, double t, boolean mirror) {
        var p = position(j, t, mirror);
        return p.set(p.x / PIXEL, 24 - p.y / PIXEL, -p.z / PIXEL);
    }

    private Limb part(
            int top,
            int middle,
            int end,
            float joint,
            float length,
            float aside,
            double t,
            boolean mirror) {
        var origin = point(top, t, mirror);
        var q = turn(top, t, mirror);
        var inv = new Quaternionf(q).conjugate();
        var lower = new Quaternionf(inv).mul(turn(middle, t, mirror));
        var lastTurn = new Quaternionf(inv).mul(turn(end, t, mirror));
        var mid =
                inv.transform(point(middle, t, mirror).sub(origin))
                        .sub(lower.transform(new Vector3f(aside, 0, 0)));
        var tip =
                inv.transform(point(end, t, mirror).sub(origin))
                        .sub(lastTurn.transform(new Vector3f(aside, 0, 0)));
        return new Limb(
                origin,
                q,
                new Bend(
                        0,
                        joint,
                        0,
                        null,
                        aside,
                        null,
                        new Sections(joint, length, mid, tip, lower, lastTurn)));
    }

    public Stance.Solved pose(double t, boolean mirror) {
        int sign = mirror ? -1 : 1;
        var torso = part(2, 1, 0, 8, 12, 0, t, mirror);
        return new Stance.Solved(
                torso.at(),
                torso.turn(),
                torso.bend(),
                turn(3, t, mirror),
                part(4, 5, 6, 4, 9, -sign, t, mirror),
                part(11, 12, 13, 4, 9, sign, t, mirror),
                part(7, 8, 9, 6, 10.8f, 0, t, mirror),
                part(14, 15, 16, 6, 10.8f, 0, t, mirror),
                point(0, t, mirror),
                0);
    }

    // xyz is wrist to palm in the hand frame. w is palm to pivot along the shaft.
    public float initialMount() {
        return socket(0, false).w * PIXEL;
    }

    Vector4f socket(double t, boolean mirror) {
        return socket(t, mirror, false);
    }

    Vector4f socket(double t, boolean mirror, boolean other) {
        int wrist = other ? 13 : 6;
        int weapon = other ? 19 : 18;
        var delta = point(weapon, t, mirror).sub(point(wrist, t, mirror));
        var axis = turn(weapon, t, mirror).transform(new Vector3f(0, 0, 1));
        float along = delta.dot(axis);
        var palm = turn(wrist, t, mirror).transformInverse(delta.fma(-along, axis));
        return new Vector4f(palm, along);
    }

    public Stance item(Stance.Solved pose, double t, boolean mirror) {
        int sign = mirror ? -1 : 1;
        var weapon = turn(18, t, mirror);
        return new Stance(
                pose.hips(),
                turn(0, t, mirror),
                pose.chest(),
                pose.head(),
                new Stance.Hand(point(18, t, mirror), new Vector3f(0, 0, 1), weapon),
                paired()
                        ? new Stance.Hand(
                                point(19, t, mirror), new Vector3f(0, 0, 1), turn(19, t, mirror))
                        : Stance.hand(pose.other(), sign, weapon),
                Stance.foot(pose.mainLeg()),
                Stance.foot(pose.otherLeg()));
    }
}
