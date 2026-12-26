package io.github.virtuouz.slop.combat.impl.body;

import io.github.virtuouz.slop.combat.impl.pose.Leftover;
import org.jetbrains.annotations.Nullable;

/**
 * Which movement one player's body is in, and where in it. Whatever begins goes on from the pose
 * the body has and from how fast it moves. Times are in ticks.
 */
public final class BodyClock {
    // Two moments this far apart tell a speed.
    private static final double LITTLE = 0.05;
    // How fast the drawn body comes in over the game's own, and goes.
    private static final double COMES = 0.2;
    private static final double GOES = 0.17;
    // Whoever has been at it for this long as they come into sight doesn't begin now.
    private static final double LATE = 4;
    // So fast, in blocks a tick, that nothing of lying still is left.
    private static final double MOVES = 0.02;
    // How much further a speed alone may carry a number before it comes back.
    private static final double FAR = 6;

    @Nullable private BodyFile file;
    private double began;
    private double ticked;
    private boolean leaves;

    private double amount;
    private double amountBefore;
    private double way;
    private double wayBefore;
    private double moving;
    private double movingBefore;
    private double gone;
    private double goneBefore;

    // How far the body was from where the new movement wants it, and how much faster it was.
    @Nullable private double[] off;
    @Nullable private double[] pace;
    private double changed;
    private double blend;

    /**
     * Once a tick, with the tick that has just begun.
     *
     * @param next what the body does, or null for nothing
     * @param since when that began
     * @param out how far something has run out, 0 to 1
     * @param forward how far the player moved, in blocks, below 0 for backward
     */
    public void tick(
            double now, @Nullable BodyFile next, double since, double out, double forward) {
        boolean first = file == null;
        if (first && next == null) {
            return;
        }
        if (first) {
            file = next;
            began = since;
            gone = out;
            amount = now - since > LATE ? 1 : 0;
        }
        BodyFile then = next == null ? BodyFile.STANDING : next;
        // The same one, begun anew, is another one.
        boolean other = then != file || next != null && Math.abs(since - began) > LATE;
        double[] was = other ? at(now) : null;
        double[] wasThen = other ? at(now + LITTLE) : null;
        ticked = now;
        amountBefore = amount;
        wayBefore = way;
        movingBefore = moving;
        goneBefore = gone;
        leaves = next == null;
        amount = Math.clamp(amount + (leaves ? -GOES : COMES), 0.0, 1.0);
        way += forward;
        double fast = Math.min(1, Math.abs(forward) / MOVES);
        moving += Math.clamp(fast - moving, -0.15, 0.25);
        gone += (Math.clamp(out, 0.0, 1.0) - gone) * 0.15;
        if (other) {
            if (then != file) {
                blend = then.blend();
            }
            file = then;
            began = since;
            off = null;
            double[] is = at(now);
            double[] isThen = at(now + LITTLE);
            off = new double[was.length];
            pace = new double[was.length];
            for (int i = 0; i < off.length; i++) {
                off[i] = was[i] - is[i];
                pace[i] = (wasThen[i] - was[i] - isThen[i] + is[i]) / LITTLE;
            }
            changed = now;
        } else if (next != null) {
            began = since;
        }
        if (leaves && amount == 0 && amountBefore == 0) {
            file = null;
            off = null;
            way = 0;
            moving = 0;
        }
    }

    /** Whether there is anything of it to be seen. */
    public boolean shows() {
        return file != null;
    }

    /** How much of it shows, the rest being what the body does otherwise, 0 to 1. */
    public double amount(double now) {
        double part = amountBefore + (amount - amountBefore) * partial(now);
        return part * part * (3 - 2 * part);
    }

    private double partial(double now) {
        return Math.clamp(now - ticked, 0.0, 1 + LITTLE);
    }

    /** All numbers of the pose, see {@link BodyChannel}. Only while it {@link #shows}. */
    public double[] at(double now) {
        double partial = partial(now);
        double[] pose = file.still().at(now - began);
        if (file.spent() != null) {
            double how = goneBefore + (gone - goneBefore) * partial;
            if (how > 0) {
                mix(pose, file.spent().at(now - began), how * how * (3 - 2 * how));
            }
        }
        if (file.moving() != null) {
            double how = movingBefore + (moving - movingBefore) * partial;
            if (how > 0) {
                double far = wayBefore + (way - wayBefore) * partial;
                mix(pose, file.moving().at(far), Math.min(1, how * how * (3 - 2 * how)));
            }
        }
        double t = now - changed;
        if (off != null && t < blend) {
            double u = Math.max(0, t / blend);
            for (int i = 0; i < pose.length; i++) {
                double carried = pace[i] * blend * Leftover.pace(u);
                pose[i] += off[i] * Leftover.place(u) + Math.clamp(carried, -FAR, FAR);
            }
        }
        return pose;
    }

    private static void mix(double[] pose, double[] to, double part) {
        for (int i = 0; i < pose.length; i++) {
            pose[i] += (to[i] - pose[i]) * part;
        }
    }
}
