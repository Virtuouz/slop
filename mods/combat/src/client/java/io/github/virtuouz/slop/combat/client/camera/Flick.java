package io.github.virtuouz.slop.combat.client.camera;

import java.util.ArrayDeque;

/** Net mouse turn in the last half second. Back and forth motion cancels out. */
final class Flick {
    private record Sample(long time, double yaw, double pitch) {}

    private final ArrayDeque<Sample> recent = new ArrayDeque<>();
    private double yaw;
    private double pitch;

    double turn(long now, double dx, double dy) {
        while (!recent.isEmpty() && now - recent.getFirst().time > 500) {
            Sample old = recent.removeFirst();
            yaw -= old.yaw;
            pitch -= old.pitch;
        }
        recent.addLast(new Sample(now, dx, dy));
        yaw += dx;
        pitch += dy;
        return Math.hypot(yaw, pitch);
    }
}
