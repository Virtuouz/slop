package io.github.virtuouz.slop.combat.impl;

/** What is in one bar. Times are server ticks. */
final class StaggerPool {
    private double points;
    private long gainedAt;
    private boolean full;
    private long filledAt;

    double points() {
        return points;
    }

    boolean full() {
        return full;
    }

    /**
     * @param size what fills the bar now
     * @return whether this filled it, which is true once until it is emptied
     */
    boolean add(long now, double gain, double size) {
        if (full || !(gain > 0) || !(size > 0)) {
            return false;
        }
        points = Math.min(size, points + gain);
        gainedAt = now;
        if (points < size) {
            return false;
        }
        full = true;
        filledAt = now;
        return true;
    }

    /**
     * One tick: a bar that gained nothing for a while falls, and a full one that waited too long
     * for its weak state is emptied.
     */
    void tick(long now, double fallPerTick, double delayTicks, double holdTicks) {
        if (full) {
            if (now - filledAt >= holdTicks) {
                empty();
            }
        } else if (now - gainedAt > delayTicks) {
            points = Math.max(0, points - fallPerTick);
        }
    }

    void empty() {
        points = 0;
        full = false;
    }
}
