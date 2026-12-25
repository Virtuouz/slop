package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.combat.impl.pose.AnimationSet.Hands;
import org.jetbrains.annotations.Nullable;

/**
 * What one player's body is doing with a weapon that has drawn animations: standing with it,
 * drawing it back, swinging or blocking. Whatever begins goes on from the pose the body is in and
 * from how fast it moves, so nothing jumps and nothing stops short. Times are in ticks.
 */
public final class BodyMotion {
    /** How long a body stays ready to fight after the last blow. */
    public static final double FIGHT = 100;

    /** How long a pressed key takes to draw the weapon back for a light attack. */
    private static final double PRESS = 2;

    // A held heavy attack is wound up this far. The rest is its last heave.
    private static final double HELD = -0.25;

    private static final double BLEND = 2.5;
    private static final double RECOVER = 9;
    // A perfect block's jolt is over after this.
    private static final double JOLT = 6;

    private enum Doing {
        STANDING,
        PRESSING,
        HOLDING,
        SWINGING,
        BLOCKING
    }

    @Nullable private AnimationSet set;
    private Doing doing = Doing.STANDING;
    @Nullable private Track track;
    private double start;
    private double hit;
    private double length;
    // How far the weapon was wound up as the swing began.
    private double wound;
    private double perfectAt = -1.0E9;

    // How much the body stands ready to fight, and carries the weapon as in a sprint.
    private double fightUntil = -1.0E9;
    private double fight;
    private double fightBefore;
    private double sprint;
    private double sprintBefore;
    private double ticked;

    // What is left of the pose and the speed that the last change found, still fading.
    private final double[] offset = new double[Channel.SIZE];
    private final double[] speed = new double[Channel.SIZE];
    private double changed = -1.0E9;
    private double fading = 1;

    /** Another weapon, or null for one without drawn animations. */
    public void use(double now, @Nullable AnimationSet next) {
        if (next == set) {
            return;
        }
        if (set == null || next == null) {
            set = next;
            doing = Doing.STANDING;
            changed = -1.0E9;
            return;
        }
        change(
                now,
                4,
                () -> {
                    set = next;
                    doing = Doing.STANDING;
                });
    }

    @Nullable
    public AnimationSet set() {
        return set;
    }

    /** Once a tick, with the tick that has just begun. */
    public void tick(double now, boolean sprinting) {
        ticked = now;
        fightBefore = fight;
        sprintBefore = sprint;
        fight = now < fightUntil ? Math.min(1, fight + 0.2) : Math.max(0, fight - 0.05);
        sprint = sprinting ? Math.min(1, sprint + 0.2) : Math.max(0, sprint - 0.2);
    }

    /** Something happened that keeps the body ready. */
    public void fight(double now) {
        fightUntil = now + FIGHT;
    }

    /**
     * The attack key is down: back for the light attack first, and on for the heavy one.
     *
     * @param since when it went down
     * @param heavy whether holding on becomes a heavy attack
     * @param holdTicks after how long it does
     * @param hitTicks when the light attack would hit
     */
    public void hold(
            double now,
            double since,
            Hands hands,
            int step,
            boolean heavy,
            double holdTicks,
            double hitTicks) {
        if (set == null) {
            return;
        }
        fight(now);
        if (heavy && now - since >= PRESS) {
            if (doing != Doing.HOLDING) {
                change(
                        now,
                        3,
                        () -> {
                            doing = Doing.HOLDING;
                            track = set.heavy();
                            start = now;
                            // The swing starts a tick before holdTicks have passed on this clock.
                            length = Math.max(1, holdTicks - 1 - (now - since));
                        });
            }
        } else if (doing != Doing.PRESSING && doing != Doing.HOLDING) {
            change(
                    now,
                    PRESS,
                    () -> {
                        doing = Doing.PRESSING;
                        track = set.light(hands, step);
                        // Some of it shows in the very tick of the press.
                        start = since - 1;
                        length = PRESS + Strike.windUp(hitTicks);
                    });
        }
    }

    /** The key let go without becoming an attack. */
    public void release(double now) {
        if (doing == Doing.PRESSING || doing == Doing.HOLDING) {
            stand(now, 5);
        }
    }

    /**
     * @param hands which hands strike, if it is a light attack
     * @param step its place among the attacks of the same hands
     */
    public void swing(
            double now, Hands hands, int step, boolean heavy, double hitTicks, double ticks) {
        if (set == null) {
            return;
        }
        fight(now);
        double from =
                doing == Doing.PRESSING || doing == Doing.HOLDING ? drawn(now) : Track.PRESSED;
        change(
                now,
                Math.min(BLEND, hitTicks * 0.8),
                () -> {
                    doing = Doing.SWINGING;
                    track = heavy ? set.heavy() : set.light(hands, step);
                    start = now;
                    hit = hitTicks;
                    length = ticks;
                    wound = from;
                });
    }

    /** How far the key has wound the weapon up. */
    private double drawn(double now) {
        double most = doing == Doing.HOLDING ? HELD : Track.START;
        double part = Math.clamp((now - start) / length, 0.0, 1.0);
        return Track.PRESSED + (most - Track.PRESSED) * part;
    }

