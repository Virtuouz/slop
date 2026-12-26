package io.github.virtuouz.slop.bosses.client.giant;

import io.github.virtuouz.slop.bosses.giant.GiantBody;
import io.github.virtuouz.slop.bosses.giant.GiantStance;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Turns every bone of her model for a stance. What her arms do is worked out by {@link GiantBody},
 * which the server shares; the rest is only seen.
 */
public final class GiantBones {
    private static final String[] SIDES = {"right", "left"};

    /**
     * @param parent its number, or -1
     * @param rest how it is turned in the model, in degrees
     * @param poses of a finger: flat, at ease and shut, in degrees
     */
    public record Bone(String name, int parent, float[] pivot, float[] rest, float[][] poses) {}

    private final List<Bone> bones;
    private final Map<String, Integer> numbers = new HashMap<>();

    public GiantBones(List<Bone> bones) {
        this.bones = bones;
        for (int i = 0; i < bones.size(); i++) {
            numbers.put(bones.get(i).name(), i);
        }
    }

    public List<Bone> bones() {
        return bones;
    }

    /** From each bone's own place in the model to the middle of the island. */
    public Matrix4f[] pose(GiantBody body, float clock) {
        Matrix4f[] out = new Matrix4f[bones.size()];
        for (int i = 0; i < out.length; i++) {
            Bone bone = bones.get(i);
            Matrix4f own = arm(bone, body);
            if (own == null) {
                float[] p = bone.pivot();
                Matrix4f parent;
                float[] q;
                if (bone.name().equals("body")) {
                    parent = body.body;
                    q = new float[3];
                } else if (bone.name().equals("chest")) {
                    parent = body.chest;
                    q = new float[3];
                } else {
                    parent = out[bone.parent()];
                    q = bones.get(bone.parent()).pivot();
                }
                own = new Matrix4f(parent).translate(p[0] - q[0], p[1] - q[1], p[2] - q[2]);
                if (bone.rest() != null) {
                    turn(own, bone.rest());
                }
                move(bone, own, body.stance, body, clock);
            }
            out[i] = own;
        }
        return out;
    }

    private static Matrix4f arm(Bone bone, GiantBody body) {
        for (int arm = 0; arm < 2; arm++) {
            Vector3f at;
            Quaternionf turned;
            if (bone.name().equals("upper_" + SIDES[arm])) {
                at = body.shoulder[arm];
                turned = body.upper[arm];
            } else if (bone.name().equals("fore_" + SIDES[arm])) {
                at = body.elbow[arm];
                turned = body.fore[arm];
            } else if (bone.name().equals("hand_" + SIDES[arm])) {
                at = body.wrist[arm];
                turned = body.hand[arm];
            } else {
                continue;
            }
            return new Matrix4f().translation(at).rotate(turned);
        }
        return null;
    }

    private static void move(
            Bone bone, Matrix4f to, GiantStance stance, GiantBody body, float clock) {
        String name = bone.name();
        if (bone.poses() != null) {
            finger(bone, to, stance, clock);
        } else if (name.startsWith("held")) {
            // Only while the hand is all but shut.
            float held = Math.clamp(body.fist(name.endsWith("right") ? 0 : 1) * 3 - 2, 0, 1);
            to.scale(held);
        } else if (name.equals("neck")) {
            to.rotateX(radians(-stance.look() * 0.3F)).rotateY(radians(stance.turn() * 0.3F));
        } else if (name.equals("head")) {
            to.rotateY(radians(stance.turn() * 0.7F))
                    .rotateX(radians(-stance.look() * 0.7F))
                    .rotateZ(radians(stance.tilt()));
        } else if (name.startsWith("eye")) {
            to.scale(1, 1 - 0.9F * stance.lids(), 1);
        } else if (name.startsWith("ray")) {
            // Each sways by itself, slowly, like hair under water.
            int i = Integer.parseInt(name.substring(3));
            float sway = (float) Math.sin(clock / 47 + i * 2.1F);
            to.rotateZ(radians(sway * 1.8F))
                    .rotateX(radians((float) Math.sin(clock / 61 + i * 1.3F) * 2.5F));
            float long_ = stance.rays() * (1 + 0.035F * (float) Math.sin(clock / 33 + i * 1.7F));
            to.scale(long_);
        } else if (name.startsWith("ring")) {
            boolean outer = name.endsWith("3");
            to.rotateX(radians(2.5F * (float) Math.sin(clock / 97 + (outer ? 2 : 0))));
            to.rotateZ(clock / (outer ? -900 : 620));
        } else if (name.equals("wound")) {
            float beat = (float) Math.sin(clock / 14);
            to.scale(1 + 0.05F * beat * Math.abs(beat));
        }
    }

    /** One after the other, never all alike. */
    private static void finger(Bone bone, Matrix4f to, GiantStance stance, float clock) {
        String name = bone.name();
        int finger = name.charAt(6) - '0';
        float curl = stance.curl(name.endsWith("right") ? 0 : 1);
        float open = Math.clamp(2 - curl, 0, 1);
        curl += open * 0.13F * (float) Math.sin(clock / 26 - finger * 0.75F);
        curl += open * 0.09F * (finger - 1.5F);
        curl = Math.clamp(curl, 0, 2);
        int low = curl < 1 ? 0 : 1;
        float part = curl - low;
        float[] a = bone.poses()[low];
        float[] b = bone.poses()[low + 1];
        turn(
                to,
                new float[] {
                    a[0] + (b[0] - a[0]) * part,
                    a[1] + (b[1] - a[1]) * part,
                    a[2] + (b[2] - a[2]) * part
                });
    }

    private static void turn(Matrix4f to, float[] degrees) {
        to.rotateZ(radians(degrees[2])).rotateY(radians(degrees[1])).rotateX(radians(degrees[0]));
    }

    private static float radians(float degrees) {
        return (float) Math.toRadians(degrees);
    }
}
