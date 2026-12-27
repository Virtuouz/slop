package io.github.virtuouz.slop.mobaffixes.mob;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The reaction to a hit of a mob that walks: it is added to the walk, and only where it doesn't
 * move the feet. One for each mob, asked every frame. Times are in ticks.
 */
public final class Jolt {
    private static final Set<String> LEGS = Set.of("leg", "shin", "foot");
    // Carries the chest and often the legs too. Where it doesn't, they would come off at the hip.
    private static final String HIPS = "body";

    private final double blend;
    private double start;
    private double length;
    private double now;
    private boolean plays;
    private boolean added;
    private double share;

    /**
     * @param blend how long the whole body takes from one animation to the next
     */
    public Jolt(double blend) {
        this.blend = blend;
    }

    /**
     * Says what the mob does now.
     *
     * @param plays whether it reacts to a hit
     * @param begins whether that has just begun
     * @param walks whether its legs are needed for something else
     * @param length of the animation
     */
    public void update(boolean plays, boolean begins, boolean walks, double time, double length) {
        double passed = Math.clamp(time - now, 0, blend);
        now = time;
        if (begins) {
            // It starts from nothing by itself, but the whole body blends into it first.
            added = walks;
            share = walks ? 1 : 0;
            start = walks ? time : time + blend;
        } else if (plays && added) {
            share = Math.min(share + passed / blend, 1);
        } else if (plays && walks) {
            // The body blends from the reaction into the walk, and this makes up for what it loses.
            added = true;
            share = 0;
        } else if (!plays) {
            share = Math.max(share - passed / blend, 0);
        }
        if (plays) {
            this.length = length;
        }
        this.plays = plays;
    }

    /**
     * Whether it is added to what the mob does, rather than played by the whole body. It stays so
     * to its end, also if the mob stops, as the legs would jump into it.
     */
    public boolean added() {
        return plays && added;
    }

    /** Whether the animation is over by then. */
    public boolean finished(double time) {
        return time - start >= length;
    }

    /** The moment of the animation. */
    public double at() {
        return Math.max(now - start, 0);
    }

    /** How much of it to add, from 0 to 1. */
    public float share() {
        return (float) (share * Math.clamp((length - at()) / blend, 0, 1));
    }

    /**
     * The bones it may move.
     *
     * @param parents each bone's parent, or an empty text
     * @param steady the bones that stay with the walk, with all they carry and all that carries
     *     them. By default the legs, going by their names
     * @param planted those that stay as well, but while what carries them moves
     */
    public static Set<String> moved(
            Map<String, String> parents, Optional<Set<String>> steady, Set<String> planted) {
        Set<String> named =
                steady.orElseGet(() ->
                        parents.keySet().stream().filter(Jolt::isLeg).collect(Collectors.toSet()));
        Set<String> moved = new HashSet<>(parents.keySet());
        for (String bone : parents.keySet()) {
            for (String up = bone; up != null && !up.isEmpty(); up = parents.get(up)) {
                if (named.contains(up) || planted.contains(up)) {
                    moved.remove(bone);
                }
                if (named.contains(bone)) {
                    moved.remove(up);
                }
            }
        }
        if (!named.isEmpty()) {
            moved.remove(HIPS);
        }
        return moved;
    }

    private static boolean isLeg(String bone) {
        return Arrays.stream(bone.split("_")).anyMatch(LEGS::contains);
    }
}