    /** The running swing turned out to be another one. */
    public void correct(
            double now, Hands hands, int step, boolean heavy, double hitTicks, double ticks) {
        if (set == null || doing != Doing.SWINGING) {
            return;
        }
        change(
                now,
                BLEND,
                () -> {
                    track = heavy ? set.heavy() : set.light(hands, step);
                    hit = hitTicks;
                    length = ticks;
                });
    }

    /** Whatever it was is over before its time. */
    public void stop(double now) {
        if (doing != Doing.STANDING) {
            stand(now, 4);
        }
    }

    public void block(double now, boolean up) {
        if (set == null) {
            return;
        }
        fight(now);
        if (up && doing != Doing.BLOCKING) {
            change(now, BLEND, () -> doing = Doing.BLOCKING);
        } else if (!up && doing == Doing.BLOCKING) {
            stand(now, 4);
        }
    }

    public void perfect(double now) {
        fight(now);
        perfectAt = now;
    }

    private void stand(double now, double ticks) {
        change(now, ticks, () -> doing = Doing.STANDING);
    }

    /** All numbers of the pose now. Only with a {@link #set}. */
    public double[] at(double now) {
        if (doing == Doing.SWINGING && now > start + length + 1.0E-6) {
            // The weight settles, unless something follows.
            stand(start + length, RECOVER);
        }
        double[] pose = aimed(now);
        double u = (now - changed) / fading;
        if (u >= 0 && u < 1) {
            double u3 = u * u * u;
            // From the old place and speed to nothing, with nothing left of either at the end.
            double place = 1 - u3 * (10 - 15 * u + 6 * u * u);
            double pace = (u - u3 * (6 - 8 * u + 3 * u * u)) * fading;
            for (int i = 0; i < pose.length; i++) {
                pose[i] += offset[i] * place + speed[i] * pace;
            }
        }
        return pose;
    }

    /** The pose of what the body is doing, without what is left of the last one. */
    private double[] aimed(double now) {
        return switch (doing) {
            case STANDING -> standing(now);
            case PRESSING, HOLDING -> track.at(drawn(now));
            case SWINGING -> track.at(Strike.time(now - start, wound, hit, length));
            case BLOCKING -> {
                double t = now - perfectAt;
                yield t >= 0 && t < JOLT
                        ? mix(set.block(), set.perfect(), Math.min(t / 0.6, 1) * jolt(t))
                        : set.block().clone();
            }
        };
    }

    private static double jolt(double t) {
        return (1 - t / JOLT) * (1 - t / JOLT);
    }

    /**
     * Shows the game's own arm swing, as for mining or opening a door, on top of a pose.
     *
     * @param swing how far it is, 0 to 1
     */
    public static void tap(double[] pose, double swing) {
        double how = Math.sin(Math.PI * Math.sqrt(Math.clamp(swing, 0.0, 1.0)));
        pose[Channel.HAND.at() + 1] += 3 * how;
        pose[Channel.HAND.at() + 2] += 5 * how;
        pose[Channel.BLADE.at() + 1] -= 60 * how;
        pose[Channel.TURN.at() + 1] -= 14 * how;
        pose[Channel.VIEW_HAND.at()] -= 0.16 * how;
        pose[Channel.VIEW_HAND.at() + 1] += 0.08 * how;
        pose[Channel.VIEW_HAND.at() + 2] += 0.14 * how;
        pose[Channel.VIEW_BLADE.at() + 1] -= 45 * how;
    }

    private double[] standing(double now) {
        double partial = Math.clamp(now - ticked, 0.0, 1.0);
        double[] pose =
                mix(
                        set.ready(),
                        set.fight(),
                        smooth(fightBefore + (fight - fightBefore) * partial));
        pose = mix(pose, set.sprint(), smooth(sprintBefore + (sprint - sprintBefore) * partial));
        // Breathing.
        double breath = Math.sin(now * 0.09);
        pose[Channel.HIPS.at() + 1] += 0.12 * breath;
        pose[Channel.HAND.at() + 1] += 0.3 * breath;
        pose[Channel.OTHER_HAND.at() + 1] += 0.3 * breath;
        pose[Channel.BLADE.at() + 1] += 1.2 * breath;
        pose[Channel.VIEW_HAND.at() + 1] += 0.004 * breath;
        pose[Channel.VIEW_BLADE.at() + 1] += 0.6 * breath;
        return pose;
    }

    private void change(double now, double ticks, Runnable to) {
        if (set == null) {
            to.run();
            return;
        }
        double little = 0.1;
        double[] was = at(now);
        double[] before = at(Math.max(changed, now - little));
        double passed = now - Math.max(changed, now - little);
        to.run();
        double[] is = aimed(now);
        double[] next = aimed(now + little);
        fading = Math.max(0.5, ticks);
        changed = now;
        for (int i = 0; i < was.length; i++) {
            offset[i] = was[i] - is[i];
            double pace =
                    (passed <= 0 ? 0 : (was[i] - before[i]) / passed) - (next[i] - is[i]) / little;
            // Kept within what the way left can take, or it would swing over.
            double most = 2.5 * Math.abs(offset[i]) / fading;
            speed[i] = Math.clamp(pace, -most, most);
        }
    }

    private static double[] mix(double[] a, double[] b, double part) {
        double[] pose = a.clone();
        for (int i = 0; i < pose.length; i++) {
            pose[i] += (b[i] - a[i]) * part;
        }
        return pose;
    }

    private static double smooth(double p) {
        return p * p * (3 - 2 * p);
    }
}
