package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.combat.impl.pose.Flow.Part;
import io.github.virtuouz.slop.combat.impl.pose.Track.Key;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import org.joml.Vector3f;

/**
 * When a weapon is where. An attack's keys say where it goes, and how far that is says when, so
 * that it never waits: a strike gets faster until it hits, flies on from that speed, and on the way
 * to the next strike the weapon slows and gathers in one, a heavy one less than a light one.
 */
final class Way {
    // How much slower the middle between two strikes is, for no weight and for the heaviest.
    private static final double LIGHT = 0.45;
    private static final double HEAVY = 0.25;
    // How fast a strike begins and how fast the weapon still is where it is caught, against the
    // hit.
    private static final double BEGIN = 0.45;
    private static final double CAUGHT = 0.35;
    // How much of that first speed turning straight back takes from the heaviest weapon.
    private static final double BACK = 0.9;
    // The parts of the time after a hit that flying on may take.
    private static final double SHORT = 0.12;
    private static final double LONG = 0.4;
    private static final int STEPS = 40;

    /** An attack and when it starts. */
    record Started(Part part, double start) {
        double strike() {
            return start + Strike.windUp(part.hit());
        }

        double hit() {
            return start + part.hit();
        }

        boolean strikes(double time) {
            return time >= strike() && time <= hit() + 0.5;
        }

        double caught() {
            return start + Strike.tick(Strike.CAUGHT, 0, part.hit(), part.length());
        }
    }

    private final List<Key> keys;
    private final boolean own;
    // What time a key had, and what it has instead.
    private final List<double[]> times = new ArrayList<>();

    private Way(List<Key> keys, boolean own) {
        this.keys = keys;
        this.own = own;
    }

    /**
     * @param keys all of some attacks, in the order of their times
     * @param own whether it is about one's own view
     * @return the same keys at other times
     */
    static List<Key> timed(List<Key> keys, List<Started> attacks, boolean own, double weight) {
        Way way = new Way(keys, own);
        double dip = LIGHT + (HEAVY - LIGHT) * weight;
        for (int i = 0; i < attacks.size(); i++) {
            Started attack = attacks.get(i);
            double strike = attack.strike();
            double hit = attack.hit();
            double far = way.far(strike, hit);
            double begin = BEGIN * way.goesOn(strike, 1 - BACK * weight);
            DoubleUnaryOperator faster = part -> begin + (1 - begin) * part;
            way.lay(strike, hit, strike, hit, faster);
            // As fast after the hit as at it.
            DoubleUnaryOperator slower = part -> 1 - (1 - CAUGHT) * part;
            double on =
                    way.far(hit, attack.caught())
                            / Math.max(far, 1.0E-3)
                            * (hit - strike)
                            * after(1, slower)
                            / after(1, faster);
            double left = attack.part.length() - attack.part.hit();
            double caught = hit + Math.clamp(on, SHORT * left, LONG * left);
            way.lay(hit, attack.caught(), hit, caught, slower);
            if (i + 1 < attacks.size()) {
                double next = attacks.get(i + 1).strike();
                way.lay(
                        attack.caught(),
                        next,
                        caught,
                        next,
                        part -> 1 - dip * Math.pow(Math.sin(Math.PI * part), 2));
            }
        }
        List<Key> timed = new ArrayList<>();
        for (Key key : keys) {
            timed.add(new Key(way.now(key.at()), key.pose()));
        }
        return timed;
    }

    private double now(double at) {
        if (at <= times.getFirst()[0] || at >= times.getLast()[0]) {
            return at;
        }
        int i = 0;
        while (at >= times.get(i + 1)[0]) {
            i++;
        }
        double[] a = times.get(i);
        double[] b = times.get(i + 1);
        return a[1] + (b[1] - a[1]) * (at - a[0]) / (b[0] - a[0]);
    }

