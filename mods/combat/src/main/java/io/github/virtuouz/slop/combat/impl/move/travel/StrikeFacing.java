package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Track a foe through the wind-up without moving the camera. */
final class StrikeFacing {
    private StrikeFacing() {}

    static boolean active(Run run) {
        return HammerStep.active(run)
                || HammerApproach.active(run)
                || ScytheStep.active(run)
                || WeaponRule.of(run).tracksTurns(run);
    }

    static @Nullable Crowd.Body target(Run run, LivingEntity body, Crowd crowd) {
        Vec3 face = StepWay.FORWARD.in(body.getYRot());
        boolean nearest = WeaponRule.of(run).tracksTurns(run);
        Crowd.Body best = null;
        double score = Double.POSITIVE_INFINITY;
        double range =
                switch (run.node()) {
                    case "scythe_ring", "scythe_large", "gate", "vault" -> 7;
                    case "stake_left", "stake_right" -> 3.9;
                    case "main", "main_slam", "sprint", "rising", "apex", "falling" -> 5;
                    default -> 3.65;
                };
        for (var other : crowd.bodies(body.getBoundingBox().inflate(range, 3, range))) {
            if (!other.foe()) continue;
            Vec3 delta = other.box().getCenter().subtract(body.position());
            double ahead = delta.dot(face), d = delta.horizontalDistance();
            if (d < .01 || ahead < d * .25 || d > range + other.box().getXsize() / 2 - .3) continue;
            double cost = nearest ? d : d + 2 * (d - ahead);
            if (cost < score) {
                best = other;
                score = cost;
            }
        }
        return best;
    }

    // The drawn edge is often off the centre line. Positive angles put the
    // target to the left of the root. The bearing is fixed throughout a sweep.
    private static double bearing(String hit) {
        return switch (hit) {
            case "stake_left" -> -33;
            case "stake_right" -> 33;
            case "push" -> -56;
            case "quake" -> -25;
            case "wheel_air" -> 4;
            case "left_orbit_a" -> -47;
            case "left_orbit_b" -> -68;
            case "right_orbit_a" -> 66;
            case "right_orbit_b" -> 67;
            case "butt" -> -26;
            case "plant" -> -10;
            case "air_a", "air_b" -> -26;
            case "guillotine" -> -11;
            case "rising_boot", "apex_boot", "falling_boot" -> -26;
            default -> 0;
        };
    }

    static Stand face(
            Run run, Stand before, Stand wanted, double from, double to, @Nullable Vec3 target) {
        var held = before.at(wanted.feet());
        if (target == null) return held;
        if (WeaponRule.of(run).tracksTurns(run)) {
            double limit = 0;
            for (var window : run.part().turn()) {
                double start = Math.max(from, run.time(window.first()));
                double stop = Math.min(to, run.time(window.end()));
                limit += Math.max(0, stop - start) * window.degrees();
            }
            if (limit == 0 || run.inFlight(from, to)) return held;
            Vec3 delta = target.subtract(wanted.feet());
            double yaw = Math.toDegrees(Math.atan2(-delta.x, delta.z));
            double steer = Mth.wrapDegrees(yaw - before.yaw());
            return new Stand(
                    wanted.feet(), before.yaw() + Math.clamp(steer, -limit, limit), before.pitch());
        }
        if (ScytheStep.active(run)
                && (run.node().startsWith("wide_") || run.node().startsWith("scythe_"))
                && (run.before() > 0
                        || from >= run.time(run.part().blows().getFirst().at().first())))
            return held;
        // Keep the slide on its entry heading even after passing the target.
        if (ScytheStep.active(run) && run.node().equals("sprint") && run.tick(from) >= 3)
            return held;
        if (run.node().equals("wheel") && run.tick(from) < 1.75) return held;
        for (var blow : run.part().blows()) {
            if (from >= run.time(blow.at().end())) continue;
            double dt = Math.min(to, run.time(blow.at().first())) - from;
            if (dt <= 0) return held;
            Vec3 v = target.subtract(wanted.feet());
            double yaw =
                    Math.toDegrees(Math.atan2(-v.x, v.z))
                            + bearing(blow.id()) * (run.ask().mirrored() ? -1 : 1);
            double delta = Mth.wrapDegrees(yaw - before.yaw());
            // Share the turn across the wind-up. Finish before the first live sample.
            if (HammerStep.active(run) || run.node().equals("ram")) {
                double left = run.time(blow.at().first()) - from;
                delta *= Math.min(1, 2 * dt / left);
            }
            double turn = Math.clamp(delta, -28 * dt, 28 * dt);
            return new Stand(wanted.feet(), before.yaw() + turn, before.pitch());
        }
        return held;
    }
}
