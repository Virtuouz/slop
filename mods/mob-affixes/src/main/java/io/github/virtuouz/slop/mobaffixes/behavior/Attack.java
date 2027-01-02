package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A {@link Move} in progress. */
final class Attack {
    private static final float TURN_DEGREES = 12;

    final Move move;
    final Mob mob;
    final Values values;

    /** Whom it was aimed at. May have died or left since: use {@link #reachable}. */
    @Nullable final LivingEntity target;

    final int windUp;

    /** Above 1 it runs faster than usual. */
    final double speed;

    /** When the warning starts. Later than the move where the mob turns to someone first. */
    long start;

    long lastTick;

    private boolean begun;

    /** It is aimed at someone who isn't the mob's own target. */
    private boolean aside;

    /** How long before the strike it stops following, so that a walking player can get away. */
    private final int commits;

    /** The place it was aimed at, for moves that lock on before they strike. */
    Vec3 spot;

    /** The direction it was aimed in, with length 1, for beams and projectiles. */
    Vec3 aim;

    /** More places, for moves that mark several. */
    final List<Vec3> spots = new ArrayList<>();

    /** Whom it already hurt, so that a longer strike hits each once. */
    final Set<Entity> hurt = new HashSet<>();

    /** For a move that splits what it has: those it is shared between, the main one first. */
    List<LivingEntity> spread = List.of();

    private final Map<Entity, Long> hurtAgainAt = new HashMap<>();

    Attack(Move move, Mob mob, Values values, @Nullable LivingEntity target, double speed) {
        this.move = move;
        this.mob = mob;
        this.values = values;
        this.target = target;
        this.speed = speed;
        int least = Reach.chargedTicks(mob, values, move.name());
        // Speed never takes from the time it takes to walk out of a charged blast.
        this.windUp =
                Math.max(least, Math.max(1, (int) Math.round(move.windUp(mob, values) / speed)));
        this.commits = Reach.commitTicks(values, move.name());
        this.start = mob.level().getGameTime();
        this.lastTick = start;
        this.spot = target == null ? mob.position() : target.position();
        this.aim =
                target == null
                        ? Vec3.directionFromRotation(0, mob.getYRot())
                        : Aim.at(mob.getEyePosition(), target);
    }

    /**
     * Starts it. Where it is aimed at someone else than the mob's own target, the mob first turns
     * to them, no faster than it turns in a warning, and they hear that they are meant.
     *
     * @param main the mob's own target
     */
    void start(@Nullable LivingEntity main) {
        aside = target != null && target != main;
        if (aside) {
            Picks.call(target);
            double yaw =
                    Math.toDegrees(
                            Math.atan2(mob.getX() - target.getX(), target.getZ() - mob.getZ()));
            int turning =
                    (int) Math.ceil(Math.abs(Mth.wrapDegrees(yaw - mob.getYRot())) / TURN_DEGREES);
            if (turning > 0) {
                start += turning;
                return;
            }
        }
        begin();
    }

    private void begin() {
        begun = true;
        BossPoses.play(mob, move.name(), windUp);
        Fx.warning(() -> move.begin(this));
    }

    /** It is over. A move that never got to its warning has nothing to undo. */
    void end() {
        if (begun) {
            move.end(this);
        }
    }

    /** It is aimed at someone who isn't the mob's own target. */
    boolean aside() {
        return aside;
    }

    /** Those of {@link #spread} or else the target, who are still there. */
    List<LivingEntity> shared() {
        List<LivingEntity> all = spread.isEmpty() && target != null ? List.of(target) : spread;
        return all.stream().filter(this::present).toList();
    }

    /**
     * Has the boss enter its weak state once this move is over, however many moves it has used and
     * however recently it was in one.
     */
    void expose() {
        MoveSet.askForExposure(mob);
    }

    /**
     * One tick of it: turns the mob and calls the move's hook. True once the recovery is over.
     *
     * @param tick since it started
     */
    boolean step(int tick) {
        if (!begun) {
            if (present()) {
                face();
            }
            if (tick >= 0) {
                // They may have walked on while it turned.
                if (present()) {
                    spot = target.position();
                    aim = Aim.at(mob.getEyePosition(), target);
                }
                begin();
            }
            return false;
        }
        if (reachable() && move.facesTarget(this, tick)) {
            face();
        }
        if (tick < windUp) {
            Fx.warning(() -> move.warn(this, tick));
        } else {
            BossBlows.strike(
                    mob,
                    "affix:" + move.name(),
                    windUp,
                    () -> {
                        if (tick == windUp) move.strike(this);
                        else move.follow(this, tick - windUp);
                        return true;
                    });
        }
        return tick >= windUp + move.recovery(this);
    }

    private void face() {
        mob.lookAt(target, TURN_DEGREES, 30);
        mob.setYHeadRot(mob.getYRot());
        mob.setYBodyRot(mob.getYRot());
    }

    ServerLevel level() {
        return (ServerLevel) mob.level();
    }

    /**
     * Whether it may still aim at its target. Late in the warning of an area it may not: see {@link
     * #commits}.
     */
    boolean reachable() {
        long age = mob.level().getGameTime() - start;
        return (age >= windUp || age <= windUp - commits) && present();
    }

    /** Whether the target is still there, whatever it may aim at. */
    boolean present() {
        return target != null && present(target);
    }

    boolean present(LivingEntity foe) {
        return foe.level() == mob.level() && Effects.canAffect(foe);
    }

    /** One of this move's values, such as "range" for "lunge_range". */
    double get(String name) {
        return values.get(move.name() + "_" + name);
    }

    int whole(String name) {
        return values.whole(move.name() + "_" + name);
    }

    /** One of this move's values in seconds, as game ticks. */
    int ticks(String name) {
        return values.ticks(move.name() + "_" + name);
    }

    /** For strikes that last: true at most once in this many ticks for each victim. */
    boolean mayHurt(Entity victim, int every) {
        long now = mob.level().getGameTime();
        if (hurtAgainAt.getOrDefault(victim, Long.MIN_VALUE) > now) {
            return false;
        }
        hurtAgainAt.put(victim, now + every);
        return true;
    }
}
