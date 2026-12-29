package io.github.virtuouz.slop.combat.client.camera;

import java.util.Comparator;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** Distances are to the near edge of the body. */
record LockRules(int id, double alignment, double distanceSquared) {
    static final int RANGE = 32;

    static final int RELEASE_DEGREES = 25;

    /** See more of a giant from afar, its feet up close, and the underside of a flier. */
    static double aimHeight(double height, double eye, double distance) {
        return Math.clamp(
                eye + distance * .6,
                Math.min(.4, height * .3),
                height * Math.clamp(.62 + (height - 3) * .02, .62, .9));
    }

    boolean inView() {
        return alignment >= Math.cos(Math.PI / 4) && distanceSquared <= RANGE * RANGE;
    }

    /** Cycling by ID keeps the order as the player turns. */
    @Nullable
    static LockRules choose(List<LockRules> visible, @Nullable Integer current) {
        Comparator<LockRules> order =
                current == null
                        ? Comparator.comparingDouble(LockRules::alignment)
                                .reversed()
                                .thenComparingDouble(LockRules::distanceSquared)
                        : Comparator.comparing(candidate -> candidate.id <= current);
        return visible.stream()
                .filter(LockRules::inView)
                .filter(candidate -> current == null || candidate.id != current)
                .min(order.thenComparingInt(LockRules::id))
                .orElse(null);
    }

    static boolean keep(boolean valid, double distanceSquared, int blindTicks, double manualTurn) {
        return valid
                && distanceSquared <= 40 * 40
                && blindTicks < 6
                && manualTurn < RELEASE_DEGREES;
    }

    static double turn(double degrees, double ticks) {
        double shortest = Math.IEEEremainder(degrees, 360);
        return Math.clamp(shortest * (1 - Math.exp(-0.48 * ticks)), -9 * ticks, 9 * ticks);
    }
}
