package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.net.RushMessage;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class ShieldRush {
    private final ItemStack main, shield;
    private final Set<Integer> met = new HashSet<>();
    private Mob carried;
    private float yaw;
    private int remaining;
    private final int duration;
    private int step;
    private int elapsed;
    private final boolean sprint;

    ShieldRush(ServerPlayer player, boolean sprint) {
        this.sprint = sprint;
        duration =
                remaining =
                        sprint
                                ? KnightClock.delay("Charge", 0)
                                : ShieldRules.ramTicks(ShieldRules.tempo());
        main = player.getMainHandItem();
        shield = player.getOffhandItem();
        yaw = player.getYRot();
    }

    // Linear acceleration, integrated over each complete step. The sum is seven blocks.
    static double distance(int step, int duration) {
        return 7.0 / duration * (.55 + .9 * (step - .5) / duration);
    }

    static float steer(float yaw, float target) {
        return yaw + Mth.clamp(Mth.wrapDegrees(target - yaw), -3, 3);
    }

    private boolean floor(ServerPlayer player, Vec3 drive) {
        var box = player.getBoundingBox().move(drive);
        var feet =
                new net.minecraft.world.phys.AABB(
                        box.minX, box.minY - 3.01, box.minZ, box.maxX, box.minY, box.maxZ);
        return player.level().getBlockCollisions(player, feet).iterator().hasNext();
    }

    private void wall(ServerPlayer player) {
        if (carried != null) StaggerBars.expose(carried, player, false);
    }

    boolean tick(ServerPlayer player) {
        if (!ShieldAttack.allowed(player)
                || main != player.getMainHandItem()
                || shield != player.getOffhandItem()) return false;
        ++elapsed;
        var mobs = ShieldAttack.targets(player, 1.35, 135, yaw);
        if (!mobs.isEmpty() && elapsed < KnightClock.delay(sprint ? "Charge" : "Ram", 0)) {
            if (!sprint) ShieldSpace.tick(player, false);
            return true;
        }
        if (elapsed == KnightClock.delay(sprint ? "Charge" : "Ram", 0))
            KnightClock.mark(player, sprint ? "Charge" : "Ram");
        ++step;
        yaw = steer(yaw, player.getYRot());
        var drive =
                StepWay.FORWARD.in(yaw).scale(sprint ? 4.0 / duration : distance(step, duration));
        if (!floor(player, drive)) return false;
        mobs.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(player)));
        for (var mob : mobs) {
            if (!met.add(mob.getId())) continue;
            KnightClock.mark(player, sprint ? "Charge-target" : "Ram-target");
            if (StaggerBars.anchored(mob)) {
                StaggerBars.expose(mob, player, false);
                return false;
            }
            if (!sprint && carried == null) {
                carried = mob;
                StaggerBars.stumble(mob, player, remaining);
            } else {
                if (sprint) StaggerBars.trip(mob, player);
                var before = mob.position();
                var left = StepWay.LEFT.in(yaw);
                mob.move(
                        MoverType.SELF,
                        left.scale(
                                mob.position().subtract(player.position()).dot(left) > 0
                                        ? 1.3
                                        : -1.3));
                RushMessage.send(player, step, mob, before);
            }
        }
        if (carried != null) {
            if (!carried.isAlive()
                    || carried.level() != player.level()
                    || carried.distanceToSqr(player) > 9) return false;
            var delta =
                    player.position()
                            .add(
                                    drive.add(
                                            drive.normalize()
                                                    .scale(1.02 + carried.getBbWidth() / 2)))
                            .subtract(carried.position())
                            .multiply(1, 0, 1);
            carried.setDeltaMovement(0, carried.getDeltaMovement().y, 0);
            var before = carried.position();
            carried.move(MoverType.SELF, delta);
            RushMessage.send(player, step, carried, before);
            if (carried.horizontalCollision) {
                wall(player);
                return false;
            }
        }
        var from = player.position();
        player.move(MoverType.SELF, drive.add(0, -.01, 0));
        boolean blocked = player.horizontalCollision;
        RushMessage.send(player, step, player, from);
        if (!player.position().equals(from))
            player.connection.teleport(
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    player.getYRot(),
                    player.getXRot());
        if (blocked || remaining == 1) KnightClock.mark(player, sprint ? "Charge-end" : "Ram-end");
        if (blocked) wall(player);
        return !blocked && --remaining > 0;
    }
}
