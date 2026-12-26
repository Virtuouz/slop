package io.github.virtuouz.slop.bosses.client.render;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * The pose of one boss, bent from each animation into the next ({@link Glide}). A model asks for it
 * with a bone {@link #MARK}. It suits a large, slow body, of which GeckoLib's short, even blending
 * shows every start and stop.
 */
final class SmoothJoins {
    static final String MARK = "smooth_joins";

    /** The shortest and longest way into an animation, in ticks, and how much an angle adds. */
    private static final double SHORTEST = 6;

    private static final double LONGEST = 24;
    private static final double TICKS_PER_RADIAN = 11;

    /** Her rings are heavy. */
    private static final double RING_TICKS = 60;

    /** Which bones take part in a join, and with which of their channels. */
    interface Joining {
        boolean turns(String bone);

        boolean moves(String bone);

        boolean scales(String bone);
    }

    private static final class Joint {
        final Glide<Quaterniond> turn = Glide.turning();
        final Glide<Vector3d> place = Glide.moving();
        final Glide<Vector3d> size = Glide.moving();
    }

    private final Map<String, Joint> joints = new HashMap<>();

    /**
     * Bends the pose that the bones have now.
     *
     * @param joining what another animation has begun to move with this frame
     */
    void apply(Collection<GeoBone> bones, double tick, Joining joining) {
        // The whole body arrives together, or an arm would come apart into its joints.
        double widest = 0;
        for (GeoBone bone : bones) {
            String name = bone.getName();
            if (bends(name) && !isRing(name) && joining.turns(name)) {
                widest = Math.max(widest, joint(name).turn.gap(tick, turn(bone)));
            }
        }
        double ticks = Math.clamp(widest * TICKS_PER_RADIAN, SHORTEST, LONGEST);
        for (GeoBone bone : bones) {
            if (bends(bone.getName())) {
                bend(bone, tick, isRing(bone.getName()) ? RING_TICKS : ticks, joining);
            }
            // Or GeckoLib would take what is set here for part of the next frame's animation.
            bone.resetStateChanges();
        }
    }

    private void bend(GeoBone bone, double tick, double ticks, Joining joining) {
        String name = bone.getName();
        Joint joint = joint(name);
        // What an aim turns by is reckoned anew each frame. Only how much of it is told.
        if (!name.startsWith("aim_")) {
            Quaterniond made = turn(bone);
            if (joining.turns(name)) {
                joint.turn.join(tick, made, ticks);
            }
            Quaterniond shown = joint.turn.show(tick, made);
            if (shown != made) {
                Vector3d angles = angles(shown);
                bone.updateRotation((float) angles.x, (float) angles.y, (float) angles.z);
            }
        }
        Vector3d place = new Vector3d(bone.getPosX(), bone.getPosY(), bone.getPosZ());
        if (joining.moves(name)) {
            joint.place.join(tick, place, ticks);
        }
        Vector3d placed = joint.place.show(tick, place);
        if (placed != place) {
            bone.updatePosition((float) placed.x, (float) placed.y, (float) placed.z);
        }
        Vector3d size = new Vector3d(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ());
        if (joining.scales(name)) {
            joint.size.join(tick, size, ticks);
        }
        Vector3d sized = joint.size.show(tick, size);
        if (sized != size) {
            // Going on as it was, a bone that shrinks would turn inside out.
            bone.updateScale(
                    (float) Math.max(0, sized.x),
                    (float) Math.max(0, sized.y),
                    (float) Math.max(0, sized.z));
        }
    }

    private Joint joint(String name) {
        return joints.computeIfAbsent(name, key -> new Joint());
    }

    private static Quaterniond turn(GeoBone bone) {
        return new Quaterniond().rotationZYX(bone.getRotZ(), bone.getRotY(), bone.getRotX());
    }

    /** The angles that turn a bone so. JOML 1.10.5 gets them wrong from a quaternion. */
    static Vector3d angles(Quaterniond turn) {
        return new Matrix3d().set(turn).getEulerAnglesZYX(new Vector3d());
    }

    /** Sparks and flashes are over at once. */
    private static boolean bends(String bone) {
        return !bone.startsWith("spark_") && !bone.startsWith("glow_") && !bone.startsWith("mote");
    }

    private static boolean isRing(String bone) {
        return bone.startsWith("ring") && bone.length() > 4 && Character.isDigit(bone.charAt(4));
    }
}
