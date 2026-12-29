package io.github.virtuouz.slop.bosses.client.move;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/** How one bone is turned, moved and sized against its parent. */
final class Joint {
    final Quaternionf turn = new Quaternionf();
    // As GeckoLib keeps it: x counts the other way than in the model.
    final Vector3f place = new Vector3f();
    final Vector3f size = new Vector3f(1);

    void turn(float x, float y, float z) {
        turn.rotationZYX(z, y, x);
    }

    static Joint of(GeoBone bone) {
        Joint joint = new Joint();
        joint.turn(bone.getRotX(), bone.getRotY(), bone.getRotZ());
        joint.place.set(bone.getPosX(), bone.getPosY(), bone.getPosZ());
        joint.size.set(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ());
        return joint;
    }

    Joint toward(Joint to, float part) {
        Joint joint = new Joint();
        joint.turn.set(turn).slerp(to.turn, part);
        joint.place.set(place).lerp(to.place, part);
        joint.size.set(size).lerp(to.size, part);
        return joint;
    }

    void put(GeoBone bone) {
        turn(bone, turn);
        bone.updatePosition(place.x, place.y, place.z);
        bone.updateScale(size.x, size.y, size.z);
    }

    /** The order in which GeckoLib turns a bone. JOML 1.10.5 gets it wrong from a quaternion. */
    static void turn(GeoBone bone, Quaternionf turn) {
        Vector3f angles = new Matrix3f().set(turn).getEulerAnglesZYX(new Vector3f());
        bone.updateRotation(angles.x, angles.y, angles.z);
    }

    /** What it does to a point of the model, with what its parent does before it. */
    Matrix4f under(Matrix4f parent, GeoBone bone) {
        return new Matrix4f(parent)
                .translate(-place.x, place.y, place.z)
                .translate(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ())
                .rotate(turn)
                .scale(size.x, size.y, size.z)
                .translate(-bone.getPivotX(), -bone.getPivotY(), -bone.getPivotZ());
    }
}
