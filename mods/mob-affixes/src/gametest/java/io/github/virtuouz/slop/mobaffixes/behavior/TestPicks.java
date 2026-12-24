package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.config.Pick;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Lets tests reach the choice of whom a move is aimed at, and see what a running move aims at. */
public final class TestPicks {
    private TestPicks() {}

    /**
     * Whom a move with this setting would go to, or null for nobody. With ALL it is the main one of
     * them.
     */
    public static LivingEntity pick(
            Mob mob,
            LivingEntity main,
            Pick pick,
            Keyword title,
            Predicate<LivingEntity> fits,
            ToDoubleFunction<LivingEntity> mark) {
        return Picks.draw(mob, pick, candidates(mob, main, pick, title, fits, mark));
    }

    public static List<LivingEntity> candidates(
            Mob mob,
            LivingEntity main,
            Pick pick,
            Keyword title,
            Predicate<LivingEntity> fits,
            ToDoubleFunction<LivingEntity> mark) {
        return Picks.candidates(
                mob, main, pick, Picks.fighters(mob), fits, mark, false, "move", new Values(title));
    }

    /** As a lesser ability does: now and then another player. */
    public static LivingEntity instead(
            Mob mob, LivingEntity main, Keyword ability, Predicate<LivingEntity> fits) {
        Move move = Abilities.get(ability).move();
        return Picks.instead(mob, main, new Values(ability), move, fits);
    }

    public static LivingEntity target(Mob mob) {
        return MoveSet.running(mob).target;
    }

    public static List<LivingEntity> spread(Mob mob) {
        return MoveSet.running(mob).shared();
    }

    /** The places the running move has marked. */
    public static List<Vec3> spots(Mob mob) {
        return List.copyOf(MoveSet.running(mob).spots);
    }

    /** Ticks until the warning of the running move starts, while the mob still turns. */
    public static long turning(Mob mob) {
        return Math.max(0, MoveSet.running(mob).start - mob.level().getGameTime());
    }
}
