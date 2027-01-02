package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import io.github.virtuouz.slop.combat.impl.weapon.lance.Carry;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import org.joml.*;

/** All points below are in the same camera-relative coordinate system as the item pass. */
public final class LancePose {
    private record Frame(Vector3f grip, Vector3f axis, Vector3f tip, int tick) {}

    private static final WeakHashMap<Player, Frame> frames = new WeakHashMap<>();

    private record Guard(Stance stance, int tick, boolean knocked) {}

    private static final WeakHashMap<Player, Guard> guards = new WeakHashMap<>();

    // Knockback can disable the grounded waiting pose halfway through a return.
    // Keep the same destination through that flight and the first landing step.
    static Stance guard(Player p, Stance rest) {
        if (!BuiltInRegistries.ITEM
                        .getKey(p.getMainHandItem().getItem())
                        .toString()
                        .equals("slop_weapons:lance")
                || p.isUsingItem()
                || p.isPassenger()
                || p.isSwimming()
                || p.isFallFlying()
                || p.isCrouching()
                || !p.isAlive()) {
            guards.remove(p);
            return rest;
        }
        if (rest != null) {
            guards.put(p, new Guard(rest, p.tickCount, false));
            return rest;
        }
        var last = guards.get(p);
        if (last == null) return null;
        int age = p.tickCount - last.tick();
        if (!last.knocked() && age <= 1 && p.hurtTime > 0) {
            last = new Guard(last.stance(), last.tick(), true);
            guards.put(p, last);
        }
        if (last.knocked() && age >= 0 && age <= 15) return last.stance();
        guards.remove(p);
        return null;
    }

    static void item(
            Player p,
            ItemStack stack,
            ItemDisplayContext context,
            HumanoidArm arm,
            PoseStack pose) {
        if (!BuiltInRegistries.ITEM
                .getKey(p.getMainHandItem().getItem())
                .toString()
                .equals("slop_weapons:lance")) return;
        boolean left = arm == HumanoidArm.LEFT;
        Matrix4f m = pose.last().pose();
        if (arm == p.getMainArm()) {
            ItemGrip shape = ItemGrip.of(p, stack, context, left);
            Vector3f grip = m.transformPosition(new Vector3f(shape.grip()));
            Vector3f blade = m.transformDirection(new Vector3f(shape.blade()));
            frames.put(
                    p,
                    new Frame(
                            grip,
                            new Vector3f(blade).normalize(),
                            new Vector3f(grip).fma(shape.length(), blade),
                            p.tickCount));
        } else if (stack.is(Items.SHIELD) && !p.isUsingItem()) {
            Frame frame = frames.get(p);
            if (frame == null || frame.tick != p.tickCount) return;
            Vector3f normal = frame.axis;
            Vector3f right = new Vector3f(0, 1, 0).cross(normal);
            if (right.lengthSquared() < .001f) return;
            right.normalize();
            Vector3f up = new Vector3f(normal).cross(right);
            Vector3f centre = new Vector3f(frame.grip).fma(.25f, normal).fma(-.43f, up);
            Matrix4f display = ItemGrip.of(p, stack, context, left).display();
            float scale = m.getScale(new Vector3f()).x;
            Matrix4f wanted =
                    new Matrix4f()
                            .translation(centre)
                            .rotate(
                                    new Quaternionf()
                                            .setFromNormalized(new Matrix3f(right, up, normal)))
                            .scale(scale)
                            .translate(.5f, .5f, .625f)
                            .mul(new Matrix4f(display).invert());
            pose.mulPose(m.invert(new Matrix4f()).mul(wanted));
        }
    }

    private record Pickup(
            int slot,
            double start,
            net.minecraft.world.phys.Vec3 from,
            Quaternionf facing,
            float left,
            float right,
            float arms) {}

    private static final WeakHashMap<LivingEntity, Pickup> pickups = new WeakHashMap<>();

    public static boolean seat(
            LivingEntity body,
            PoseStack pose,
            float partial,
            net.minecraft.client.model.HumanoidModel<?> h) {
        int seat = Carry.seat(body);
        if (seat < 0) {
            pickups.remove(body);
            return false;
        }
        if (!(body.level().getEntity(seat / 4) instanceof Player p)) return false;
        Frame f = frames.get(p);
        if (f == null || p.tickCount - f.tick > 1) return false;
        Matrix4f m = pose.last().pose();
        var camera =
                net.minecraft.client.Minecraft.getInstance()
                        .gameRenderer
                        .getMainCamera()
                        .getPosition();
        double now = body.tickCount + (double) partial;
        Pickup entry = pickups.get(body);
        if (entry == null || entry.slot != seat || now - entry.start < 0) {
            entry =
                    new Pickup(
                            seat,
                            now,
                            body.getPosition(partial),
                            m.getUnnormalizedRotation(new Quaternionf()),
                            h.leftLeg.xRot,
                            h.rightLeg.xRot,
                            h.leftArm.xRot);
            pickups.put(body, entry);
        }
        float t = (float) java.lang.Math.clamp((now - entry.start) / 4, 0, 1);
        float w = t * t * (3 - 2 * t);
        int slot = seat % 4;
        Vector3f lane = new Vector3f(f.axis.x, 0, f.axis.z).normalize();
        var base = entry.from.subtract(camera).toVector3f();
        float floor = (float) (body.getY() - camera.y);
        var target = new Vector3f(f.tip).fma(.10f + .425f * slot, lane);
        target.y = floor;
        base.lerp(target, w);
        // Keep the soles on the support plane even during the first folding stride.
        float left = net.minecraft.util.Mth.lerp(w, entry.left, -.39f);
        float right = net.minecraft.util.Mth.lerp(w, entry.right, -.31f);
        float low = java.lang.Math.max(drop(left), drop(right));
        base.y = floor + .012f + low;
        float angle = -w * (1.0f - .024f * slot);
        var q =
                new Quaternionf(entry.facing)
                        .slerp(
                                new Quaternionf()
                                        .rotationY((float) java.lang.Math.atan2(lane.x, lane.z))
                                        .rotateZ((float) java.lang.Math.PI),
                                w);
        pose.mulPose(
                m.invert(new Matrix4f())
                        .mul(
                                new Matrix4f()
                                        .translation(base)
                                        .rotate(q)
                                        .rotateX(-angle)
                                        .translate(0, -.75f, 0)));
        h.body.resetPose();
        h.head.setRotation(.24f * w, 0, 0);
        h.hat.copyFrom(h.head);
        h.leftLeg.setRotation(left + angle, 0, 0);
        h.rightLeg.setRotation(right + angle, 0, 0);
        for (var arm : java.util.List.of(h.leftArm, h.rightArm))
            arm.setRotation(net.minecraft.util.Mth.lerp(w, entry.arms, angle - .18f), 0, 0);
        for (var part : java.util.List.of(h.leftLeg, h.rightLeg, h.leftArm, h.rightArm, h.body))
            Bending.set(part, io.github.virtuouz.slop.combat.impl.pose.Bend.NONE);
        return true;
    }

    private static float drop(float angle) {
        return (float)
                (.75 * java.lang.Math.cos(angle)
                        + .125 * java.lang.Math.abs(java.lang.Math.sin(angle)));
    }
}
