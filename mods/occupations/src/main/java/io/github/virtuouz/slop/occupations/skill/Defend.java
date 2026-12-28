package io.github.virtuouz.slop.occupations.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import org.jetbrains.annotations.Nullable;

/**
 * Goes for whoever hurt a friend, even one of another kind. Illagers by themselves only call their
 * own kind. Piglins all come anyway.
 *
 * @param radius how many blocks away a friend may be
 */
public record Defend(int radius) implements Skill {
    static final MapCodec<Defend> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(Codec.intRange(1, 64).fieldOf("radius").forGetter(Defend::radius))
                            .apply(i, Defend::new));

    /** After fighting back, next to looking for players. */
    private static final int PRIORITY = 2;

    @Override
    public Type type() {
        return Type.DEFEND;
    }

    @Override
    public Runnable start(Mob mob) {
        return mob instanceof AbstractPiglin
                ? () -> {}
                : Goals.add(Goals.targets(mob), PRIORITY, new Avenge(mob, radius));
    }

    private static final class Avenge extends TargetGoal {
        private static final TargetingConditions ANYWHERE =
                TargetingConditions.forCombat().ignoreLineOfSight().ignoreInvisibilityTesting();
        private static final int TICKS_BETWEEN_LOOKS = 10;
        private static final int RECENT_TICKS = 100;

        private final int radius;
        private int wait;
        private @Nullable LivingEntity culprit;

        private Avenge(Mob mob, int radius) {
            super(mob, false);
            this.radius = radius;
            setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (mob.getTarget() != null || --wait > 0) {
                return false;
            }
            wait = reducedTickDelay(TICKS_BETWEEN_LOOKS);
            culprit =
                    mob
                            .level()
                            .getEntitiesOfClass(
                                    Mob.class,
                                    mob.getBoundingBox().inflate(radius),
                                    friend -> friend != mob && isFriend(friend) && wasHurt(friend))
                            .stream()
                            .min(Comparator.comparingDouble(mob::distanceToSqr))
                            .map(Mob::getLastHurtByMob)
                            .orElse(null);
            return culprit != null;
        }

        private boolean isFriend(LivingEntity other) {
            return mob.isAlliedTo(other);
        }

        private boolean wasHurt(Mob friend) {
            LivingEntity by = friend.getLastHurtByMob();
            return by != null
                    && friend.tickCount - friend.getLastHurtByMobTimestamp() < RECENT_TICKS
                    && by != mob
                    && !isFriend(by)
                    && canAttack(by, ANYWHERE);
        }

        /** A vindicator by itself forgets whoever is 12 blocks away, which is less than a bow's. */
        @Override
        protected double getFollowDistance() {
            return Math.max(super.getFollowDistance(), 2.0 * radius);
        }

        @Override
        public void start() {
            mob.setTarget(culprit);
            super.start();
        }
    }
}
