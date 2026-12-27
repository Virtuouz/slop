package io.github.virtuouz.slop.occupations.skill;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BackUpIfTooClose;
import net.minecraft.world.entity.ai.behavior.declarative.BehaviorBuilder;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.schedule.Activity;

/**
 * Keeps its distance and shoots from further away than others.
 *
 * @param from closer than this many blocks it backs off, still aiming
 * @param to from this far it shoots. The game's own crossbows do from 8
 */
public record Ranged(int from, int to) implements Skill {
    static final MapCodec<Ranged> CODEC =
            RecordCodecBuilder.<Ranged>mapCodec(i ->
                            i.group(
                                            Codec.intRange(0, 64)
                                                    .fieldOf("from")
                                                    .forGetter(Ranged::from),
                                            Codec.intRange(1, 64)
                                                    .fieldOf("to")
                                                    .forGetter(Ranged::to))
                                    .apply(i, Ranged::new))
                    .validate(ranged ->
                            ranged.from < ranged.to
                                    ? DataResult.success(ranged)
                                    : DataResult.error(() -> "\"from\" must be below \"to\""));

    /** Of the mobs whose brain asks how far they shoot. */
    private static final AttachmentType<Ranged> REACH =
            AttachmentRegistry.create(SlopOccupations.id("reach"));

    private static final int PRIORITY = 3;

    /** That of piglins' other behavior in a fight. */
    private static final int BRAIN_PRIORITY = 10;

    private static final float BACKWARDS = 0.75F;

    @Override
    public Type type() {
        return Type.RANGED;
    }

    @Override
    public Runnable start(Mob mob) {
        if (mob instanceof AbstractPiglin piglin) {
            return think(piglin);
        }
        List<Runnable> ends = new ArrayList<>();
        ends.add(Goals.add(Goals.actions(mob), PRIORITY, new BackOff(mob, from)));
        if (mob instanceof Monster && mob instanceof CrossbowAttackMob) {
            ends.add(shoot((Monster & CrossbowAttackMob) mob));
        }
        return () -> ends.forEach(Runnable::run);
    }

    /**
     * In place of the mob's own goal until this ends. Side by side, each would make the mob forget
     * its target when the other takes over.
     */
    private <T extends Monster & CrossbowAttackMob> Runnable shoot(T mob) {
        GoalSelector goals = Goals.actions(mob);
        List<WrappedGoal> usual =
                goals.getAvailableGoals().stream()
                        .filter(goal -> goal.getGoal() instanceof RangedCrossbowAttackGoal)
                        .toList();
        usual.forEach(goal -> goals.removeGoal(goal.getGoal()));
        int priority = usual.isEmpty() ? PRIORITY : usual.getFirst().getPriority();
        Runnable end = Goals.add(goals, priority, new RangedCrossbowAttackGoal<>(mob, 1, to));
        return () -> {
            end.run();
            usual.forEach(goal -> goals.addGoal(goal.getPriority(), goal.getGoal()));
        };
    }

    /** How far this mob shoots, if its brain asks. */
    public static int reach(Mob mob, int usual) {
        Ranged ranged = mob.getAttached(REACH);
        return ranged == null ? usual : ranged.to;
    }

    /**
     * A brain can't lose a behavior again. So this one only acts while it is the one the mob goes
     * by, and is gone once the mob is loaded anew.
     */
    private Runnable think(AbstractPiglin piglin) {
        Ranged own = new Ranged(from, to);
        piglin.setAttached(REACH, own);
        @SuppressWarnings("unchecked")
        Brain<AbstractPiglin> brain = (Brain<AbstractPiglin>) piglin.getBrain();
        // When a piglin fights and what it then forgets stay as they are: the game says the same.
        brain.addActivityAndRemoveMemoriesWhenStopped(
                Activity.FIGHT,
                ImmutableList.of(
                        Pair.of(
                                BRAIN_PRIORITY,
                                BehaviorBuilder.triggerIf(
                                        mob -> mob.getAttached(REACH) == own,
                                        BackUpIfTooClose.create(from, BACKWARDS)))),
                Set.of(Pair.of(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT)),
                Set.of(MemoryModuleType.ATTACK_TARGET));
        return () -> piglin.removeAttached(REACH);
    }

    /** What piglins do by themselves, for mobs with goals. It runs beside the shooting. */
    private static final class BackOff extends Goal {
        private final Mob mob;
        private final int from;

        private BackOff(Mob mob, int from) {
            this.mob = mob;
            this.from = from;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            return target != null
                    && target.isAlive()
                    && mob.closerThan(target, from)
                    && mob.getSensing().hasLineOfSight(target);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            mob.getMoveControl().strafe(-BACKWARDS, 0);
            mob.setYRot(Mth.rotateIfNecessary(mob.getYRot(), mob.yHeadRot, 0));
        }
    }
}
