package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.Arc;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.data.ShieldMove;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A server action attached to the current raise. Each advance step checks the path again. */
final class ShieldAttack {
    private final ItemStack sword;
    private final ItemStack shield;
    private final Set<Integer> paid = new HashSet<>();
    private final long start;
    private final float yaw;
    private int steps;

    static ShieldAttack trip(ServerPlayer player) {
        return new ShieldAttack(
                player, new ShieldMove(2.25, 120, 0, 20, 0), StepWay.NONE, "Set-and-Trip");
    }

    private final ShieldMove move;
    private final StepWay way;
    private final String clip;

    ShieldAttack(ServerPlayer player, ShieldMove move, StepWay way, String clip) {
        this.way = way;
        this.clip = clip;
        this.move = move;
        sword = player.getMainHandItem();
        shield = player.getOffhandItem();
        start = player.server.getTickCount();
        yaw = player.getYRot();
    }

    static boolean allowed(ServerPlayer player) {
        return ShieldRules.braced(player)
                && Swings.canFight(player)
                && !Rolls.busy(player)
                && PlayerMoves.free(player, 0)
                && !player.isPassenger()
                && !player.isFallFlying();
    }

    // The position acknowledgment temporarily clears onGround. Check the actual floor.
    static boolean supported(ServerPlayer player) {
        var feet = player.getBoundingBox().move(0, -.02, 0);
        return player.level().getBlockCollisions(player, feet).iterator().hasNext();
    }

    boolean step(ServerPlayer player) {
        if (!allowed(player)
                || player.getMainHandItem() != sword
                || player.getOffhandItem() != shield
                || way == StepWay.FORWARD && !player.onGround() && !supported(player)) return false;
        if (player.server.getTickCount() < start + KnightClock.delay(clip, steps)) return true;
        KnightClock.mark(player, clip);
        if (way != StepWay.FORWARD) {
            if (clip.equals("Set-and-Trip")) {
                for (var mob : targets(player, move.reach(), move.angle(), yaw))
                    StaggerBars.trip(mob, player);
            } else strike(player, way, move, yaw);
            return false;
        }
        Vec3 drive = StepWay.FORWARD.in(yaw).scale(move.travel() / 3);
        Vec3 from = player.position();
        var contacts = targets(player, move.reach(), move.angle(), yaw);
        player.move(MoverType.SELF, drive.add(0, -.01, 0));
        Vec3 moved = player.position().subtract(from);
        if (moved.dot(drive) < .01) return false;
        player.connection.teleport(
                player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        io.github.virtuouz.slop.combat.impl.net.RushMessage.advance(player, from);
        ++steps;
        for (var mob : targets(player, move.reach(), move.angle(), yaw)) {
            if (!contacts.contains(mob)) contacts.add(mob);
        }
        for (var mob : contacts) {
            if (paid.add(mob.getId())) StaggerBars.expose(mob, player, true);
            if (!StaggerBars.anchored(mob)) {
                mob.move(MoverType.SELF, moved.multiply(1, 0, 1));
                if (steps == 3) mob.knockback(move.push(), -drive.x, -drive.z);
            }
        }
        return steps < 3;
    }

    static java.util.List<Mob> targets(ServerPlayer player, double reach, double angle, float yaw) {
        var shape = new Arc(reach, angle, 3);
        var eyes = player.getEyePosition();
        return player.level()
                .getEntitiesOfClass(
                        Mob.class,
                        player.getBoundingBox().inflate(reach),
                        mob ->
                                Targets.sweptUp(player, mob)
                                        && !mob.isInvulnerable()
                                        && shape.hits(
                                                eyes, yaw, player.getXRot(), mob.getBoundingBox())
                                        && Targets.visible(player, eyes, mob.getBoundingBox()));
    }

    static void strike(ServerPlayer player, StepWay way, ShieldMove move, float yaw) {
        player.swing(InteractionHand.OFF_HAND, true);
        boolean bash = way == StepWay.NONE;
        float aim = bash ? yaw : yaw + (way == StepWay.LEFT ? -45 : 45);
        Vec3 push = (bash ? StepWay.FORWARD : way).in(yaw);
        var victims = targets(player, move.reach(), move.angle(), aim);
        victims.sort(java.util.Comparator.comparingDouble(mob -> mob.distanceToSqr(player)));
        for (var mob : victims) {
            boolean opened = StaggerBars.expose(mob, player, true);
            if (!StaggerBars.anchored(mob)) {
                mob.knockback(move.push(), -push.x, -push.z);
                if (!bash && opened) Deflection.turnAway(mob, player);
            }
            if (bash) break;
        }
    }
}
