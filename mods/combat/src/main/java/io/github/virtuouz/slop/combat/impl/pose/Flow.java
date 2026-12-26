package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.combat.impl.pose.Track.Key;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * An attack as a part of one long movement: it comes out of the attack before it and goes over into
 * the one after it. What follows through after one hit is already what gathers for the next, so the
 * weapon only ever slows down, and doesn't stop.
 *
 * <p>Two attacks in a row have the same movement where they meet. Times are in ticks from the
 * swing's start.
 */
public final class Flow {
    // Keys closer than this to the one before are left out.
    private static final double CLOSE = 0.35;
    // How long the body stood still before the first attack, for all the curve knows.
    private static final double STILL = 4;

    /**
     * An attack that takes its time.
     *
     * @param hit when it hits, in ticks from its start
     * @param length how long it takes
     */
    public record Part(Track track, double hit, double length) {}

    private final Map<Channel, Curve> curves = new EnumMap<>(Channel.class);
    private final List<Edge> edges = new ArrayList<>();
    private final List<Forearm> forearms = new ArrayList<>();
    private final double[] rest;
    private final double[] lead = new double[Channel.SIZE];

    /**
     * @param before the attack that this one follows without a pause, or null
     * @param after the one that would follow, or null
     * @param stance how the body stands, if no attack is before
     * @param press how long before the swing it leaves that stance
     * @param weight the weapon's, 0 to 1
     */
    public Flow(
            @Nullable Part before,
            Part now,
            @Nullable Part after,
            double[] stance,
            double press,
            double weight) {
        rest = now.track.rest();
        double spun = 0;
        List<Key> keys = new ArrayList<>();
        if (before == null) {
            keys.add(whole(-press - STILL, stance));
            keys.add(whole(-press, stance));
        } else {
            spun = add(keys, before, -before.length, 0, spun);
        }
        spun = add(keys, now, 0, before == null ? press : 0, spun);
        if (after == null) {
            Key end = keys.getLast();
            keys.add(new Key(end.at() + STILL, end.pose()));
        } else {
            add(keys, after, now.length, 0, spun);
        }
        List<Way.Started> attacks = new ArrayList<>();
        if (before != null) {
            attacks.add(new Way.Started(before, -before.length));
        }
        attacks.add(new Way.Started(now, 0));
        if (after != null) {
            attacks.add(new Way.Started(after, now.length));
        }
        // One's own view goes other ways than the body does, and so has its own times.
        List<Key> others = Way.timed(keys, attacks, false, weight);
        List<Key> own = Way.timed(keys, attacks, true, weight);
        for (Channel channel : Channel.values()) {
            Curve curve = curve(channel.own() ? own : others, channel);
            if (curve != null) {
                curves.put(channel, curve);
            }
        }
        // From the ground up: the hips go first, and the weapon comes last.
        lead(Channel.FRONT_FOOT, 0.8 + 0.7 * weight);
        lead(Channel.REAR_FOOT, 0.8 + 0.7 * weight);
        lead(Channel.HIPS, 0.9 + 0.9 * weight);
        lead(Channel.TURN, 0.7 + 0.6 * weight);
        lead[Channel.TURN.at()] += 0.2 + 0.3 * weight;
        lead(Channel.SPIN, 0.5 + 0.5 * weight);
        lead(Channel.LEAN, 0.4 + 0.6 * weight);
        lead(Channel.HAND, 0.1 + 0.2 * weight);
        lead(Channel.OTHER_HAND, 0.1 + 0.2 * weight);
        lead(Channel.VIEW_HAND, 0.1 + 0.2 * weight);
        lead(Channel.VIEW_OTHER, 0.1 + 0.2 * weight);
        for (Weapon weapon : Weapon.ALL) {
            Curve blade = curves.get(weapon.blade());
            if (blade != null && !drawsFlat(weapon, before, now, after)) {
                Vector3f edge = weapon.edge(stance);
                Edge.Holds holds = time -> weapon.arm(drawn(time));
                edges.add(new Edge(weapon, blade, holds, edge, attacks));
            }
        }
        forearms.addAll(Forearm.all(curves, this::drawn, stance, before == null ? -press : -1.0E9));
    }

    private void lead(Channel channel, double ticks) {
        for (int i = 0; i < channel.size(); i++) {
            lead[channel.at() + i] = ticks;
        }
    }

    private static Key whole(double at, double[] pose) {
        Map<Channel, double[]> all = new EnumMap<>(Channel.class);
        for (Channel channel : Channel.values()) {
            double[] numbers = new double[channel.size()];
            System.arraycopy(pose, channel.at(), numbers, 0, numbers.length);
            all.put(channel, numbers);
        }
        return new Key(at, all);
    }

    /**
     * @param start when the attack starts
     * @param press how long before that it leaves the stance, if it does
     * @param spun how far the attacks before it have turned the whole body, in whole turns
     * @return the same with this one
     */
    private static double add(List<Key> keys, Part part, double start, double press, double spun) {
        double turned = 0;
        for (Key key : part.track.keys()) {
            // What is there before it is the stance, or where the last attack goes.
            if (key.at() > Track.PRESSED) {
                double at = start + Strike.tick(key.at(), press, part.hit, part.length);
                Map<Channel, double[]> pose = key.pose();
                double[] spin = pose.get(Channel.SPIN);
                if (spin != null) {
                    turned = spin[0];
                    pose = new EnumMap<>(pose);
                    pose.put(Channel.SPIN, new double[] {spun + turned});
                }
                keys.add(new Key(at, pose));
            }
        }
        return spun + 360 * Math.rint(turned / 360);
    }

    @Nullable
    private Curve curve(List<Key> keys, Channel channel) {
        List<Double> times = new ArrayList<>();
        List<double[]> points = new ArrayList<>();
        for (Key key : keys) {
            double[] point = key.pose().get(channel);
            if (point == null) {
                continue;
            }
            // Of an attack's gathering that has no time left, only the end counts.
            while (!times.isEmpty() && key.at() < times.getLast() + CLOSE) {
                times.removeLast();
                points.removeLast();
            }
            times.add(key.at());
            points.add(point);
        }
        if (times.isEmpty()) {
            return null;
        }
        return new Curve(
                times.stream().mapToDouble(Double::doubleValue).toArray(),
                points.toArray(double[][]::new));
    }

    private static boolean drawsFlat(Weapon weapon, Part before, Part now, Part after) {
        for (Part part : new Part[] {before, now, after}) {
            if (part != null
                    && part.track.keys().stream()
                            .anyMatch(key -> key.pose().containsKey(weapon.flat()))) {
                return true;
            }
        }
        return false;
    }

    /** All numbers of the pose at one time. */
    public double[] at(double time) {
        double[] pose = drawn(time);
        for (Edge edge : edges) {
            edge.write(time, pose);
        }
        for (Forearm forearm : forearms) {
            forearm.write(time, pose);
        }
        return pose;
    }

    /** The same without the weapons' sides and the arms in one's own view. */
    private double[] drawn(double time) {
        double[] pose = rest.clone();
        curves.forEach((channel, curve) -> {
            for (int i = 0; i < channel.size(); i++) {
                pose[channel.at() + i] = curve.at(time + lead[channel.at() + i], i);
            }
        });
        Forearm.keepHold(pose, rest);
        return pose;
    }
}
