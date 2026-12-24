package io.github.virtuouz.slop.mobaffixes.body;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Where a mob has been, so that a long body can follow it: around corners, over steps and down
 * ledges. Nothing on it collides.
 */
final class Trail {
    private static final double SPACING = 0.25;
    // Further in a tick is a teleport, which the body doesn't stretch across.
    private static final double JUMP = 6;

    // Newest first.
    private final Deque<Vec3> points = new ArrayDeque<>();
    private final double length;

    Trail(double length) {
        this.length = length;
    }

    void follow(Mob mob) {
        Vec3 head = mob.position();
        Vec3 last = points.peekFirst();
        if (last == null || head.distanceToSqr(last) > JUMP * JUMP) {
            // Straight out behind it.
            points.clear();
            Vec3 back = Vec3.directionFromRotation(0, mob.yBodyRot).reverse();
            for (int i = 0; i <= Math.ceil(length); i++) {
                points.addLast(head.add(back.scale(i)));
            }
        } else if (head.distanceToSqr(last) >= SPACING * SPACING) {
            points.addFirst(head);
            trim();
        }
    }

    /** Drops what the body no longer reaches. */
    private void trim() {
        double along = 0;
        Vec3 last = null;
        int keep = 0;
        for (Vec3 point : points) {
            along += last == null ? 0 : point.distanceTo(last);
            last = point;
            keep++;
            if (along > length) {
                break;
            }
        }
        while (points.size() > keep) {
            points.removeLast();
        }
    }

    /** The point this far behind the head, measured along the way it came. */
    Vec3 behind(Vec3 head, double distance) {
        Vec3 from = head;
        double left = distance;
        for (Vec3 point : points) {
            double step = from.distanceTo(point);
            if (step >= left && step > 0) {
                return from.lerp(point, left / step);
            }
            left -= step;
            from = point;
        }
        return from;
    }
}
