package io.github.virtuouz.slop.combat.impl.weapon.spear;

import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.travel.Crowd;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared by prediction and server movement. Latch the withdrawal once per lunge. */
public final class SpearStep {
    private double start = Double.NaN;
    private double retreat;

    static double gap(AABB a, AABB b) {
        return Math.hypot(
                Math.max(0, Math.max(b.minX - a.maxX, a.minX - b.maxX)),
                Math.max(0, Math.max(b.minZ - a.maxZ, a.minZ - b.maxZ)));
    }

    static double withdrawal(double distance) {
        return distance < 1.4 ? Math.min(1.6, 1.6 - distance) : 0;
    }

    static double atPress(ServerPlayer player) {
        Vec3 forward = player.getLookAngle().multiply(1, 0, 1).normalize();
        var own = player.getBoundingBox();
        return Crowd.of(player)
                .spacing(own.expandTowards(forward.scale(2)).inflate(.15, 0, .15))
                .stream()
                .filter(box -> box.getCenter().subtract(player.position()).dot(forward) > 0)
                .mapToDouble(box -> withdrawal(gap(own, box)))
                .max()
                .orElse(0);
    }

    static double ease(double tick) {
        double u = Math.clamp(tick / 6, 0, 1);
        return u * u * (3 - 2 * u);
    }

    static Vec3 limit(AABB own, AABB other, Vec3 step) {
        double initial = gap(own, other);
        double end = gap(own.move(step), other);
        if (end >= 1.6 || end >= initial) return step;
        double low = 0, high = 1;
        if (initial > 1.6) {
            for (int i = 0; i < 22; i++) {
                double mid = (low + high) / 2;
                if (gap(own.move(step.scale(mid)), other) >= 1.6) low = mid;
                else high = mid;
            }
        }
        return step.multiply(low, 1, low);
    }

    public Vec3 move(
            Run run,
            LivingEntity body,
            Crowd crowd,
            Stand before,
            Vec3 step,
            double from,
            double to) {
        double yaw = Math.toRadians(before.yaw());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        var own = body.getBoundingBox();
        var ahead = crowd.spacing(own.expandTowards(forward.scale(4)).inflate(.15, 0, .15));
        if (start != run.start()) {
            start = run.start();
            retreat = 0;
            if (run.node().equals("follow_4")) {
                // A buffered press can precede the first slice by several ticks.
                if (body instanceof ServerPlayer player && WeaponRule.of(run) instanceof Spear rule)
                    retreat = rule.pullback(player, run);
                for (var box : ahead) {
                    if (box.getCenter().subtract(body.position()).dot(forward) > 0)
                        retreat = Math.max(retreat, withdrawal(gap(own, box)));
                }
            }
        }
        if (retreat > 0) {
            double amount = retreat * (ease(run.tick(to)) - ease(run.tick(from)));
            return forward.scale(-amount).add(0, step.y, 0);
        }
        if (step.dot(forward) > 0) {
            for (var box : ahead) step = limit(own, box, step);
        }
        return step;
    }
}
