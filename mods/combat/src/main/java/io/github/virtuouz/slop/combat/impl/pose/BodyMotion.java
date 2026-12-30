package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet.Hands;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * What one player's body is doing with a weapon that has drawn animations: standing with it,
 * drawing it back, swinging or blocking. Attacks that follow each other are one movement, see
 * {@link Flow}. Whatever else begins goes on from the pose the body is in and from how fast it
 * moves, so nothing jumps and nothing stops short. Times are in ticks.
 */
public final class BodyMotion {
    /** How long a body stays ready to fight after the last blow. */
    public static final double FIGHT = 100;

    /** How long a pressed key takes to draw the weapon back for a light attack. */
    private static final double PRESS = 2;

    // A held heavy attack is wound up this far. The rest is its last heave.
    private static final double HELD = -0.25;

    private static final double BLEND = 2.5;
    // How long a weapon of so much weight takes to come up into a block past its own arm.
    private static final double OVER = 5;
    private static final double HEAVY = 0.5;
    private static final double SEAM = 5;
    private static final double ARMS = 5;
    private static final double EVEN = 3;
    // How long the weapon waits, drawn back, for an attack that was asked for.
    private static final double WAITS = 3;
    // How long the swing left over from the last attack takes to run out.
    private static final double RECOVER = 11;
    // A perfect block's jolt is over after this.
    private static final double JOLT = 6;
    // How long what a weapon hits stops it, light and heavy, and when it has caught up again.
    private static final double LIGHT_STOP = 0.58;
    private static final double HEAVY_STOP = 1.05;
    private static final double BITTEN = 4;
    // A combo comes around again, for everybody with such a weapon, and a movement takes a while to
    // work out. Those that nobody used for longest are forgotten. Several threads use it.
    private static final int KEPT = 256;
    private static final Map<Planned, Flow> FLOWS =
            new LinkedHashMap<>(KEPT, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Planned, Flow> eldest) {
                    return size() > KEPT;
                }
            };
    // Two moments this far apart tell a speed.
    private static final double LITTLE = 0.05;

    /**
     * One attack that takes its time.
     *
     * @param hands which hands strike, if it is a light one
     * @param step its place among the attacks of the same hands
     * @param way which of the ways it can go
     * @param hit when it hits, in ticks from its start
     * @param length how long it takes
     */
    public record Blow(
            Hands hands, int step, StepWay way, boolean heavy, double hit, double length) {
        public Blow(Hands hands, int step, boolean heavy, double hit, double length) {
            this(hands, step, StepWay.NONE, heavy, hit, length);
        }

        /**
         * Whether it is the same one, however long it takes and wherever it goes: until it begins,
         * the player may change their mind about that.
         */
        boolean is(@Nullable Blow other) {
            return other != null
                    && hands == other.hands
                    && step == other.step
                    && heavy == other.heavy;
        }
    }

    /** What a {@link Flow} is made of. */
    private record Planned(
            AnimationSet set,
            @Nullable Blow before,
            Blow attack,
            @Nullable Blow after,
            double press) {
        /** Takes some milliseconds the first time. Others don't have to wait for it meanwhile. */
        Flow flow() {
            synchronized (FLOWS) {
                Flow known = FLOWS.get(this);
                if (known != null) {
                    return known;
                }
            }
            Flow flow =
                    new Flow(
                            part(set, before),
                            part(set, attack),
                            part(set, after),
                            set.fight(),
                            press,
                            set.weight());
            synchronized (FLOWS) {
                FLOWS.put(this, flow);
            }
            return flow;
        }
    }

    private enum Doing {
        STANDING,
        PRESSING,
        HOLDING,
        SWINGING,
        BLOCKING
    }

    @Nullable private AnimationSet set;
    private Doing doing = Doing.STANDING;
    // The attack that is drawn back or swung, and the one that follows if the player goes on.
    private Flow flow;
    private Blow blow;
    // The one it goes on from, if it doesn't come out of the stance.
    @Nullable private Blow last;
    @Nullable private Blow next;
    // Whether the player has already asked for that one.
    private boolean goesOn;
    private double start;
    // How long before its start it left the stance.
    private double press;
    // How far ahead of its clock the attack was, how much faster it ran, when, and until when.
    private double ahead;
    private double faster;
    private double uneven;
    private double evened = 1;
    private double bitten = -1.0E9;
    private double pause;
    private double perfectAt = -1.0E9;

    // How much the body stands ready to fight, and carries the weapon as in a sprint.
    private double fightUntil = -1.0E9;
    private double fight;
    private double fightBefore;
    private double sprint;
    private double sprintBefore;
    private double ticked;

    private boolean own = true;
    @Nullable private Locomotion.Loop loop;
    private Gait gait;

    public boolean contextual() {
        return loop != null;
    }

    /** Follow the feet beneath a move. Never start a new flow for a stride. */
    public void carry(double now, Gait feet, @Nullable Locomotion.Loop next, boolean air) {
        gait = feet;
        if (next == loop) return;
        if (doing == Doing.STANDING || doing == Doing.BLOCKING) {
            change(now, air ? 2 : 3, () -> loop = next);
        } else loop = next;
    }

    private double[] blockPose() {
        return loop == null ? set.block() : loop.block();
    }

    private double[] perfectPose() {
        return loop == null ? set.perfect() : loop.perfect();
    }

    // What is left of the pose and the speed that the last change found, still fading.
    @Nullable private Leftover leftover;

    /** Whether somebody looks through these eyes. If not, no work goes into the arms they'd see. */
    public void eyes(boolean own) {
        this.own = own;
    }

    /** Another weapon, or null for one without drawn animations. */
    public void use(double now, @Nullable AnimationSet next) {
        if (next == set) {
            return;
        }
        if (set == null || next == null) {
            loop = null;
            set = next;
            doing = Doing.STANDING;
            leftover = null;
            return;
        }
        change(
                now,
                4,
                () -> {
                    loop = null;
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
     * @param light the light attack that letting go would start
     * @param heavy the heavy one that holding on becomes, or null
     * @param holdTicks after how long it does
     */
    public void hold(double now, double since, Blow light, @Nullable Blow heavy, double holdTicks) {
        if (set == null) {
            return;
        }
        fight(now);
        if (heavy != null && now - since >= PRESS) {
            if (doing != Doing.HOLDING) {
                // The swing starts a tick before holdTicks have passed on this clock.
                double left = Math.max(1, holdTicks - 1 - (now - since));
                change(
                        now,
                        4,
                        () -> {
                            doing = Doing.HOLDING;
                            begin(now + left, heavy, null, left);
                        });
            }
        } else if (doing == Doing.SWINGING && light.is(next) && now <= end() + 1) {
            if (!goesOn) {
                double was = time(now);
                double pace = pace(now);
                goesOn = true;
                even(now, was, pace, EVEN);
            }
        } else if (doing != Doing.PRESSING && doing != Doing.HOLDING) {
            change(
                    now,
                    // Whoever stands still moves at once, and a swing that runs out goes over.
                    doing == Doing.STANDING && leftover == null
                            ? PRESS + 1
                            : PRESS + Math.min(BLEND, light.hit() * 0.8),
                    () -> {
                        doing = Doing.PRESSING;
                        // Some of it shows in the very tick of the press.
                        begin(since - 1 + PRESS, light, null, PRESS);
                    });
        }
    }

    /** An attack that comes out of the stance. */
    private void begin(double now, Blow attack, @Nullable Blow after, double before) {
        flow = flow(null, attack, after, before);
        last = null;
        blow = attack;
        next = after;
        goesOn = false;
        start = now;
        press = before;
        ahead = 0;
        faster = 0;
        bitten = -1.0E9;
    }

    private Flow flow(@Nullable Blow before, Blow attack, @Nullable Blow after, double press) {
        return new Planned(set, before, attack, after, press).flow();
    }

    /**
     * Works out how a weapon's attacks move before the first of them is asked for, as that takes
     * too long for the thread that draws. May run on any thread.
     *
     * @param combo the light attacks in their order, each in all the ways it can go
     * @param heavy the heavy one, or null
     * @param holdTicks how long the key is held for it
     */
    public static void prepare(
            AnimationSet set, List<List<Blow>> combo, @Nullable Blow heavy, double holdTicks) {
        int count = combo.size();
        // The first one comes out of the stance, and so does any other that is asked for late.
        for (int i = 0; i < count; i++) {
            for (Blow attack : combo.get(i)) {
                new Planned(set, null, attack, null, PRESS).flow();
                for (Blow after : combo.get((i + 1) % count)) {
                    new Planned(set, null, attack, after, PRESS).flow();
                }
            }
        }
        for (int i = 0; i < count; i++) {
            for (Blow before : combo.get((i + count - 1) % count)) {
                for (Blow attack : combo.get(i)) {
                    for (Blow after : combo.get((i + 1) % count)) {
                        new Planned(set, before, attack, after, 0).flow();
                    }
                }
            }
        }
        if (heavy != null) {
            new Planned(set, null, heavy, null, Math.max(1, holdTicks - 1 - PRESS)).flow();
        }
    }

    @Nullable
    private static Flow.Part part(AnimationSet set, @Nullable Blow attack) {
        if (attack == null) {
            return null;
        }
        Track track =
                attack.heavy()
                        ? set.heavy(attack.way())
                        : set.light(attack.hands(), attack.step(), attack.way());
        return new Flow.Part(track, attack.hit(), attack.length());
    }

    /** The key let go without becoming an attack. */
    public void release(double now) {
        goesOn = false;
        if (doing == Doing.PRESSING || doing == Doing.HOLDING) {
            stand(now, 5);
        }
    }

    /**
     * An attack begins.
     *
     * @param after the one that would follow it, or null
     */
    public void swing(double now, Blow attack, @Nullable Blow after) {
        if (set == null) {
            return;
        }
        fight(now);
        if (doing == Doing.SWINGING && attack.is(next) && now <= end() + 1) {
            // The movement goes on. Its clock is off by less than a tick, which evens out, as does
            // the little that is known better now about what comes later.
            double was = time(now) - blow.length();
            double pace = pace(now);
            change(
                    now,
                    SEAM,
                    () -> {
                        flow = flow(blow, attack, after, 0);
                        last = blow;
                        blow = attack;
                        next = after;
                        goesOn = false;
                        start = now;
                        bitten = -1.0E9;
                        even(now, was, pace, toStrike());
                    });
        } else if ((doing == Doing.PRESSING || doing == Doing.HOLDING) && attack.is(blow)) {
            double was = time(now);
            double pace = pace(now);
            change(
                    now,
                    leftover == null ? SEAM : Math.max(SEAM, leftover.until() - now),
                    () -> {
                        begin(now, attack, after, press);
                        doing = Doing.SWINGING;
                        even(now, was, pace, toStrike());
                    });
        } else {
            change(
                    now,
                    Math.min(BLEND, attack.hit() * 0.8),
                    () -> {
                        doing = Doing.SWINGING;
                        begin(now, attack, after, PRESS);
                        even(now, -PRESS, 1, toStrike());
                    });
        }
        doing = Doing.SWINGING;
    }

    /**
     * The clock goes on from a time and a pace that it had, and is right again after some ticks.
     */
    private void even(double now, double was, double pace, double ticks) {
        ahead = 0;
        faster = 0;
        double right = time(now);
        double usual = pace(now);
        ahead = was - right;
        faster = pace - usual;
        uneven = now;
        evened = ticks;
    }

    /** How long the clock may be wrong as an attack begins: the hit is on time. */
    private double toStrike() {
        return Math.max(Strike.windUp(blow.hit()), Math.min(BLEND, blow.hit()));
    }

    private double pace(double now) {
        return (time(now + LITTLE) - time(now)) / LITTLE;
    }

    /** Where in its {@link Flow} the attack is. */
    private double time(double now) {
        double t = now - start;
        if (doing == Doing.SWINGING) {
            double u = (now - uneven) / evened;
            // It doesn't strike before the next one really begins. While nobody has asked for that
            // yet, it only drifts on toward it.
            double time = atMost(t, blow.length() + (goesOn ? 0.5 : -0.3), 0.6);
            if (u >= 0 && u < 1) {
                time += ahead * Leftover.place(u) + faster * Leftover.pace(u) * evened;
            }
            return time;
        }
        // Drawn back so far, and waiting there.
        double most =
                doing == Doing.HOLDING
                        ? Strike.tick(HELD, press, blow.hit(), blow.length())
                        : Strike.windUp(blow.hit()) / 2;
        return atMost(t, most, 0.3);
    }

    /** Goes up to {@code most} without ever stopping short. */
    private static double atMost(double t, double most, double soft) {
        return most - soft * Math.log1p(Math.exp((most - t) / soft));
    }

    /**
     * What the weapon hit stops it for a moment.
     *
     * @param amount 0 not at all, 1 fully
     */
    public void bite(double now, double amount) {
        if (doing == Doing.SWINGING) {
            bitten = now;
            pause = amount * (blow.heavy() ? HEAVY_STOP : LIGHT_STOP);
        }
    }

    /** The running swing turned out to be another one. */
    public void correct(double now, Blow attack, @Nullable Blow after) {
        if (set == null
                || doing != Doing.SWINGING
                || attack.is(blow)
                        && attack.way() == blow.way()
                        && Math.abs(attack.length() - blow.length()) < 0.01) {
            return;
        }
        change(
                now,
                BLEND,
                () -> {
                    flow = flow(last, attack, after, press);
                    blow = attack;
                    next = after;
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
            // A light weapon is out of the arm's way at once. A heavy one goes over the arm.
            boolean over = own && set.weight() >= HEAVY && Leftover.passes(pose(now), blockPose());
            change(now, over ? OVER : BLEND, over, () -> doing = Doing.BLOCKING);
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
        if (doing == Doing.SWINGING) {
            if (now > end() + 1.0E-6) {
                // What is left of the swing runs out, unless something follows.
                stand(end(), RECOVER);
            }
        }
        return pose(now);
    }

    /** Until when the next attack may follow without a pause. */
    private double end() {
        return start + blow.length() + (goesOn ? WAITS : 0);
    }

    private double[] pose(double now) {
        double since = now - bitten;
        if (doing == Doing.SWINGING && pause > 0 && since > 0 && since < BITTEN) {
            now -=
                    since <= pause
                            ? since
                            : pause * Leftover.place((since - pause) / (BITTEN - pause));
        }
        double[] pose = aimed(now);
        if (leftover != null) {
            leftover.add(pose, now);
        }
        return pose;
    }

    /** The pose of what the body is doing, without what is left of the last one. */
    private double[] aimed(double now) {
        return switch (doing) {
            case STANDING -> standing(now);
            case PRESSING, HOLDING, SWINGING -> flow.at(time(now));
            case BLOCKING -> {
                double t = now - perfectAt;
                yield t >= 0 && t < JOLT
                        ? mix(blockPose(), perfectPose(), Math.min(t / 0.6, 1) * jolt(t))
                        : blockPose().clone();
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
        // Quicker there than back, as in the game, but without its jerk as it begins.
        double how = smooth(Math.sin(Math.PI * Math.pow(Math.clamp(swing, 0.0, 1.0), 0.7)));
        pose[Channel.HAND.at() + 1] += 3 * how;
        pose[Channel.HAND.at() + 2] += 5 * how;
        pose[Channel.TURN.at() + 1] -= 14 * how;
        pose[Channel.VIEW_HAND.at()] -= 0.16 * how;
        pose[Channel.VIEW_HAND.at() + 1] += 0.08 * how;
        pose[Channel.VIEW_HAND.at() + 2] += 0.14 * how;
        turn(pose, -60 * how, -45 * how);
    }

    /** Turns the main hand's weapon up, as others see it and in the own view, in degrees. */
    private static void turn(double[] pose, double up, double viewUp) {
        for (Weapon weapon : Weapon.ALL) {
            if (weapon.hand() > 0) {
                weapon.turn(pose, 0, weapon.blade() == Channel.BLADE ? up : viewUp);
            }
        }
    }

    private double[] standing(double now) {
        double partial = Math.clamp(now - ticked, 0.0, 1.0);
        if (loop != null)
            return loop.at(
                    now,
                    gait.phase(partial),
                    gait.amplitude(partial),
                    smooth(fightBefore + (fight - fightBefore) * partial));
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
        pose[Channel.VIEW_HAND.at() + 1] += 0.004 * breath;
        turn(pose, 1.2 * breath, 0.6 * breath);
        return pose;
    }

    private void change(double now, double ticks, Runnable to) {
        change(now, ticks, false, to);
    }

    /**
     * @param over whether a weapon goes over the arm that is in its way
     */
    private void change(double now, double ticks, boolean over, Runnable to) {
        if (set == null) {
            to.run();
            return;
        }
        double[][] was = {pose(now), pose(now + LITTLE), pose(now + 2 * LITTLE)};
        to.run();
        double[][] is = {aimed(now), aimed(now + LITTLE), aimed(now + 2 * LITTLE)};
        double whole = Math.max(0.5, ticks);
        // An arm that has no strike to be in time for may settle after its weapon.
        boolean strikes = doing == Doing.PRESSING || doing == Doing.SWINGING;
        double arms = strikes ? whole : Math.max(whole, ARMS);
        leftover = new Leftover(was, is, LITTLE, now, whole, arms, own ? this::aimed : null, over);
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
