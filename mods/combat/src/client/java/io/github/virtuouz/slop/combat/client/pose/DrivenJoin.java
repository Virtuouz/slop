package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.pose.DrivenBlend;
import io.github.virtuouz.slop.combat.impl.weapon.BodyPose;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Match joints in a common space even when the renderer switches root or death roll. */
public final class DrivenJoin {
    private static final WeakHashMap<LivingEntity, DrivenJoin> poses = new WeakHashMap<>();
    private DrivenBlend[] previous, last;
    private final io.github.virtuouz.slop.combat.impl.pose.Bend[] bends =
            new io.github.virtuouz.slop.combat.impl.pose.Bend[6];
    private final Vec3 origin;
    private double time, before;

    private DrivenJoin(LivingEntity e) {
        origin = e.position();
    }

    public static boolean releasing(LivingEntity body) {
        return poses.containsKey(body) && !BodyPose.driving(body);
    }

    public static boolean join(LivingEntity e, float partial, Matrix4f matrix, HumanoidModel<?> h) {
        boolean driven = BodyPose.driving(e) && e.isAlive();
        if (!driven && !poses.containsKey(e)) return false;
        var history = poses.computeIfAbsent(e, DrivenJoin::new);
        double tick = e.tickCount + (double) partial;
        float elapsed = (float) (tick - history.time);
        float duration = e.isAlive() ? 13 : 11;
        if (!driven && (elapsed >= duration || elapsed < 0)) {
            poses.remove(e);
            return false;
        }
        Vec3 offset =
                Minecraft.getInstance()
                        .gameRenderer
                        .getMainCamera()
                        .getPosition()
                        .subtract(history.origin);
        var root = new Matrix4f(matrix);
        root.setTranslation(root.getTranslation(new Vector3f()).add(offset.toVector3f()));
        var parts = new ModelPart[] {h.body, h.head, h.rightArm, h.leftArm, h.rightLeg, h.leftLeg};
        var sample = new DrivenBlend[parts.length];
        var inverse = new Matrix4f(root).invert();
        for (int i = 0; i < parts.length; i++) {
            var p = parts[i];
            var m =
                    new Matrix4f(root)
                            .translate(p.x / 16, p.y / 16, p.z / 16)
                            .rotateZYX(p.zRot, p.yRot, p.xRot);
            sample[i] =
                    new DrivenBlend(
                            m.getTranslation(new Vector3f()),
                            m.getUnnormalizedRotation(new Quaternionf()));
            if (driven) {
                history.bends[i] = Bending.of(p);
                continue;
            }
            float u = Math.clamp(elapsed / duration, 0, 1);
            Bending.set(p, history.bends[i].mix(Bending.of(p), u * u * (3 - 2 * u)));
            var joined =
                    history.last[i].release(
                            history.previous[i],
                            (float) (history.time - history.before),
                            sample[i],
                            elapsed,
                            duration);
            var at = inverse.transformPosition(new Vector3f(joined.at())).mul(16);
            p.setPos(at.x, at.y, at.z);
            var angle =
                    inverse.getUnnormalizedRotation(new Quaternionf())
                            .mul(joined.rotation())
                            .getEulerAnglesZYX(new Vector3f());
            p.setRotation(angle.x, angle.y, angle.z);
        }
        if (driven && (history.last == null || elapsed > 0)) {
            history.before = history.time;
            history.time = tick;
            history.previous = history.last == null ? sample : history.last;
            history.last = sample;
        }
        h.hat.copyFrom(h.head);
        return true;
    }
}
