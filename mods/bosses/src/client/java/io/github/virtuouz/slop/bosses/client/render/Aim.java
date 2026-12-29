package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Turns a boss's arms so that they point at the very place its fight means. An animation can only
 * point somewhere ahead. The model says where that is by a bone {@code aim_left_at}, seen from the
 * bone {@code aim_left}, which carries what is turned and has no other use. How high the animation
 * lifts that bone, in pixels, is how much of the turn is made: 0 is none, 1 is all of it.
 */
final class Aim {
    /** An arm turns no farther than this from how the animation holds it. */
    private static final float FARTHEST = 55 * Mth.DEG_TO_RAD;

    private Aim() {}

    static void apply(BossModel model, Boss boss, float drawScale, float partialTick) {
        apply(model, boss, true, drawScale, partialTick);
        apply(model, boss, false, drawScale, partialTick);
    }

    private static void apply(
            BossModel model, Boss boss, boolean right, float drawScale, float partialTick) {
        String name = right ? "aim_right" : "aim_left";
        GeoBone bone = model.getBone(name).orElse(null);
        GeoBone mark = model.getBone(name + "_at").orElse(null);
        if (bone == null || mark == null) {
            return;
        }
        float share = Mth.clamp(bone.getPosY(), 0, 1);
        bone.setPosY(0);
        Vector3f turn = new Vector3f();
        if (share > 0) {
            Matrix4f carried = carried(bone.getParent());
            Vector3f from = carried.transformPosition(pivot(bone));
            Vector3f made = pivot(mark).sub(pivot(bone));
            Vector3f wanted = place(boss, boss.aimSeen(right, partialTick), drawScale, partialTick);
            turn = turn(carried, made, wanted.sub(from), share);
        }
        bone.setRotX(turn.x);
        bone.setRotY(turn.y);
        bone.setRotZ(turn.z);
    }

    /**
     * The angles, about x, y and z, that a bone has to be given.
     *
     * @param carried what moves the bone's parent
     * @param made where the animation points, in the model
     * @param wanted where to point, in the model
     */
    static Vector3f turn(Matrix4f carried, Vector3f made, Vector3f wanted, float share) {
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
    private static Vector3f place(Boss boss, Vec3 at, float drawScale, float partialTick) {
        float yaw = Mth.rotLerp(partialTick, boss.yBodyRotO, boss.yBodyRot);
        return at.subtract(boss.getPosition(partialTick))
                .toVector3f()
                .rotateY((yaw - 180) * Mth.DEG_TO_RAD)
                .mul(16 / (drawScale * boss.getScale()));
    }

    private static Vector3f pivot(GeoBone bone) {
        return new Vector3f(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ());
    }

    static float height(GeoBone mark) {
        return carried(mark).transformPosition(pivot(mark)).y;
    }

    /** What a bone and those above it do to a point of the model, as GeckoLib draws them. */
    static Matrix4f carried(GeoBone bone) {
        return move(bone.getParent() == null ? new Matrix4f() : carried(bone.getParent()), bone);
    }

    /** Adds to what those above a bone do what it does itself. */
    static Matrix4f move(Matrix4f above, GeoBone bone) {
        return above.translate(-bone.getPosX(), bone.getPosY(), bone.getPosZ())
                .translate(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ())
                .rotateZ(bone.getRotZ())
                .rotateY(bone.getRotY())
                .rotateX(bone.getRotX())
                .scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ())
                .translate(-bone.getPivotX(), -bone.getPivotY(), -bone.getPivotZ());
    }
}
