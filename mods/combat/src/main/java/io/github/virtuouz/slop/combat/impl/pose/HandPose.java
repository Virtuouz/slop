package io.github.virtuouz.slop.combat.impl.pose;

import org.jetbrains.annotations.Nullable;

/**
 * What one hand is doing: a swing, an attack key held, or neither. Whatever begins or ends goes on
 * from the pose the hand was in, so nothing jumps. Times are in ticks.
 */
public final class HandPose {
    /** How long one movement takes to turn into the next. */
    public static final double BLEND = 2;

    /** How long a pressed key takes to draw the weapon back for a light attack. */
    private static final double PRESS = 2;

    @Nullable private SwingPose swing;
    private double swingStart;
    private double ready;

    // A held key: what a tap would swing, and what holding on would.
    @Nullable private SwingPose light;
    @Nullable private SwingPose heavy;
    private double holdStart;
    private double holdTicks;

    // The pose that the last change left, still turning into the new one.
    @Nullable private Frame from;
    private double fromAt;
    private double fromTicks;

    /** Whether a swing with a pose is running. */
    public boolean swinging(double now) {
        return swing != null && now - swingStart < swing.length();
    }

    public double swingStart() {
        return swingStart;
    }

    /**
     * A swing begins.
     *
     * @param before what the hand showed until now, or null for the game's own pose
     * @param pose null for the game's own swing
     */
    public void swing(
            double now, @Nullable Frame before, @Nullable SwingPose pose, boolean isHeavy) {
        // A held key has drawn the weapon back already: the strike goes on from there.
        ready =
                light != null
                        ? isHeavy ? 1 : SwingPose.back(pressed(now))
                        : heavy != null && isHeavy ? 1 : 0;
        swing = pose;
        swingStart = now;
        light = null;
        heavy = null;
        // At the latest by its hit.
        leave(before, now, pose == null ? BLEND : Math.min(BLEND, pose.hit()));
    }

    /** The running swing turned out to be another one, or this hand's to begin with. */
    public void correct(double now, double start, @Nullable SwingPose pose) {
        if (pose == null ? swing != null : !pose.equals(swing)) {
            leave(at(now), now, BLEND);
        }
        swing = pose;
        swingStart = start;
    }

    /**
     * The attack key is down. Called every tick while it is.
     *
     * @param since when it went down
     * @param light the attack a tap would swing, or null if it isn't this hand's
     * @param heavy the attack that holding on would swing, or null
     * @param holdTicks how long that takes
     */
    public void hold(
            double now,
            double since,
            @Nullable SwingPose light,
            @Nullable SwingPose heavy,
            double holdTicks) {
        if (light == null && heavy == null) {
            release(now);
            return;
        }
        if (this.light == null && this.heavy == null) {
            Frame before = at(now);
            if (before != null) {
                leave(before, now, BLEND);
            }
            // The last bit of a swing's way back turns into drawing back for the next one.
            swing = null;
        }
        this.light = light;
        this.heavy = heavy;
        this.holdStart = since;
        this.holdTicks = holdTicks;
    }

    /** The key is no longer waiting to become an attack. */
    public void release(double now) {
        if (light != null || heavy != null) {
            leave(at(now), now, BLEND);
            light = null;
            heavy = null;
        }
    }

    /** Everything is over before its time. */
    public void stop(double now) {
        if (swing != null || light != null || heavy != null) {
            leave(at(now), now, BLEND);
        }
        swing = null;
        light = null;
        heavy = null;
    }

    private void leave(@Nullable Frame before, double now, double ticks) {
        from = before;
        fromAt = now;
        fromTicks = ticks;
    }

    /** The pose now, or null for the game's own. */
    @Nullable
    public Frame at(double now) {
        Frame frame = null;
        if (swinging(now)) {
            frame = swing.at(Math.max(0, now - swingStart), ready);
        } else if (light != null || heavy != null) {
            frame = held(now);
        }
        double part = fromTicks <= 0 ? 1 : (now - fromAt) / fromTicks;
        if (from == null || part >= 1) {
            return frame;
        }
        part = Math.max(0, part);
        return frame == null ? from.weighted(from.weight() * (1 - part)) : from.toward(frame, part);
    }

    /** How far the key has drawn the weapon back for the light attack, 0 to 1. */
    private double pressed(double now) {
        // Some of it shows in the very tick of the press.
        return Math.clamp((now - holdStart + 1) / PRESS, 0.0, 1.0);
    }

    @Nullable
    private Frame held(double now) {
        Frame frame = light == null ? null : light.ready(pressed(now));
        double longer = now - holdStart - PRESS;
        if (heavy == null || longer <= 0) {
            return frame;
        }
        // The swing starts a tick before holdTicks have passed on this clock.
        double part = Math.clamp(longer / Math.max(1, holdTicks - 1 - PRESS), 0.0, 1.0);
        Frame back = heavy.ready(part);
        double turned = Math.clamp(longer / 2, 0.0, 1.0);
        return frame == null ? back.weighted(turned) : frame.toward(back, turned);
    }
}
