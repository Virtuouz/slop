package io.github.virtuouz.slop.biomes.growth.shape;

import io.github.virtuouz.slop.biomes.data.Thing.Span;

/**
 * Numbers that look random and are the same on every computer for the same seed. Each thing has
 * dice of its own, so what one of them does never changes another.
 */
public final class Dice {
    private long state;

    public Dice(long seed) {
        state = seed;
    }

    /** The last step of SplitMix64. */
    public static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** One number out of several, whose order matters. */
    public static long mix(long a, long b, long c) {
        return mix(mix(mix(a) ^ b) ^ c);
    }

    /** From 0 to just under 1. */
    public static double fraction(long hash) {
        return (hash >>> 11) * 0x1.0p-53;
    }

    /** From 0 to just under 1. */
    public double next() {
        state += 0x9E3779B97F4A7C15L;
        return fraction(mix(state));
    }

    public double between(double min, double max) {
        return min + (max - min) * next();
    }

    public double in(Span span) {
        return between(span.min(), span.max());
    }

    /** A whole number, each as likely as the others. */
    public int whole(Span span) {
        int min = (int) Math.round(span.min());
        return min + (int) (next() * ((int) Math.round(span.max()) - min + 1));
    }

    public boolean chance(double share) {
        return next() < share;
    }

    /** A direction, as an angle. */
    public double turn() {
        return next() * 2 * Math.PI;
    }

    /** For something that must not change what comes after it. */
    public long seed() {
        state += 0x9E3779B97F4A7C15L;
        return mix(state);
    }
}
