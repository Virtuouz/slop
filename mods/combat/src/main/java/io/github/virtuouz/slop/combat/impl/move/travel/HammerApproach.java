package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Run;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Use the lateral step of the drawing and close to its swept head before contact. */
public final class HammerApproach {
    private double start = Double.NaN;
    private double retreat, finish;
    private int target = -1;
    private double sample, distance, advance;
    private double closing;
    private Vec3 crossing = Vec3.ZERO;

    public static boolean active(Run run) {
        return run.plan().id().toString().equals("sketch:cut") && radius(run.node()) > 0;
    }

    // Distance to the drum in the drawn strike, before allowing for the victim's width.
    static double radius(String node) {
        return switch (node) {
            case "ram" -> 1.95;
            case "stake_left", "stake_right" -> 2.32;
            case "push" -> 1.28;
            case "quake" -> 1.12;
            case "gate" -> 1.83;
            case "wheel_air" -> 1.62;
            case "vault" -> 2.12;
            default -> 0;
        };
    }

    Vec3 move(Run run, LivingEntity body, Crowd crowd, Vec3 drawn, double from, double to) {
        var hit = run.part().blows().getFirst();
        double left = run.time(hit.at().first()) - from;
        if (from >= run.time(hit.at().end())) return drawn;
        var mob = StrikeFacing.target(run, body, crowd);
        if (mob == null) return drawn;
        Vec3 delta = mob.box().getCenter().subtract(body.position()).multiply(1, 0, 1);
        double gap = delta.length();
        if (start != run.start() || target != mob.id()) {
            if (start != run.start()) retreat = finish = 0;
            start = run.start();
            crossing = new Vec3(delta.z, 0, -delta.x).normalize();
            target = mob.id();
            closing = 0;
        } else if (from > sample && from - sample <= 1.1) {
            double pace = (distance - advance - gap) / (from - sample);
            closing = Math.clamp(.55 * pace + .45 * closing, 0, .15);
        }
        sample = from;
        distance = gap;
        double dt = to - from;
        Vec3 axis = delta.normalize();
        double until = run.time(hit.contact().orElseThrow()) - from;
        double goal = radius(run.node()) + Math.max(0, mob.box().getXsize() / 2 - .3);
        boolean stake = run.node().startsWith("stake_");
        boolean finalStep = stake && left <= 2;
        // Spend the last step on the remaining gap. Only draw closer for
        // distant targets, leaving the near-target crossing intact.
        if (finalStep && gap > goal) goal -= Math.min(.18, gap - goal);
        double step =
                (gap - goal - closing * Math.max(0, until)) * Math.min(1, dt / Math.max(dt, left));
        step = Math.clamp(step, Math.max(retreat - .5, -.2 * dt), .49 * dt);
        if (step < 0) retreat -= step;
        Vec3 side = drawn.subtract(axis.scale(drawn.dot(axis)));
        // Keep the stake on its original line when a closing target gets inside
        // the drum. Turning the lateral step with the head would orbit too close.
        if (stake && gap < goal && left > 0) {
            double sign = run.node().equals("stake_left") ? 1 : -1;
            side =
                    crossing.scale(
                                    sign
                                            * (run.ask().mirrored() ? -1 : 1)
                                            * Math.max(drawn.horizontalDistance(), .175 * dt))
                            .add(0, drawn.y, 0);
        }
        if (left <= 0) side = new Vec3(0, drawn.y, 0);
        if (finalStep && step > 0) {
            step = Math.min(step, .8 - finish);
            finish += step;
        }
        advance = step + side.dot(axis);
        return axis.scale(step).add(side);
    }
}
