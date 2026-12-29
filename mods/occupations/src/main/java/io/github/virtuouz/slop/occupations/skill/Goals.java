package io.github.virtuouz.slop.occupations.skill;

import io.github.virtuouz.slop.occupations.mixin.MobAccessor;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;

/** The goals of mobs that have some. */
final class Goals {
    private Goals() {}

    static GoalSelector actions(Mob mob) {
        return ((MobAccessor) mob).slop_occupations$goals();
    }

    static GoalSelector targets(Mob mob) {
        return ((MobAccessor) mob).slop_occupations$targets();
    }

    /** A lower priority number goes first, as always. */
    static Runnable add(GoalSelector goals, int priority, Goal goal) {
        goals.addGoal(priority, goal);
        return () -> goals.removeGoal(goal);
    }
}
