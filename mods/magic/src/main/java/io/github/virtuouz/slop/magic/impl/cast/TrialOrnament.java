package io.github.virtuouz.slop.magic.impl.cast;

import java.util.List;

/** One kit, selected by the trial ornament marker. Times in ticks. */
public record TrialOrnament(
        int gather,
        int gap,
        int cycle,
        List<Release> blasts,
        int bubbleHits,
        int mend,
        int broken,
        int distance,
        int teleportRest,
        int reach,
        int hold,
        int prisonRest,
        int beamRest,
        int doomRest) {
    public record Release(double power, float scale) {}

    public static final TrialOrnament FIRST =
            new TrialOrnament(
                    12,
                    20,
                    60,
                    List.of(new Release(2.4, 1), new Release(2.4, 1.24f), new Release(3.2, 1.95f)),
                    3,
                    60,
                    160,
                    7,
                    120,
                    24,
                    80,
                    360,
                    280,
                    500);

    public boolean beamActive(int age) {
        return age >= 12 && age < 22;
    }

    public boolean pulling(int age) {
        return age >= 10 && age < 90;
    }

    public boolean pullPlayer(boolean self, boolean pvp, boolean safe) {
        return (self || pvp) && safe;
    }

    // The drawn jumps take off at sample tick seven. In play, takeoff is immediate.
    public int opening(boolean grounded, boolean sprint, boolean crouch) {
        if (!grounded) return (sprint ? 20 : 15) - 7;
        return crouch ? 20 : 12;
    }

    public int slide(int index) {
        return switch (index) {
            case 0 -> 5;
            case 1 -> 6;
            default -> 8;
        };
    }

    public double speed(int age) {
        if (age < 0 || age >= cycle) return 1;
        int tick = age % gap;
        return tick >= 12 && tick < 12 + slide(age / gap) ? 0 : .9 / 4.317;
    }

    public boolean canCancel(int age) {
        return age < 0 || age % gap <= 9 || age % gap > gather;
    }

    public int release(int index) {
        return gather + gap * index;
    }

    public int charges(int left, boolean shattered) {
        return left == 0 ? bubbleHits : shattered ? 0 : bubbleHits - (left + mend - 1) / mend;
    }
}
