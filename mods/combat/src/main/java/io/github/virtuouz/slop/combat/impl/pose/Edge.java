package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.combat.impl.pose.Track.Key;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.DoubleStream;
import org.joml.Vector3f;

/**
 * Which side of a weapon leads. A weapon's picture runs from the grip at the lower left to the tip
 * at the upper right, and what strikes is on its lower right side: a hammer's face, a curved
 * blade's edge.
 *
 * <p>So a drawn movement only says where the weapon points. The side that strikes goes ahead in
 * every swing, and the wrist turns it over in between. Counts in x to the main hand's side, y up
 * and z back.
 */
public final class Edge {
    /** Where the striking side points while nothing is struck: away from the body. */
    private static final Vector3f AWAY = new Vector3f(0, 0, -1);

    // Turned by less than this, the side is right by itself between two keys.
    private static final double LITTLE = Math.toRadians(75);
    // From here on it could be turned over either way.
    private static final double OVER = Math.toRadians(130);
    // A blade that moved less than this since the last key bounces, and its side stays: the cosine.
    private static final float BOUNCE = 0.93F;
    private static final int STEPS = 6;
    private static final double[] STRIKE = {0, 0.2, 0.4, 0.6, 0.8, 1};
    // How far ahead one looks for the way a strike goes, in parts of it.
    private static final double AHEAD = 0.06;

    /** A weapon among a pose's numbers. */
    private record Weapon(Channel blade, Channel flat, int hand) {}

    private static final List<Weapon> WEAPONS =
            List.of(
                    new Weapon(Channel.BLADE, Channel.FLAT, 1),
                    new Weapon(Channel.OTHER_BLADE, Channel.OTHER_FLAT, -1),
                    new Weapon(Channel.VIEW_BLADE, Channel.VIEW_FLAT, 1),
                    new Weapon(Channel.VIEW_OTHER_BLADE, Channel.VIEW_OTHER_FLAT, -1));

    private Edge() {}

    /**
     * Where the striking side points.
     *
     * @param flat where the picture's front faces
     */
    public static Vector3f of(Vector3f blade, Vector3f flat) {
        return new Vector3f(blade).cross(flat).normalize();
    }

    /**
     * Poses are mirrored for a left hand, but the picture in it isn't: to lead with the same side,
     * it shows its back.
     */
    static Vector3f inHand(Vector3f flat, int side) {
        return side < 0 ? flat.negate() : flat;
    }

    /**
     * A still pose whose blade points elsewhere than in the pose it comes from keeps the striking
     * side where it was.
     *
     * @param given what the pose says itself
     */
    static void keep(double[] pose, double[] from, Map<Channel, double[]> given) {
        for (Weapon weapon : WEAPONS) {
            if (given.containsKey(weapon.blade) && !given.containsKey(weapon.flat)) {
                Vector3f edge = in(from, weapon);
                write(pose, weapon.flat.at(), flat(blade(pose, weapon), edge, weapon.hand));
            }
        }
    }

    /**
     * Gives an attack the flat sides with which the striking side leads, where the file doesn't say
     * them.
     *
     * @param rest the stance
     * @param first whether it begins in the stance, and not where another attack ended
     */
    static List<Key> lead(List<Key> keys, double[] rest, boolean first) {
        TreeMap<Double, Map<Channel, double[]>> all = new TreeMap<>();
        for (Key key : keys) {
            all.put(key.at(), new EnumMap<>(Channel.class));
            all.get(key.at()).putAll(key.pose());
        }
        Track path = new Track(keys, rest);
        for (Weapon weapon : WEAPONS) {
            if (keys.stream().noneMatch(key -> key.pose().containsKey(weapon.flat))) {
                double[] times =
                        keys.stream()
                                .filter(key -> key.pose().containsKey(weapon.blade))
                                .mapToDouble(Key::at)
                                .toArray();
                if (times.length > 0) {
                    // A strike's way may bend between its keys.
                    times =
                            DoubleStream.concat(DoubleStream.of(times), DoubleStream.of(STRIKE))
                                    .sorted()
                                    .distinct()
                                    .toArray();
                    lead(all, path, times, weapon, first ? in(rest, weapon) : AWAY);
                }
            }
        }
        List<Key> led = new ArrayList<>();
        all.forEach((at, pose) -> led.add(new Key(at, pose)));
        return led;
    }

