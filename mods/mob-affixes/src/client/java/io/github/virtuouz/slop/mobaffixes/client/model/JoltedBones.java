package io.github.virtuouz.slop.mobaffixes.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.mobaffixes.mob.Jolt;
import io.github.virtuouz.slop.mobaffixes.mob.LookMotion;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.AnimationPoint;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.util.RenderUtil;

/**
 * Adds a reaction to a hit to the pose that a mob has. Of each bone that takes part it adds how far
 * the animation has moved it from the animation's first frame.
 */
final class JoltedBones {
    private record Track(String bone, Axes turn, Axes shift, Axes scale) {}

    /** Three rows of keyframes, and where they begin. Empty for what isn't animated. */
    private static final class Axes {
        private final List<List<Keyframe<MathValue>>> rows;
        private final double[] first;
        private final boolean turn;

        Axes(KeyframeStack<Keyframe<MathValue>> frames, boolean turn) {
            this.turn = turn;
            rows =
                    frames.xKeyframes().isEmpty()
                            ? List.of()
                            : List.of(
                                    frames.xKeyframes(), frames.yKeyframes(), frames.zKeyframes());
            first = new double[rows.size()];
            for (int axis = 0; axis < first.length; axis++) {
                first[axis] = at(axis, 0);
            }
        }

        boolean isEmpty() {
            return rows.isEmpty();
        }

        float moved(int axis, double tick) {
            return (float) (at(axis, tick) - first[axis]);
        }

        /** How much larger than at first. */
        float grown(int axis, double tick, float share) {
            double before = first[axis];
            return before == 0 ? 1 : (float) (1 + (at(axis, tick) / before - 1) * share);
        }

        private double at(int axis, double tick) {
            List<Keyframe<MathValue>> row = rows.get(axis);
            int index = 0;
            double into = tick;
            while (index < row.size() - 1 && into >= row.get(index).length()) {
                into -= row.get(index++).length();
            }
            Keyframe<MathValue> found = row.get(index);
            return EasingType.lerpWithOverride(
                    new AnimationPoint(
                            found,
                            into,
                            found.length(),
                            value(found.startValue(), axis),
                            value(found.endValue(), axis)),
                    null);
        }

        /** GeckoLib has turned plain numbers into its own angles, but not formulas. */
        private double value(MathValue value, int axis) {
            double plain = value.get();
            if (!turn || value instanceof Constant) {
                return plain;
            }
            return Math.toRadians(axis == 2 ? plain : -plain);
        }
    }

    private static final float PIXELS = 16;

    private final List<Track> tracks = new ArrayList<>();
    private final List<String> planted;

    JoltedBones(Animation hurt, Collection<GeoBone> bones, LookMotion motion) {
        planted = List.copyOf(motion.planted());
        Map<String, String> parents = new HashMap<>();
        for (GeoBone bone : bones) {
            GeoBone parent = bone.getParent();
            parents.put(bone.getName(), parent == null ? "" : parent.getName());
        }
        Set<String> moved = Jolt.moved(parents, motion.steady(), motion.planted());
        for (BoneAnimation bone : hurt.boneAnimations()) {
            if (moved.contains(bone.boneName())) {
                tracks.add(
                        new Track(
                                bone.boneName(),
                                new Axes(bone.rotationKeyFrames(), true),
                                new Axes(bone.positionKeyFrames(), false),
                                new Axes(bone.scaleKeyFrames(), false)));
            }
        }
    }

    void add(Function<String, GeoBone> bones, double tick, float share) {
        List<Matrix4f> places = new ArrayList<>();
        for (String name : planted) {
            GeoBone bone = bones.apply(name);
            places.add(bone == null ? null : place(bone));
        }
        move(bones, tick, share);
        for (int i = 0; i < places.size(); i++) {
            if (places.get(i) != null) {
                GeoBone bone = bones.apply(planted.get(i));
                putBack(bone, places.get(i));
                bone.resetStateChanges();
            }
        }
    }

    /** Where a bone is in the model. */
    private static Matrix4f place(@Nullable GeoBone bone) {
        PoseStack stack = new PoseStack();
        List<GeoBone> chain = new ArrayList<>();
        for (GeoBone up = bone; up != null; up = up.getParent()) {
            chain.addFirst(up);
        }
        chain.forEach(up -> RenderUtil.prepMatrixForBone(stack, up));
        return stack.last().pose();
    }

    /** Turns and shifts a bone so that it is there again, whatever has become of its parents. */
    private static void putBack(GeoBone bone, Matrix4f place) {
        Matrix4f own = place(bone.getParent()).invert().mul(place);
        Vector3f turn = own.getEulerAnglesZYX(new Vector3f());
        bone.setRotX(turn.x);
        bone.setRotY(turn.y);
        bone.setRotZ(turn.z);
        // Where its pivot comes to lie. GeckoLib mirrors x.
        Vector3f pivot =
                new Vector3f(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ()).div(PIXELS);
        Vector3f shift = own.transformPosition(pivot, new Vector3f()).sub(pivot).mul(PIXELS);
        bone.setPosX(-shift.x);
        bone.setPosY(shift.y);
        bone.setPosZ(shift.z);
    }

    private void move(Function<String, GeoBone> bones, double tick, float share) {
        for (Track track : tracks) {
            GeoBone bone = bones.apply(track.bone);
            if (bone == null) {
                continue;
            }
            if (!track.turn.isEmpty()) {
                bone.setRotX(bone.getRotX() + track.turn.moved(0, tick) * share);
                bone.setRotY(bone.getRotY() + track.turn.moved(1, tick) * share);
                bone.setRotZ(bone.getRotZ() + track.turn.moved(2, tick) * share);
            }
            if (!track.shift.isEmpty()) {
                bone.setPosX(bone.getPosX() + track.shift.moved(0, tick) * share);
                bone.setPosY(bone.getPosY() + track.shift.moved(1, tick) * share);
                bone.setPosZ(bone.getPosZ() + track.shift.moved(2, tick) * share);
            }
            if (!track.scale.isEmpty()) {
                bone.setScaleX(bone.getScaleX() * track.scale.grown(0, tick, share));
                bone.setScaleY(bone.getScaleY() * track.scale.grown(1, tick, share));
                bone.setScaleZ(bone.getScaleZ() * track.scale.grown(2, tick, share));
            }
            // Or GeckoLib takes it for animated, and what no animation sets would add up every
            // frame.
            bone.resetStateChanges();
        }
    }
}
