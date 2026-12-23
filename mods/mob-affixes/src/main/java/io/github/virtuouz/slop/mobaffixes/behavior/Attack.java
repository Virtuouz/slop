package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.HashSet;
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

    /** Whom it already hurt, so that a longer strike hits each once. */
    final Set<Entity> hurt = new HashSet<>();

    Attack(Move move, Mob mob, Values values, @Nullable LivingEntity target) {
        this.move = move;
        this.mob = mob;
        this.values = values;
        this.target = target;
        this.windUp = Math.max(1, move.windUp(values));
        this.start = mob.level().getGameTime();
        this.lastTick = start;
        this.spot = target == null ? mob.position() : target.position();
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
}