    private static void lead(
            TreeMap<Double, Map<Channel, double[]>> keys,
            Track path,
            double[] times,
            Weapon weapon,
            Vector3f start) {
        Vector3f last = null;
        for (int i = 0; i < times.length; i++) {
            double time = times[i];
            Vector3f blade = blade(path.at(time), weapon);
            Vector3f edge = new Vector3f(last == null ? start : last);
            if (time >= Track.END) {
                edge.set(AWAY);
            } else if (time > Track.PRESSED) {
                Vector3f way = way(path, times, i, weapon, blade);
                if (way.lengthSquared() > 1.0E-4F) {
                    edge = way;
                }
            }
            edge = square(edge, blade);
            if (last != null) {
                turnOver(keys, path, weapon, times[i - 1], last, time, edge);
            }
            put(keys, time, weapon, flat(blade, edge, weapon.hand));
            last = edge;
        }
    }

    /** The way the blade goes at one of its keys, or nothing where it doesn't. */
    private static Vector3f way(Track path, double[] times, int i, Weapon weapon, Vector3f blade) {
        double time = times[i];
        if (time < Track.START) {
            // Drawn back it is turned already the way it will go.
            return blade(path.at(2 * AHEAD), weapon).sub(blade(path.at(Track.START), weapon));
        }
        if (time <= Track.HIT) {
            // It stands still as it begins, which says nothing about the way.
            double from = time == Track.START ? time : time - AHEAD;
            return blade(path.at(time + 2 * AHEAD), weapon).sub(blade(path.at(from), weapon));
        }
        Vector3f before = blade(path.at(times[i - 1]), weapon);
        return before.dot(blade) > BOUNCE ? new Vector3f() : new Vector3f(blade).sub(before);
    }

    /** Between two keys the wrist turns, with the striking side up where it can go either way. */
    private static void turnOver(
            TreeMap<Double, Map<Channel, double[]>> keys,
            Track path,
            Weapon weapon,
            double from,
            Vector3f edge,
            double to,
            Vector3f goal) {
        Vector3f[] blades = new Vector3f[STEPS + 1];
        Vector3f[] carried = new Vector3f[STEPS + 1];
        carried[0] = edge;
        for (int i = 1; i <= STEPS; i++) {
            blades[i] = blade(path.at(from + (to - from) * i / STEPS), weapon);
            carried[i] = square(new Vector3f(carried[i - 1]), blades[i]);
        }
        Vector3f end = carried[STEPS];
        double turn = Math.atan2(new Vector3f(end).cross(goal).dot(blades[STEPS]), end.dot(goal));
        if (Math.abs(turn) < LITTLE) {
            return;
        }
        int half = STEPS / 2;
        if (Math.abs(turn) > OVER) {
            boolean up = new Vector3f(blades[half]).cross(carried[half]).y >= 0;
            if (turn > 0 != up) {
                turn += up ? 2 * Math.PI : -2 * Math.PI;
            }
        }
        for (int i = 2; i <= STEPS - 2; i++) {
            float part = (float) i / STEPS;
            float angle = (float) turn * part * part * (3 - 2 * part);
            Vector3f turned = carried[i].rotateAxis(angle, blades[i].x, blades[i].y, blades[i].z);
            put(keys, from + (to - from) * part, weapon, flat(blades[i], turned, weapon.hand));
        }
    }

    private static void put(
            TreeMap<Double, Map<Channel, double[]>> keys, double at, Weapon weapon, double[] flat) {
        keys.computeIfAbsent(at, time -> new EnumMap<>(Channel.class)).put(weapon.flat, flat);
    }

    private static Vector3f in(double[] pose, Weapon weapon) {
        int at = weapon.flat.at();
        Vector3f flat = new Vector3f((float) pose[at], (float) pose[at + 1], (float) -pose[at + 2]);
        return of(blade(pose, weapon), flat.mul(weapon.hand));
    }

    private static Vector3f blade(double[] pose, Weapon weapon) {
        double aside = Math.toRadians(pose[weapon.blade.at()]);
        double up = Math.toRadians(pose[weapon.blade.at() + 1]);
        return new Vector3f(
                (float) (Math.sin(aside) * Math.cos(up)),
                (float) Math.sin(up),
                (float) (-Math.cos(aside) * Math.cos(up)));
    }

    private static double[] flat(Vector3f blade, Vector3f edge, int hand) {
        Vector3f flat = new Vector3f(edge).cross(blade).normalize(hand);
        return new double[] {flat.x, flat.y, -flat.z};
    }

    /** What of a direction is square to the blade. */
    private static Vector3f square(Vector3f direction, Vector3f blade) {
        Vector3f square = new Vector3f(direction).fma(-direction.dot(blade), blade);
        if (square.lengthSquared() < 1.0E-4F) {
            // Right along the blade: down is as good.
            square.set(0, -1, 0).fma(blade.y, blade);
        }
        return square.normalize();
    }

    private static void write(double[] pose, int at, double[] numbers) {
        System.arraycopy(numbers, 0, pose, at, numbers.length);
    }
}
