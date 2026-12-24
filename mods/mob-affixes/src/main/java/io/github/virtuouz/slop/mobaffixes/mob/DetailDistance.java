package io.github.virtuouz.slop.mobaffixes.mob;

/** Whether a mob is too far away for the small detail of its model, or for the model. */
public final class DetailDistance {
    // It has to pass the limit by this much to change, so that nothing flickers at the edge.
    private static final double ROOM = 1;

    private DetailDistance() {}

    /**
     * @param wasFar what this said for the mob the last time
     */
    public static boolean far(boolean wasFar, double distanceSquared, double limit) {
        double edge = Math.max(0, wasFar ? limit - ROOM : limit + ROOM);
        return distanceSquared > edge * edge;
    }
}
