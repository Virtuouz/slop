package io.github.virtuouz.slop.bosses.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The same turn towards a target for the drawn forearm and its hitbox. */
public final class ArmAim {
    private static final float FARTHEST = 55 * Mth.DEG_TO_RAD;

    private ArmAim() {}

    /**
     * The angles, about x, y and z, that a bone has to be given.
     *
     * @param carried what moves the bone's parent
     * @param made where the animation points, in the model
     * @param wanted where to point, in the model
     */
    public static Vector3f turn(Matrix4f carried, Vector3f made, Vector3f wanted, float share) {
        Quaternionf whole = new Quaternionf().rotationTo(made, wanted);
        float angle = whole.angle();
        float part = angle > FARTHEST ? share * FARTHEST / angle : share;
        Quaternionf turn = new Quaternionf().slerp(whole, part);
        Quaternionf parent = carried.getUnnormalizedRotation(new Quaternionf());
        Quaternionf own = new Quaternionf(parent).conjugate().mul(turn).mul(parent);
        // The order in which GeckoLib turns a bone. JOML 1.10.5 gets it wrong from a quaternion.
        return new Matrix3f().set(own).getEulerAnglesZYX(new Vector3f());
    }

    /** A place in the world, in the model's pixels. */
    public static Vector3f place(Boss boss, Vec3 at, float drawScale, float partialTick) {
        float yaw = Mth.rotLerp(partialTick, boss.yBodyRotO, boss.yBodyRot);
        return at.subtract(boss.getPosition(partialTick))
                .toVector3f()
                .rotateY((yaw - 180) * Mth.DEG_TO_RAD)
                .mul(16 / (drawScale * boss.getScale()));
    }
}