    /**
     * How much of its speed a weapon keeps at a time: all of it if it goes on or around a corner
     * there, and the less the more it turns back.
     *
     * @param least what is left if it turns straight back
     */
    private double goesOn(double time, double least) {
        Channel channel = Weapon.ALL.get(own ? 2 : 0).blade();
        Vector3f before = null;
        Vector3f there = null;
        for (Key key : keys) {
            double[] blade = key.pose().get(channel);
            if (blade == null) {
                continue;
            }
            Vector3f at = pointing(blade, key.at());
            if (key.at() < time - 1.0E-6) {
                before = at;
            } else if (there == null) {
                there = at;
            } else if (before == null) {
                break;
            } else {
                Vector3f in = Weapon.square(before, there).negate();
                double turn = in.dot(Weapon.square(at, there));
                return Math.clamp(2 * (1 + turn), least, 1.0);
            }
        }
        return 1;
    }

    /** Where a blade points, with how far the whole body has turned by then. */
    private Vector3f pointing(double[] blade, double time) {
        Vector3f at = new Vector3f((float) blade[0], (float) blade[1], (float) blade[2]);
        // The own view stays where it is.
        return own ? at : at.rotateY((float) Math.toRadians(spin(time)));
    }

    private double spin(double time) {
        Key last = null;
        for (Key key : keys) {
            double[] spin = key.pose().get(Channel.SPIN);
            if (spin == null) {
                continue;
            }
            if (key.at() >= time) {
                if (last == null) {
                    return spin[0];
                }
                double was = last.pose().get(Channel.SPIN)[0];
                return was + (spin[0] - was) * (time - last.at()) / (key.at() - last.at());
            }
            last = key;
        }
        return last == null ? 0 : last.pose().get(Channel.SPIN)[0];
    }

    /** How far the weapon turns in a time, in radians. A pair's count together. */
    private double far(double from, double to) {
        List<double[]> ways = ways(from, to);
        return ways.isEmpty() ? 0 : ways.getLast()[1];
    }

    /** The times of the keys that say where the weapon points, and how far it has come by then. */
    private List<double[]> ways(double from, double to) {
        List<double[]> ways = new ArrayList<>();
        Vector3f[] was = new Vector3f[2];
        double way = 0;
        for (Key key : keys) {
            if (key.at() < from - 1.0E-6 || key.at() > to + 1.0E-6) {
                continue;
            }
            boolean says = false;
            for (int i = 0; i < 2; i++) {
                double[] blade = key.pose().get(Weapon.ALL.get(own ? 2 + i : i).blade());
                if (blade != null) {
                    says = true;
                    Vector3f at = pointing(blade, key.at());
                    way += was[i] == null ? 0 : at.angle(was[i]);
                    was[i] = at;
                }
            }
            if (says) {
                ways.add(new double[] {key.at(), way});
            }
        }
        return ways;
    }

    /**
     * @param pace how fast the weapon is at a part of the way, against its fastest
     */
    private void lay(double from, double to, double start, double end, DoubleUnaryOperator pace) {
        put(from, start);
        List<double[]> ways = ways(from, to);
        double far = ways.isEmpty() ? 0 : ways.getLast()[1];
        double whole = after(1, pace);
        for (double[] way : ways) {
            if (far > 1.0E-3 && way[0] > from + 1.0E-6 && way[0] < to - 1.0E-6) {
                put(way[0], start + (end - start) * after(way[1] / far, pace) / whole);
            }
        }
        put(to, end);
    }

    private void put(double was, double is) {
        if (times.isEmpty() || was > times.getLast()[0] + 1.0E-6) {
            times.add(new double[] {was, is});
        }
    }

    /** How long a part of the way takes. */
    private static double after(double way, DoubleUnaryOperator pace) {
        double time = 0;
        for (int i = 0; i < STEPS; i++) {
            time += way / STEPS / pace.applyAsDouble(way * (i + 0.5) / STEPS);
        }
        return time;
    }
}
