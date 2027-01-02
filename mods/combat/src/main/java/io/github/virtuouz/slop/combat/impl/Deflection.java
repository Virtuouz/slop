package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.StepWay;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.Vec3;

public final class Deflection {
    private Deflection() {}

    /** Vanilla reverses and slows a blocked arrow after damage returns. */
    public interface Flight {
        void slop_combat$redirect(ServerPlayer player);
    }

    static Vec3 travel(StepWay way, float yaw, Vec3 relative) {
        return switch (way) {
            case LEFT, RIGHT ->
                    way.in(yaw).scale(1.6).add(StepWay.BACK.in(yaw).scale(.4)).subtract(relative);
            case BACK -> StepWay.BACK.in(yaw).scale(1.6).subtract(relative);
            default -> StepWay.FORWARD.in(yaw).scale(2);
        };
    }

    static void catchHit(ServerPlayer player, DamageSource source, StepWay way) {
        var direct = source.getDirectEntity();
        if (direct instanceof AbstractArrow arrow && !(arrow instanceof ThrownTrident)) {
            ((Flight) arrow).slop_combat$redirect(player);
        } else if (direct instanceof Mob mob
                && !player.isAlliedTo(mob)
                && StaggerBars.expose(mob, player, false)) {
            var relative = mob.position().subtract(player.position()).multiply(1, 0, 1);
            mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
            Vec3 from = mob.position();
            mob.move(MoverType.SELF, travel(way, player.getYRot(), relative));
            io.github.virtuouz.slop.combat.impl.net.RushMessage.send(player, -1, mob, from);
            if (way == StepWay.LEFT || way == StepWay.RIGHT || way == StepWay.BACK) {
                turnAway(mob, player);
            }
        }
    }

    static void turnAway(Mob mob, ServerPlayer player) {
        var away = mob.position().subtract(player.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-away.x, away.z));
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }
}
