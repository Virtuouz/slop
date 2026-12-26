package io.github.virtuouz.slop.magic.impl.trace;

/** How far along the sigil the pen is, to show the way ahead. Only for looks: the judge decides. */
public final class Follower {
    /** So far ahead the pen's place is looked for, to not jump to another part at a crossing. */
    private static final double AHEAD = 0.6;

    private final Course sigil;
    private final double reach;
    private int place;

    /**
     * @param reach how far off the pen may be and still count
     */
    public Follower(Course sigil, double reach) {
        this.sigil = sigil;
        this.reach = reach;
    }

    /** The pen is here now. Returns how far that is from the part of the sigil around it. */
    public double move(double x, double y) {
        int window = (int) Math.ceil(AHEAD * (sigil.size() - 1) / sigil.length());
        int best = place;
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = Math.max(0, place - window / 2);
                i <= Math.min(sigil.size() - 1, place + window);
                i++) {
            double distance = sigil.distance(i, x, y);
            if (distance < nearest) {
                nearest = distance;
                best = i;
            }
        }
        if (nearest <= reach) {
            place = Math.max(place, best);
        }
        return nearest;
    }

    /** From 0 at the start to 1 at the end. */
    public double share() {
        return (double) place / (sigil.size() - 1);
    }
}
