package io.github.virtuouz.slop.combat.impl;

/** The roll's numbers that need no world: how fast it goes and how long it protects. */
public final class RollCurve {
    /** How much slower the last tick is than the first, as a part of it. */
    private static final double EASE = 0.4;

    private RollCurve() {}

    /**
     * How far the roll goes in its tick {@code tick}, from 0. It starts fast and ends slowly, and
     * all {@code ticks} together make exactly {@code distance}.
     */
    public static double step(int tick, int ticks, double distance) {
        if (tick < 0 || tick >= ticks) {
            return 0;
        }
        double all = 0;
        for (int i = 0; i < ticks; i++) {
            all += speed(i, ticks);
        }
        return distance * speed(tick, ticks) / all;
    }

    /** How much of the distance is behind after {@code part} of the time, 0 to 1. */
    public static double covered(double part) {
        double p = Math.clamp(part, 0, 1);
        return (p - EASE * p * p * p / 3) / (1 - EASE / 3);
    }

    /**
     * Whether a roll that was accepted {@code elapsed} server ticks ago still keeps damage off:
     * through tick {@code ticks}, not in the one after.
     */
    public static boolean protects(long elapsed, int ticks) {
        return elapsed >= 0 && elapsed <= lastAge(ticks);
    }

    static int lastAge(int ticks) {
        return ticks > 0 ? ticks : -1;
    }

    private static double speed(int tick, int ticks) {
        double part = ticks == 1 ? 0 : (double) tick / (ticks - 1);
        return 1 - EASE * part * part;
    }
}
