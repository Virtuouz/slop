package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A {@link Move} in progress. */
final class Attack {
    final Move move;
    final Mob mob;
    final Values values;

    /** Whom it was aimed at. May have died or left since: use {@link #reachable}. */
    @Nullable final LivingEntity target;

    final int windUp;
    final long start;
    long lastTick;

    /** The place it was aimed at, for moves that lock on before they strike. */
    Vec3 spot;

    /** The direction it was aimed in, with length 1, for beams and projectiles. */
    Vec3 aim;

    /** More places, for moves that mark several. */
    final List<Vec3> spots = new ArrayList<>();

    /** Whom it already hurt, so that a longer strike hits each once. */
    final Set<Entity> hurt = new HashSet<>();

    private final Map<Entity, Long> hurtAgainAt = new HashMap<>();

    Attack(Move move, Mob mob, Values values, @Nullable LivingEntity target) {
        this.move = move;
        this.mob = mob;
        this.values = values;
        this.target = target;
        this.windUp = Math.max(1, move.windUp(values));
        this.start = mob.level().getGameTime();
        this.lastTick = start;
        this.spot = target == null ? mob.position() : target.position();
        this.aim =
                target == null
                        ? Vec3.directionFromRotation(0, mob.getYRot())
                        : Aim.at(mob.getEyePosition(), target);
    }

    ServerLevel level() {
        return (ServerLevel) mob.level();
    }

    boolean reachable() {
        return target != null && target.level() == mob.level() && Effects.canAffect(target);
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
