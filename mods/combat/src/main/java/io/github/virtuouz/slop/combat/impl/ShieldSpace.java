package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/** A finite, one-sided stop. Resolve travel against blocks before passing any remainder back. */
final class ShieldSpace {
    private ShieldSpace() {}

    static double correction(double depth, double across, double radius, double front) {
        if (depth <= 0 || across > .55 + radius || across > depth * 1.2) return 0;
        return Math.clamp(front + radius - depth, 0, .24);
    }

    static void tick(ServerPlayer knight, boolean striking) {
        if (!knight.isAlive()
                || knight.isSpectator()
                || knight.isPassenger()
                || !ShieldRules.equipped(knight)) return;
        var forward = StepWay.FORWARD.in(knight.getYRot());
        var box = knight.getBoundingBox().inflate(2, 0, 2);
        boolean main = Engine.of(knight).isPresent();
        double front = striking || main ? 1.38 : 1.0;
        for (var body : knight.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (body == knight
                    || !body.isAlive()
                    || body.isSpectator()
                    || knight.isAlliedTo(body)
                    || body.isPassengerOfSameVehicle(knight)
                    || !(body instanceof ServerPlayer
                            || body instanceof Mob && Targets.enemy(body))) continue;
            var delta = body.position().subtract(knight.position());
            double depth = delta.dot(forward);
            double across = Math.abs(delta.x * forward.z - delta.z * forward.x);
            double amount = correction(depth, across, body.getBbWidth() / 2, front);
            if (amount <= 1e-5
                    || !Targets.visible(knight, knight.getEyePosition(), body.getBoundingBox()))
                continue;
            if (!(body instanceof Mob mob && StaggerBars.anchored(mob))) {
                amount -= move(knight, body, forward, amount);
            }
            if (amount > 1e-5) move(knight, knight, forward.scale(-1), amount);
        }
    }

    private static double move(ServerPlayer knight, LivingEntity body, Vec3 normal, double amount) {
        Vec3 before = body.position();
        double inward = body.getDeltaMovement().dot(normal);
        if (inward < 0)
            body.setDeltaMovement(body.getDeltaMovement().subtract(normal.scale(inward)));
        body.move(MoverType.SELF, normal.scale(amount));
        var travel = body.position().subtract(before);
        if (travel.lengthSqr() <= 1e-10) return 0;
        if (body instanceof ServerPlayer player) {
            // Step zero is one resolved contact, outside the numbered Ram path.
            io.github.virtuouz.slop.combat.impl.net.RushMessage.send(player, 0, body, before);
            player.connection.teleport(
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    player.getYRot(),
                    player.getXRot());
        } else {
            // Entity tracking may deliver the displacement several ticks after
            // the advancing knight. Publish both sides on the same clock.
            io.github.virtuouz.slop.combat.impl.net.RushMessage.send(knight, 0, body, before);
        }
        return travel.dot(normal);
    }
}
