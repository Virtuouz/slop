package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.Step;
import net.minecraft.world.phys.Vec3;

/**
 * How fast an attack's step goes, tick by tick. It takes over the speed the body has, pushes off
 * quickly, runs out softly and hands over to walking, so that nobody can tell where it begins or
 * ends. Walking counts toward the distance: who runs, or is quick by an effect, gets no further.
 */
public final class StepMotion {
    /** Faster than this it never goes on average, in blocks a tick. It takes longer instead. */
    private static final double FASTEST = 0.5;

    private static final int SHORTEST = 3;

    // From here on walking begins to come back.
    private static final double WALKS = 0.4;

    // What gravity does in each tick.
    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.98;

    /**
     * When it moves.
     *
     * @param first how many ticks of the swing pass before
     * @param ticks how many it takes
     */
    public record Window(int first, int ticks) {
        /**
         * @param hit the swing's tick that hits
         * @param length how long the swing takes, in ticks
         */
        public static Window of(Step step, int hit, double length) {
            int first = (int) Math.round(tick(step.from(), hit, length));
            int last = (int) Math.round(tick(step.to(), hit, length));
            int ticks = Math.max(last - first, SHORTEST);
            ticks = Math.max(ticks, (int) Math.ceil(step.distance() / FASTEST));
            return new Window(first, Math.clamp((int) Math.floor(length) - first, 1, ticks));
        }

        private static double tick(double part, int hit, double length) {
            return part <= 1 ? part * hit : hit + (part - 1) * (length - hit);
        }
    }

    private final Vec3 way;
    private final int ticks;
    private final Vec3 before;
    private final double pushed;

    /**
     * @param way where to, one block long
     * @param distance how far, in blocks
     * @param before the speed the body has, in blocks a tick
     * @param walking the speed it would walk at with the keys held now
     */
    public StepMotion(Vec3 way, double distance, int ticks, Vec3 before, Vec3 walking) {
        this.way = way;
        this.ticks = ticks;
        this.before = before;
        double carried = 0;
        for (int tick = 0; tick < ticks; tick++) {
            carried += before.dot(way) * fades(tick) + walking.dot(way) * walks(tick);
        }
        pushed = Math.max(0, Math.min(distance, FASTEST * ticks) - carried);
    }

    /**
     * Where the body goes in this tick, from 0.
     *
     * @param walking the speed it would walk at now
     */
    public Vec3 at(int tick, Vec3 walking) {
        double push = covered(part(tick)) - covered(part(tick - 1));
        return way.scale(pushed * push)
                .add(before.scale(fades(tick)))
                .add(walking.scale(walks(tick)));
    }

    public int ticks() {
        return ticks;
    }

    private double part(int tick) {
        return (tick + 1.0) / ticks;
    }

    /** How much of the push is behind after this part of the time: soon most of it. */
    static double covered(double part) {
        double p = Math.clamp(part, 0.0, 1.0);
        return p * p * (6 - 8 * p + 3 * p * p);
    }

    private double fades(int tick) {
        double left = 1 - part(tick);
        return left * left;
    }

    private double walks(int tick) {
        double p = Math.clamp((part(tick) - WALKS) / (1 - WALKS), 0.0, 1.0);
        return p * p * (3 - 2 * p);
    }

    /** The speed upward that carries a body this high, in blocks a tick. */
    public static double lift(double height) {
        double low = 0;
        double high = 1;
        for (int i = 0; i < 30; i++) {
            double speed = (low + high) / 2;
            double at = 0;
            for (double up = speed; up > 0; up = (up - GRAVITY) * DRAG) {
                at += up;
            }
            if (at < height) {
                low = speed;
            } else {
                high = speed;
            }
        }
        return height <= 0 ? 0 : high;
    }
}
