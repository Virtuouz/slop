package io.github.virtuouz.slop.bosses.follower;

import net.minecraft.world.entity.LivingEntity;

/** The test followers: they walk to their target and strike it when it is their turn. */
final class Striker extends FollowerBehavior {
    private static final double REACH = 2.5;
    private static final int TURN_TICKS = 20;
    private static final float DAMAGE = 3;

    @Override
    public void tick(Follower follower) {
        LivingEntity target = follower.getTarget();
        if (target == null) {
            return;
        }
        if (follower.distanceTo(target) > REACH) {
            if (follower.tickCount % 10 == 0) {
                follower.getNavigation().moveTo(target, 1);
            }
            return;
        }
        follower.getNavigation().stop();
        Followers troop = follower.troop();
        if (troop != null && troop.takeTurn(follower, TURN_TICKS)) {
            follower.play("attack", TURN_TICKS);
            target.hurt(follower.damageSources().mobAttack(follower), DAMAGE);
        }
    }
}
