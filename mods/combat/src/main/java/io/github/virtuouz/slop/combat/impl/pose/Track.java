package io.github.virtuouz.slop.combat.impl.pose;

import java.util.List;
import java.util.Map;

/**
 * A movement drawn as key poses. Its time is told by the attack and not by a clock: -1 is the key
 * pressed, 0 the swing's start, 1 its hit and 2 its end. So it fits every attack speed, and a
 * weapon passes the enemy exactly when it hits.
 */
public final class Track {
    public static final double PRESSED = -1;
    public static final double START = 0;
    public static final double HIT = 1;
    public static final double END = 2;

    /** Some numbers of a pose at one time. What a key leaves out goes on between its neighbors. */
    public record Key(double at, Map<Channel, double[]> pose) {}

    private final double[] rest;
    private final double[][] times = new double[Channel.values().length][];
    private final double[][][] values = new double[Channel.values().length][][];

    /**
     * @param keys in the order of their times
     * @param rest the pose of whatever no key mentions
     */
    public Track(List<Key> keys, double[] rest) {
        this.rest = rest;
        for (Channel channel : Channel.values()) {
            List<Key> with = keys.stream().filter(key -> key.pose().containsKey(channel)).toList();
            times[channel.ordinal()] = with.stream().mapToDouble(Key::at).toArray();
            values[channel.ordinal()] =
                    with.stream().map(key -> key.pose().get(channel)).toArray(double[][]::new);
        }
    }

    /** All numbers of the pose at one time. */
    public double[] at(double time) {
        double[] pose = rest.clone();
        for (Channel channel : Channel.values()) {
            double[] at = times[channel.ordinal()];
            if (at.length > 0) {
                through(at, values[channel.ordinal()], time, pose, channel.at());
            }
        }
        return pose;
    }

    // Smoothly through every key, and never past it: a hand that is to stop doesn't swing over.
    private static void through(
            double[] at, double[][] values, double time, double[] pose, int from) {
        int last = at.length - 1;
        if (time <= at[0] || last == 0) {
            System.arraycopy(values[0], 0, pose, from, values[0].length);
            return;
        }
        if (time >= at[last]) {
            System.arraycopy(values[last], 0, pose, from, values[last].length);
            return;
        }
        int i = 0;
        while (time >= at[i + 1]) {
            i++;
        }
        double h = at[i + 1] - at[i];
        double u = (time - at[i]) / h;
        double u2 = u * u;
        double u3 = u2 * u;
        for (int n = 0; n < values[i].length; n++) {
            double a = values[i][n];
            double b = values[i + 1][n];
            double way = (b - a) / h;
            double in = i == 0 ? 0 : slope((a - values[i - 1][n]) / (at[i] - at[i - 1]), way);
            double out =
                    i + 1 == last
                            ? 0
                            : slope(way, (values[i + 2][n] - b) / (at[i + 2] - at[i + 1]));
            pose[from + n] =
                    (2 * u3 - 3 * u2 + 1) * a
                            + (u3 - 2 * u2 + u) * h * in
                            + (3 * u2 - 2 * u3) * b
                            + (u3 - u2) * h * out;
        }
    }

    private static double slope(double before, double after) {
        return before * after <= 0 ? 0 : 2 * before * after / (before + after);
    }
}
