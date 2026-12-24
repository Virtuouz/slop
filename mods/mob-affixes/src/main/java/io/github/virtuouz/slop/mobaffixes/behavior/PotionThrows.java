package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Witch;

/**
 * Vanilla throws a witch's potion without any movement. Her tier look swings her arm, which has to
 * begin before the potion leaves.
 */
public final class PotionThrows {
    // The animation lets go after 0.45 s.
    private static final int WIND_UP = 9;
    private static final int LENGTH = 20;

    private PotionThrows() {}

    /**
     * @param ticksLeft until the witch's goal throws
     */
    public static void coming(Mob mob, LivingEntity target, int ticksLeft) {
        if (ticksLeft != WIND_UP
                || !(mob instanceof Witch witch)
                || AffixedMobs.get(mob).tier() == Tier.NONE
                // The throws that won't happen.
                || witch.isDrinkingPotion()
                || !mob.getSensing().hasLineOfSight(target)
                // Titled witches don't throw this way, and an ability's warning comes first.
                || Behaviors.hasOwnMoves(mob)
                || Behaviors.isAttacking(mob)) {
            return;
        }
        int serial = BossPoses.play(mob, "attack", WIND_UP);
        Delayed.run((ServerLevel) mob.level(), LENGTH, () -> BossPoses.stop(mob, serial));
    }
}
