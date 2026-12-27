package io.github.virtuouz.slop.combat.impl.move.hit;

/**
 * Lets something happen once for each whole swing, out of blows that are only parts of one. A blow
 * worth more than a swing still counts as one, as today's heavy attacks do.
 */
final class Worth {
    // Thirds don't add up exactly.
    private static final double TINY = 1e-6;

    private double saved;

    /** One whose first blow sets it off already, and after that a swing's worth each time. */
    static Worth atOnce(double first) {
        Worth worth = new Worth();
        worth.saved = 1 - of(first);
        return worth;
    }

    /** Counts a blow, and says whether it makes a swing full. */
    boolean add(double share) {
        saved = Math.min(saved + of(share), 2);
        if (saved < 1 - TINY) {
            return false;
        }
        saved = Math.max(0, saved - 1);
        return true;
    }

    /** What a blow does of a thing that a whole swing does once. */
    static double of(double share) {
        return Math.min(1, share);
    }
}
