package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.entity.ArmAim;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Turns a boss's arms so that they point at the very place its fight means. An animation can only
 * point somewhere ahead. The model says where that is by a bone {@code aim_left_at}, seen from the
 * bone {@code aim_left}, which carries what is turned and has no other use. How high the animation
 * lifts that bone, in pixels, is how much of the turn is made: 0 is none, 1 is all of it.
 */
final class Aim {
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
            Vector3f wanted =
                    ArmAim.place(boss, boss.aimSeen(right, partialTick), drawScale, partialTick);
            turn = ArmAim.turn(carried, made, wanted.sub(from), share);
        }
        bone.setRotX(turn.x);
        bone.setRotY(turn.y);
        bone.setRotZ(turn.z);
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
