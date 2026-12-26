package io.github.virtuouz.slop.combat.impl.pose;

import java.util.List;
import java.util.Map;

/**
 * One attack drawn as key poses. Its time is told by the attack and not by a clock: -1 is the key
 * pressed, 0 the strike's start, 1 its hit and 2 its end. {@link Flow} makes the movement of it.
 *
 * @param keys in the order of their times
 * @param rest the pose of whatever no key mentions
 */
public record Track(List<Key> keys, double[] rest) {
    public static final double PRESSED = -1;
    public static final double START = 0;
    public static final double HIT = 1;
    public static final double END = 2;

    /** Some numbers of a pose at one time. What a key leaves out goes on between its neighbors. */
    public record Key(double at, Map<Channel, double[]> pose) {}
}
