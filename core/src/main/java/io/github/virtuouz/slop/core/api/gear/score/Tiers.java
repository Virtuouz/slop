package io.github.virtuouz.slop.core.api.gear.score;

/** Tiers I to V, as 1 to 5: equal fifths of the score, each including its lower end. */
public final class Tiers {
    public static final int COUNT = 5;

    // A score calculated back from stats may miss a border by a rounding error.
    private static final double ROUNDING = 1e-9;

    private Tiers() {}

    public static int of(double score) {
        return Math.clamp((int) Math.floor(score * COUNT + ROUNDING) + 1, 1, COUNT);
    }

    /**
     * A score of a tier from {@code minTier} to {@code maxTier}, spread evenly.
     *
     * @param roll a random number from 0 up to, not including, 1
     */
    public static double score(int minTier, int maxTier, double roll) {
        if (minTier < 1 || maxTier > COUNT || minTier > maxTier) {
            throw new IllegalArgumentException("no tiers " + minTier + " to " + maxTier);
        }
        double low = (minTier - 1) / (double) COUNT;
        double high = maxTier / (double) COUNT;
        double score = low + roll * (high - low);
        // The highest rolls must not reach the next tier.
        return maxTier < COUNT ? Math.min(score, high - 2 * ROUNDING) : Math.min(score, 1);
    }
}
