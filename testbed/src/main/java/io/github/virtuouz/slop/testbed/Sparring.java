package io.github.virtuouz.slop.testbed;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Zombie;

/** One committed step, swing and retreat per sparring partner. No synthetic damage. */
final class Sparring {
    static void step(ServerPlayer player, Zombie mob, int tick) {
        int strike =
                mob.getTags().contains("second") ? 44 : mob.getTags().contains("third") ? 77 : 21;
        int until = strike - tick;
        var delta = player.position().subtract(mob.position()).multiply(1, 0, 1);
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        if (until > 13) return;
        mob.setAggressive(until >= 0);
        double reach = until > 7 ? 2.16 : until >= 0 ? 1.24 : 2.27;
        if (strike != 21 && until < 0) reach = 3.15;
        double step = Math.clamp(delta.length() - reach, -.15, .19);
        mob.move(MoverType.SELF, delta.normalize().scale(step));
        if (until == 3) mob.swing(InteractionHand.MAIN_HAND);
        if (until == 0 && mob.hasLineOfSight(player) && mob.isWithinMeleeAttackRange(player))
            mob.doHurtTarget(player);
    }
}
