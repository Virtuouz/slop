package io.github.virtuouz.slop.core.api.effect;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * A drawing made of particles, small enough to send as it is: whoever shows it works out where the
 * particles go. No shape makes more than {@link #MOST_PARTICLES}, whatever it is told. A new shape
 * needs a place in the messages too, see {@code EffectsPayload}.
 */
public sealed interface Shape {
    int MOST_PARTICLES = 2048;

    /** Takes one particle: where it appears and how it moves. */
    @FunctionalInterface
    interface Sink {
        void particle(double x, double y, double z, double vx, double vy, double vz);
    }

    /** How many particles it makes. */
    int size();

    /** Makes the shape's particles, {@link #size} of them. */
    void particles(RandomSource random, Sink sink);

    /** How far a point is from the shape: from its nearest particle, or inside a circle none. */
    double distanceTo(Vec3 point);

    private static int bounded(long count) {
        return Math.clamp(count, 0, MOST_PARTICLES);
    }

    /** One particle that stays where it is. */
    record Dot(Vec3 at) implements Shape {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public void particles(RandomSource random, Sink sink) {
            sink.particle(at.x, at.y, at.z, 0, 0, 0);
        }

        @Override
        public double distanceTo(Vec3 point) {
            return at.distanceTo(point);
        }
    }

    /** One particle that flies. Not for dust, which ignores speed. */
    record Fling(Vec3 at, Vec3 velocity) implements Shape {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public void particles(RandomSource random, Sink sink) {
            sink.particle(at.x, at.y, at.z, velocity.x, velocity.y, velocity.z);
        }

        @Override
        public double distanceTo(Vec3 point) {
            return at.distanceTo(point);
        }
    }

    /**
     * Particles scattered around a place, as the game scatters those of its own particle packet:
     * the spread and the speed are the width of a normal distribution.
     */
    record Cloud(Vec3 at, int count, Vec3 spread, double speed) implements Shape {
        @Override
        public int size() {
            return bounded(count);
        }

        @Override
        public void particles(RandomSource random, Sink sink) {
            for (int i = 0; i < size(); i++) {
                sink.particle(
                        at.x + random.nextGaussian() * spread.x,
                        at.y + random.nextGaussian() * spread.y,
                        at.z + random.nextGaussian() * spread.z,
                        random.nextGaussian() * speed,
                        random.nextGaussian() * speed,
                        random.nextGaussian() * speed);
            }
        }

        @Override
        public double distanceTo(Vec3 point) {
            return at.distanceTo(point);
        }
    }

    /** Particles evenly along a line, both ends included. */
    record Line(Vec3 from, Vec3 to, double spacing) implements Shape {
        // A line too long for the bound has its particles farther apart.
        private int steps() {
            long wanted = (long) Math.ceil(from.distanceTo(to) / spacing);
            return Math.clamp(wanted, 1, MOST_PARTICLES - 1);
        }

        @Override
        public int size() {
            return steps() + 1;
        }

        @Override
        public void particles(RandomSource random, Sink sink) {
            int steps = steps();
            for (int i = 0; i <= steps; i++) {
                Vec3 at = from.lerp(to, (double) i / steps);
                sink.particle(at.x, at.y, at.z, 0, 0, 0);
            }
        }

        @Override
        public double distanceTo(Vec3 point) {
            Vec3 way = to.subtract(from);
            double length = way.lengthSqr();
            double along =
                    length == 0 ? 0 : Mth.clamp(point.subtract(from).dot(way) / length, 0, 1);
            return point.distanceTo(from.add(way.scale(along)));
        }
    }

    /**
     * Particles on a flat circle, or on a part of one: the first at the start angle, the others a
     * {@code points}th of the sweep apart, so a full turn has no particle twice.
     */
    record Arc(Vec3 center, double radius, double start, double sweep, int points)
            implements Shape {
        @Override
        public int size() {
            return bounded(points);
        }

        @Override
        public void particles(RandomSource random, Sink sink) {
            for (int i = 0; i < size(); i++) {
                double angle = start + sweep * i / size();
                sink.particle(
                        center.x + Math.cos(angle) * radius,
                        center.y,
                        center.z + Math.sin(angle) * radius,
                        0,
                        0,
                        0);
            }
        }

        @Override
        public double distanceTo(Vec3 point) {
            return Math.max(0, center.distanceTo(point) - Math.abs(radius));
        }
    }
}
