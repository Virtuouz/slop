package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.net.KnightCue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

final class ShieldWall {
    static final int HOLD = 80;
    final long until;
    private long burst;
    final Vec3 origin;
    float yaw;

    ShieldWall(ServerPlayer player) {
        until = player.server.getTickCount() + HOLD;
        origin = player.position();
        yaw = player.getYRot();
    }

    boolean tick(ServerPlayer player) {
        if (!ShieldRules.braced(player)
                || !player.isAlive()
                || player.server.getTickCount() >= until
                || player.distanceToSqr(origin) > 4) return false;
        yaw = ShieldRush.steer(yaw, player.getYRot());
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setDeltaMovement(Vec3.ZERO);
        if (player.distanceToSqr(origin) > .001)
            player.connection.teleport(origin.x, origin.y, origin.z, yaw, player.getXRot());
        return true;
    }

    boolean release(ServerPlayer player) {
        if (player.server.getTickCount() >= until
                || !player.isAlive()
                || !ShieldRules.equipped(player)) return false;
        KnightCue.play(player, "Stand-Behind-Me", HOLD);
        burst =
                player.server.getTickCount()
                        + (long)
                                Math.ceil(
                                        (KnightClock.at("Stand-Behind-Me", 5) - HOLD)
                                                / KnightClock.rate(ShieldRules.tempo()));
        return true;
    }

    boolean bursting(ServerPlayer player) {
        if (!player.isAlive() || !ShieldRules.equipped(player) || player.distanceToSqr(origin) > 4)
            return false;
        if (player.server.getTickCount() < burst) return true;
        KnightClock.mark(player, "Stand-Behind-Me");
        for (var mob : ShieldAttack.targets(player, 2.5, 130, yaw)) {
            if (!StaggerBars.anchored(mob))
                mob.move(MoverType.SELF, StepWay.FORWARD.in(yaw).scale(2));
        }
        return false;
    }
}
