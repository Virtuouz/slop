package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.celophane.HandRig.Bone;
import io.github.virtuouz.slop.bosses.celophane.HandRig.Clip;
import io.github.virtuouz.slop.bosses.celophane.HandRig.Key;
import io.github.virtuouz.slop.bosses.celophane.HandRig.Motion;
import io.github.virtuouz.slop.bosses.entity.ArmAim;
import io.github.virtuouz.slop.bosses.entity.Glide;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** A pose of just the bones that carry the hands. Only the last few frames belong to a boss. */
final class HandPose {
    private static final class Joint {
        final Glide<Quaterniond> turn = Glide.turning();
        final Glide<Vector3d> place = Glide.moving();
        final Glide<Vector3d> size = Glide.moving();
        final Matrix4f matrix = new Matrix4f();
        Quaterniond rotation = new Quaterniond();
        Vector3d position = new Vector3d();
        Vector3d scale = new Vector3d(1);
    }

    private final Map<String, Joint> joints = new HashMap<>();
    @Nullable private Clip previous;
    @Nullable private Clip flinch;

    private static Vector3d sample(Key[] keys, double time, double fallback) {
        if (keys.length == 0) {
            return new Vector3d(fallback);
        }
        Key before = keys[0];
        if (time <= before.at()) {
            return new Vector3d(before.value());
        }
        for (int i = 1; i < keys.length; i++) {
            Key next = keys[i];
            if (time <= next.at()) {
                return new Vector3d(before.value())
                        .lerp(
                                new Vector3d(next.value()),
                                (time - before.at()) / (next.at() - before.at()));
            }
            before = next;
        }
        return new Vector3d(before.value());
    }

    record Frame(Clip body, double time, @Nullable Clip hit, double sinceHit) {
        Vector3d read(Key[] base, Key[] over, double fallback) {
            return over.length == 0
                    ? sample(base, time, fallback)
                    : sample(over, sinceHit, fallback);
        }
    }

    /** Lightning joins its own poses. Only its first lift waits for the arms to get there. */
    Map<String, Vec3> palms(
            HandRig rig,
            Frame frame,
            double tick,
            boolean restart,
            int blend,
            boolean lightning,
            @Nullable Vector3f left,
            @Nullable Vector3f right) {
        boolean changed = previous != frame.body || restart;
        double widest = 0;
        for (Bone bone : rig.bones.values()) {
            String name = bone.name();
            Joint joint = joints.computeIfAbsent(name, ignored -> new Joint());
            Motion base = frame.body.motion(name);
            Motion over = frame.hit == null ? Motion.STILL : frame.hit.motion(name);
            Vector3d angle =
                    frame.read(base.rotation(), over.rotation(), 0).add(new Vector3d(bone.rest()));
            joint.rotation =
                    new Quaterniond()
                            .rotationZYX(
                                    Math.toRadians(angle.z),
                                    Math.toRadians(-angle.y),
                                    Math.toRadians(-angle.x));
            joint.position = frame.read(base.position(), over.position(), 0);
            joint.scale = frame.read(base.scale(), over.scale(), 1);
            if (changed && !lightning) {
                widest = Math.max(widest, joint.turn.gap(tick, joint.rotation));
            }
        }
        double duration = lightning ? blend : Glide.duration(widest);
        Map<String, Vec3> result = new HashMap<>();
        for (Bone bone : rig.bones.values()) {
            String name = bone.name();
            Joint joint = joints.get(name);
            Motion before = flinch == null ? Motion.STILL : flinch.motion(name);
            Motion after = frame.hit == null ? Motion.STILL : frame.hit.motion(name);
            boolean join = changed && (!lightning || blend > 0);
            boolean hit = flinch != frame.hit;
            if (join || hit && (before.rotation().length + after.rotation().length > 0)) {
                joint.turn.join(tick, joint.rotation, duration);
            }
            if (join || hit && (before.position().length + after.position().length > 0)) {
                joint.place.join(tick, joint.position, duration);
            }
            if (join || hit && (before.scale().length + after.scale().length > 0)) {
                joint.size.join(tick, joint.scale, duration);
            }
            Vector3d move = joint.place.show(tick, joint.position);
            Vector3d scale = joint.size.show(tick, joint.scale);
            Quaterniond turn = joint.turn.show(tick, joint.rotation);
            Matrix4f matrix = joint.matrix;
            if (bone.parent().isEmpty()) {
                matrix.identity();
            } else {
                matrix.set(joints.get(bone.parent()).matrix);
            }
            Vector3f pivot = bone.pivot();
            if (name.startsWith("aim_")) {
                Vector3f target = name.equals("aim_right") ? right : left;
                if (target != null && move.y > 0) {
                    Vector3f from = matrix.transformPosition(new Vector3f(pivot));
                    Vector3f angles =
                            ArmAim.turn(
                                    matrix,
                                    rig.marks.get(name),
                                    new Vector3f(target).sub(from),
                                    (float) Math.min(1, move.y));
                    matrix.translate(pivot)
                            .rotateZYX(angles.z, angles.y, angles.x)
                            .translate(-pivot.x, -pivot.y, -pivot.z);
                }
            } else {
                matrix.translate((float) -move.x, (float) move.y, (float) move.z)
                        .translate(pivot)
                        .rotate(new Quaternionf(turn))
                        .scale((float) scale.x, (float) scale.y, (float) scale.z)
                        .translate(-pivot.x, -pivot.y, -pivot.z);
            }
            if (name.endsWith("_skin")) {
                String hand = bone.parent();
                Vector3f palm = matrix.transformPosition(new Vector3f(rig.marks.get(hand)));
                result.put(hand, new Vec3(palm.x, palm.y, -palm.z).scale(1.0 / 16));
            }
        }
        previous = frame.body;
        flinch = frame.hit;
        return result;
    }
}
