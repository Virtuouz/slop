package io.github.virtuouz.slop.factions;

import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.EnumSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Run after normal target selection. Never reserve the target flag against a player. */
public final class Clash {
    private static final Perf.Part PERF = Perf.part(SlopFactions.MOD_ID, "targets");

    private Clash() {}

    private static boolean busy(Mob mob) {
        return mob instanceof AbstractPiglin
                || mob instanceof Raider raider && raider.hasRaid()
                || mob instanceof Creeper creeper
                        && (creeper.isIgnited() || creeper.getSwellDir() > 0);
    }

    static boolean open(ServerLevel level, Mob mob, Rules rules) {
        return mob.isAlive()
                && !mob.isNoAi()
                && !busy(mob)
                && (rules.allowInVillages() || !level.isCloseToVillage(mob.blockPosition(), 2))
                && level.hasNearbyAlivePlayer(
                        mob.getX(), mob.getY(), mob.getZ(), rules.playerRange());
    }

    /** The id lets us release our target on reload without disturbing a new one. */
    public static int tick(Mob mob, GoalSelector targets, GoalSelector goals, int previous) {
        Rules rules = SlopFactions.CONFIG.get();
        if (!rules.enabled() && previous == 0) return 0;
        if (!(mob.level() instanceof ServerLevel level)) return 0;
        int phase = levelPhase(level, mob);
        if (rules.enabled() && phase % 20 == 0) Squads.walk(level, mob, rules);
        boolean search = phase % rules.searchTicks() == 0;
        if (rules.enabled() && !search && (mob.getTarget() == null || phase % 5 != 0))
            return previous;
        PERF.enter();
        try {
            if (busy(mob) || mob.getTarget() != null && !(mob.getTarget() instanceof Mob)) return 0;
            Mob current = (Mob) mob.getTarget();
            boolean ours = current != null && current.getId() == previous;
            ResourceLocation side = rules.enabled() ? Sides.of(mob) : null;
            // Vanilla retaliation may have taken over after the first blow.
            boolean rival =
                    current != null && side != null && Sides.enemies(side, Sides.of(current));
            if (current != null && !ours && !rival) return 0;
            if (side == null || !open(level, mob, rules) || current != null && !rival) {
                if (current != null) release(mob, targets);
                return 0;
            }
            TargetingConditions sight = TargetingConditions.forCombat().range(rules.range());
            Player player = level.getNearestPlayer(sight, mob);
            if (player != null) {
                if (current != null) {
                    release(mob, targets);
                    mob.setTarget(player);
                }
                return 0;
            }
            Mob chosen = current;
            if (current != null) {
                if (!open(level, current, rules)
                        || !sight.test(mob, current)
                        || !mob.isWithinRestriction(current.blockPosition())) {
                    release(mob, targets);
                    return 0;
                }
            } else if (search) {
                chosen = Squads.help(level, mob, side, rules, sight);
                if (chosen == null) chosen = nearest(level, mob, side, rules, sight);
            }
            if (chosen == null) return 0;
            if (mob instanceof PathfinderMob walker
                    && mob.getHealth() * 100 <= rules.fleePercent() * mob.getMaxHealth()) {
                if (current != null) release(mob, targets);
                if (search) Flee.start(walker, goals, chosen);
                return 0;
            }
            if (current == null) mob.setTarget(chosen);
            return mob.getTarget() == chosen ? chosen.getId() : 0;
        } finally {
            PERF.exit();
        }
    }

    private static int levelPhase(ServerLevel level, Mob mob) {
        return (int) (level.getGameTime() + mob.getId());
    }

    private static void release(Mob mob, GoalSelector targets) {
        // HurtByTargetGoal remembers the same rival and would put it back next tick.
        for (var goal : targets.getAvailableGoals()) {
            if (goal.isRunning() && goal.getFlags().contains(Goal.Flag.TARGET)) goal.stop();
        }
        mob.setTarget(null);
        mob.getNavigation().stop();
    }

    private static @Nullable Mob nearest(
            ServerLevel level,
            Mob mob,
            ResourceLocation side,
            Rules rules,
            TargetingConditions sight) {
        Mob best = null;
        double distance = rules.range() * rules.range();
        for (Mob other :
                level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(rules.range()))) {
            double d = mob.distanceToSqr(other);
            if (other != mob
                    && d <= distance
                    && Sides.enemies(side, Sides.of(other))
                    && open(level, other, rules)
                    && mob.isWithinRestriction(other.blockPosition())
                    && sight.test(mob, other)) {
                best = other;
                distance = d;
            }
        }
        return best;
    }

    private static final class Flee extends Goal {
        private final PathfinderMob mob;
        private @Nullable Vec3 away;
        private int until;

        private Flee(PathfinderMob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        static void start(PathfinderMob mob, GoalSelector goals, Mob other) {
            Flee escape = null;
            for (var wrapped : goals.getAvailableGoals()) {
                if (wrapped.getGoal() instanceof Flee found) escape = found;
            }
            if (escape == null) {
                escape = new Flee(mob);
                goals.addGoal(1, escape);
            }
            if (escape.canContinueToUse()) return;
            Vec3 straight =
                    mob.position()
                            .add(
                                    mob.position()
                                            .subtract(other.position())
                                            .multiply(1, 0, 1)
                                            .normalize()
                                            .scale(6));
            escape.away =
                    mob.getNavigation()
                                    .isStableDestination(
                                            net.minecraft.core.BlockPos.containing(straight))
                            ? straight
                            : DefaultRandomPos.getPosAway(mob, 12, 4, other.position());
            escape.until = mob.tickCount + 40;
        }

        @Override
        public boolean canUse() {
            return away != null
                    && mob.tickCount < until
                    && mob.getTarget() == null
                    && SlopFactions.CONFIG.get().enabled()
                    && !busy(mob);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && !mob.getNavigation().isDone();
        }

        @Override
        public void start() {
            mob.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
        }

        @Override
        public void stop() {
            away = null;
            mob.getNavigation().stop();
        }
    }
}
