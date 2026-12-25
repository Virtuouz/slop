package io.github.virtuouz.slop.bosses.field;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A field in a world, from {@link ForceFields#start}. It is not saved. */
public final class ForceField {
    final int id;
    final ServerLevel level;
    FieldMotion.Placed placed;
    @Nullable final Entity source;
    int ticksLeft;
    boolean ended;

    ForceField(
            int id,
            ServerLevel level,
            FieldMotion.Placed placed,
            @Nullable Entity source,
            int ticks) {
        this.id = id;
        this.level = level;
        this.placed = placed;
        this.source = source;
        ticksLeft = ticks;
    }

    public FieldType type() {
        return placed.type();
    }

    public Vec3 center() {
        return placed.center();
    }

    public boolean isActive() {
        return !ended;
    }

    /** Makes it weaker or stronger: how far it carries, not where it kills. */
    public void setStrength(double strength) {
        if (!ended && strength != placed.strength()) {
            placed = placed.withStrength(strength);
            ForceFields.changed(this);
        }
    }

    public double strength() {
        return placed.strength();
    }

    /** Whether it has taken the ground from this player. */
    public boolean holds(ServerPlayer player) {
        return !ended && ForceFields.holds(this, player);
    }

    /** Whether it has taken the ground from anyone. */
    public boolean holdsAnyone() {
        return level.players().stream().anyMatch(this::holds);
    }

    /** Ends it. Whoever it had in the air floats down. */
    public void end() {
        ForceFields.end(this);
    }
}
