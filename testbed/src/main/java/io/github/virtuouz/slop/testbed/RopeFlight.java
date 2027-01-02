package io.github.virtuouz.slop.testbed;

import net.minecraft.world.phys.Vec3;

/** Slowed for inspection. Distance is from the releasing fist to the tip. */
record RopeFlight(double reach, double sag) {
    static RopeFlight at(double tick) {
        double out = Math.clamp(tick / 8, 0, 1);
        double back = Math.clamp((tick - 12) / 12, 0, 1);
        double fraction = out * (1 - back * back * (3 - 2 * back));
        return new RopeFlight(
                .5 + 7.5 * fraction, .12 * (1 - fraction) + .8 * Math.sin(Math.PI * back));
    }

    static Vec3 point(Vec3 start, Vec3 end, double sag, double t) {
        return start.lerp(end, t).add(0, -4 * sag * t * (1 - t), 0);
    }
}
