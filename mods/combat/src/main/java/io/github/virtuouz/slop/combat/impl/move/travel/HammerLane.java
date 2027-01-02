package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.Steps;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Guide a closing mob back in front of the spinning drum. Physical collision always wins. */
final class HammerLane {
    // The near rim used by PlayerStrikes when carrying a lap into the next pass.
    static final double RIM = 2.08;
    private int lastTick = -1;

    static boolean movable(Entity body) {
        return body instanceof Mob mob && mob.isPushable() && !Harm.isBoss(mob);
    }

    boolean turning(Player body, Run run, Stand stand, double time) {
        if (!run.node().equals("special") || !run.part().clip().toString().equals("sketch:special"))
            return false;
        double tick = run.tick(time);
        var blows = run.part().blows();
        if (blows.isEmpty()
                || tick < blows.getFirst().at().first()
                || tick >= blows.getLast().at().first()) return false;
        if (!body.level().isClientSide && lastTick != body.tickCount) {
            lastTick = body.tickCount;
            Vec3 front = Vec3.directionFromRotation(0, (float) stand.yaw());
            var lane = body.getBoundingBox().expandTowards(front.scale(RIM)).inflate(.5, 0, .5);
            for (var mob : body.level().getEntities(body, lane, HammerLane::movable)) {
                if (!Steps.inTheWay(body, mob) || !Steps.foe(body, mob)) continue;
                var offset = mob.position().subtract(body.position()).multiply(1, 0, 1);
                double gap = offset.dot(front);
                if (gap <= 0 || gap >= RIM || offset.subtract(front.scale(gap)).lengthSqr() > .81)
                    continue;
                var motion = mob.getDeltaMovement();
                double push = guide(gap, motion.dot(front));
                if (push > 0) {
                    mob.setDeltaMovement(motion.add(front.scale(push)));
                    mob.hasImpulse = true;
                }
            }
        }
        return true;
    }

    // Set a floor on closing velocity, never stack kicks or add to a hit already carrying them.
    static double guide(double gap, double speed) {
        return Math.max(0, Math.min(.22, (RIM - gap) * .32) - speed);
    }
}
