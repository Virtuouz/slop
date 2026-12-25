package io.github.virtuouz.slop.bosses.field;

import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where force fields carry something. The server and a player's own game compute it the same way,
 * from what both know. It moves as a distance of its own each tick, not as speed that builds up, so
 * it is as strong in the air as on the ground.
 */
public final class FieldMotion {
    /** No matter how many fields there are, together they carry no faster than this a tick. */
    public static final double LIMIT = 0.6;

    /** Falling doesn't build up while something lifts. */
    private static final double FALL = -0.0784;

    /** A field where it was placed. */
    public record Placed(FieldType type, Vec3 center, double strength) {
        public Placed(FieldType type, Vec3 center) {
            this(type, center, 1);
        }

        public Placed withStrength(double other) {
            return new Placed(type, center, other);
        }
    }

    /**
     * What all fields together do to something in one tick.
     *
     * @param drift how far they carry it
     * @param control how much of its own movement is left
     * @param turn how far a view follows the swirl, in degrees
     * @param kills whether this is a place to die, and how
     */
    public record Pull(
            Vec3 drift, double control, float turn, @Nullable ResourceKey<DamageType> kills) {
        public static final Pull NONE = new Pull(Vec3.ZERO, 1, 0, null);

        public boolean acts() {
            return control < 1 || drift.lengthSqr() > 1.0E-8 || kills != null;
        }

        /** Whether the ground is taken away. */
        public boolean holds() {
            return control <= 0;
        }

        /** Both at once. */
        public Pull and(Pull other) {
            Vec3 sum = drift.add(other.drift);
            if (sum.lengthSqr() > LIMIT * LIMIT) {
                sum = sum.normalize().scale(LIMIT);
            }
            return new Pull(
                    sum,
                    Math.min(control, other.control),
                    Math.clamp(turn + other.turn, -MAX_TURN, MAX_TURN),
                    kills != null ? kills : other.kills);
        }
    }

    private static final float MAX_TURN = 4;

    private FieldMotion() {}

    /** The distance the zone measures from the center, or infinity outside its field. */
    private static double distance(FieldType.Zone zone, double range, Vec3 from) {
        if (zone.shape() == FieldType.Shape.SPHERE) {
            return from.length();
        }
        return Math.abs(from.y) <= range ? from.horizontalDistance() : Double.POSITIVE_INFINITY;
    }

    /** Whether the place is anywhere in the field. */
    public static boolean reaches(Placed field, Vec3 at) {
        double range = field.type().range();
        Vec3 from = at.subtract(field.center());
        return field.type().zones().stream()
                .anyMatch(zone -> distance(zone, range, from) <= zone.radius());
    }

    /**
     * What one field does to a body in this box.
     *
     * @param grip for a player, who stays held; null for everything else
     */
    public static Pull pull(Level level, AABB box, Placed field, @Nullable Grip grip) {
        Vec3 at = new Vec3(box.getCenter().x, box.minY, box.getCenter().z);
        Vec3 middle = box.getCenter();
        FieldType type = field.type();
        double range = type.range();
        Vec3 from = middle.subtract(field.center());
        boolean free = grip != null && grip.freeTicks() > 0;
        if (!reaches(field, middle)) {
            if (grip != null) {
                grip.drop();
            }
            return Pull.NONE;
        }
        FieldType.Zone zone = null;
        for (FieldType.Zone candidate : type.zones()) {
            if (!(free && candidate.holds())
                    && distance(candidate, range, from) <= candidate.radius()) {
                zone = candidate;
                break;
            }
        }
        if (grip != null && !free) {
            if (zone != null && zone.holds()) {
                grip.take();
            } else if (grip.held()) {
                // Out of the holding zones but not free: the outermost of them still has them.
                zone =
                        type.zones().stream()
                                .filter(FieldType.Zone::holds)
                                .reduce((inner, outer) -> outer)
                                .orElse(zone);
            }
        }
        if (zone == null) {
            return Pull.NONE;
        }
        double distance = Math.min(distance(zone, range, from), range);
        double speed = zone.at(distance);
        double cover = cover(level, type, at.add(0, box.getYsize() / 2, 0), field.center());
        Vec3 drift;
        float turn = 0;
        if (zone.direction().isPresent()) {
            drift = zone.direction().get().normalize().scale(speed);
        } else {
            Vec3 toward = from.scale(-1);
            if (zone.flat()) {
                toward = new Vec3(toward.x, 0, toward.z);
            }
            double length = toward.length();
            // Never past the center, which would shake back and forth.
            drift = length < 1.0E-4 ? Vec3.ZERO : toward.scale(Math.min(speed, length) / length);
            double out = from.horizontalDistance();
            if (zone.swirl() != 0 && out > 1.0E-3) {
                double swirl =
                        Math.copySign(Math.min(Math.abs(zone.swirl()), out * 0.15), zone.swirl());
                drift = drift.add(-from.z / out * swirl, 0, from.x / out * swirl);
                turn = (float) Math.toDegrees(swirl / Math.max(out, 2));
            }
        }
        drift = drift.scale(cover * field.strength());
        if (drift.lengthSqr() > LIMIT * LIMIT) {
            drift = drift.normalize().scale(LIMIT);
        }
        return new Pull(
                drift,
                zone.control(),
                Math.clamp(turn, -MAX_TURN, MAX_TURN),
                zone.kills().orElse(null));
    }

    private static double cover(Level level, FieldType type, Vec3 from, Vec3 to) {
        Optional<FieldType.Cover> cover = type.cover();
        if (cover.isEmpty()) {
            return 1;
        }
        boolean covered =
                BlockGetter.traverseBlocks(
                        from,
                        to,
                        level,
                        (world, pos) ->
                                world.isLoaded(pos)
                                                && world.getBlockState(pos).is(cover.get().blocks())
                                        ? Boolean.TRUE
                                        : null,
                        world -> Boolean.FALSE);
        return covered ? cover.get().strength() : 1;
    }

    /**
     * The part of a drift that isn't straight into a wall. Left in, it would stop the body's own
     * movement along that way too.
     */
    public static Vec3 open(Entity entity, Vec3 drift) {
        Level level = entity.level();
        AABB box = entity.getBoundingBox().deflate(1.0E-6);
        double x = level.noCollision(entity, box.move(drift.x, 0, 0)) ? drift.x : 0;
        double y = level.noCollision(entity, box.move(0, drift.y, 0)) ? drift.y : 0;
        double z = level.noCollision(entity, box.move(0, 0, drift.z)) ? drift.z : 0;
        return new Vec3(x, y, z);
    }

    /**
     * What a player's own game makes of the movement it was about to do. Also sets the speed that
     * is kept, so that what was taken away doesn't build up.
     */
    public static Vec3 move(Entity entity, Vec3 movement, Pull pull) {
        if (!pull.acts()) {
            return movement;
        }
        Vec3 own = movement.scale(pull.control());
        if (pull.control() < 1) {
            entity.setDeltaMovement(entity.getDeltaMovement().scale(pull.control()));
        }
        if (pull.drift().y > 0 && own.y < FALL) {
            own = new Vec3(own.x, FALL, own.z);
            Vec3 speed = entity.getDeltaMovement();
            entity.setDeltaMovement(speed.x, Math.max(speed.y, FALL), speed.z);
        }
        if (pull.control() <= 0 || pull.drift().y > 0) {
            entity.resetFallDistance();
        }
        return own.add(open(entity, pull.drift()));
    }
}
