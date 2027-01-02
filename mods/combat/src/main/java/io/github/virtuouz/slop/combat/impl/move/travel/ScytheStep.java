package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Run;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Place the drawn contact relative to the foe, before the edge goes live. */
final class ScytheStep {
    private double start = Double.NaN;
    private double retreat;
    @Nullable private Vec3 lane;

    static boolean active(Run run) {
        return run.dodge() == null
                && switch (run.plan().id().toString()) {
                    case "sketch:scythe", "sketch:scythe_harvest", "sketch:scythe_halo" -> true;
                    default -> false;
                };
    }

    private static double radius(String hit) {
        return switch (hit) {
            case "reap", "advance", "grass" -> 2.32;
            case "ground", "hook", "lift", "guillotine", "plant" -> 1.87;
            case "haul" -> 2.05;
            case "air_a", "air_b" -> .92;
            case "butt" -> 1.38;
            case "left_orbit_a", "left_orbit_b", "right_orbit_a", "right_orbit_b" -> 1.35;
            case "rising_boot", "apex_boot", "falling_boot" -> .79;
            default -> 1.03;
        };
    }

    Vec3 move(Run run, LivingEntity body, Crowd crowd, Vec3 drawn, double from, double to) {
        if (run.node().startsWith("wide_")) return drawn;
        if (start != run.start()) {
            start = run.start();
            retreat = 0;
            lane = null;
        }
        var mob = StrikeFacing.target(run, body, crowd);
        if (mob == null && lane == null) return drawn;
        double t = run.tick(from), dt = run.tick(to) - t;
        // Begin closing on the wind-up step, before the wheel leaves the ground.
        if (run.node().equals("wheel") && t < 1.75) return drawn;
        if (run.node().equals("sprint")) {
            // The drag runs beside the body. Reach its lane by the middle of the drag.
            if (lane == null)
                lane = mob.box().getCenter().subtract(body.position()).multiply(1, 0, 1);
            if (t >= 11) return drawn;
            Vec3 along = lane.normalize();
            Vec3 across = new Vec3(along.z, 0, -along.x).scale(run.ask().mirrored() ? -1 : 1);
            double distance = lane.length();
            double progress = Math.min(dt, Math.max(0, 9 - t)) / 9;
            return along.scale((distance + .34) * progress)
                    .add(across.scale(1.55 * progress))
                    .add(0, drawn.y, 0);
        }
        Vec3 diff = mob.box().getCenter().subtract(body.position()).multiply(1, 0, 1);
        double distance = diff.length();
        Vec3 toward = diff.normalize();
        if (run.node().startsWith("scythe_")) {
            // Ring needs to be inside the first arc before the high passes begin.
            if (run.node().equals("scythe_ring") && t < 6) {
                double gap = distance - mob.box().getXsize() / 2 - 1.15;
                return toward.scale(
                                Math.min(.48 * dt, Math.max(0, gap) * Math.min(1, dt / (6 - t))))
                        .add(0, drawn.y, 0);
            }
            return drawn;
        }
        for (var blow : run.part().blows()) {
            if (t >= blow.at().end()) continue;
            String hit = blow.id();
            double remaining = blow.at().first() - t;
            double desired = radius(hit) + Math.max(0, mob.box().getXsize() / 2 - .3);
            boolean orbit = hit.contains("_orbit");
            if (remaining <= 0) {
                if (orbit || hit.endsWith("_boot") || hit.endsWith("_rise"))
                    return new Vec3(0, drawn.y, 0);
                return drawn.subtract(
                        toward.scale(
                                Math.max(0, drawn.dot(toward) - Math.max(0, distance - desired))));
            }
            // Spend the first four ticks entering the circle. Once there, match
            // its moving centre before turning around it on the remaining steps.
            double radial = orbit ? Math.max(0, remaining - 3) : remaining;
            double fraction = radial > 0 ? Math.min(1, dt / radial) : 1;
            double step =
                    Math.min(
                            (distance - desired) * fraction,
                            (hit.endsWith("_boot") ? .72 : .46) * dt);
            if (step < 0) {
                boolean free =
                        switch (run.node()) {
                            case "reap" -> t >= 6.5 && t < 8 || t >= 11 && t < 12;
                            case "wheel" -> t >= 4.25 && t < 12.25 || t >= 15.5 && t < 17.5;
                            case "plant" -> t < 2.75 || t >= 8.75 && t < 10.75;
                            default -> true;
                        };
                step = free ? Math.max(step, Math.max(retreat - .5, -.21 * dt)) : 0;
                retreat -= step;
            }
            Vec3 result = toward.scale(step);
            if (orbit) {
                double sign =
                        (run.node().equals("left") ? 1 : -1) * (run.ask().mirrored() ? -1 : 1);
                double turnTime = Math.max(0, Math.min(dt, remaining) - radial);
                double angle = sign * turnTime * (t < 7 ? .26 : .22);
                double r = distance - step;
                result =
                        result.add(toward.scale(r * (1 - Math.cos(angle))))
                                .add(new Vec3(toward.z, 0, -toward.x).scale(r * Math.sin(angle)));
            }
            return result.add(0, drawn.y, 0);
        }
        return drawn;
    }
}
