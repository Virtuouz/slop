package io.github.virtuouz.slop.core.api.combat;

import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * How much the hit that is being done right now counts for whatever a hit sets off. A whole swing
 * is 1. A weapon with many small blows says less for each, so that it doesn't set off more in the
 * same time than one with a few large ones. Only on the server's thread.
 */
public final class HitShare {
    @Nullable private static Entity attacker;
    private static double share = 1;
    private static double resource = 1;

    private HitShare() {}

    /** The share of the attacker's hit, or 1 outside of one and for hits that say nothing. */
    public static double of(Entity entity) {
        return entity == attacker ? share : 1;
    }

    /** For the combat engine: does a hit that counts so much. */
    public static void during(Entity entity, double counts, Runnable hit) {
        during(entity, counts, counts, hit);
    }

    /** Credit for resource gains, independent of the effects triggered by this hit. */
    public static double resourceOf(Entity entity) {
        return entity == attacker ? resource : 1;
    }

    public static void during(Entity entity, double counts, double gain, Runnable hit) {
        Entity before = attacker;
        double saved = resource;
        resource = gain;
        double shareBefore = share;
        attacker = entity;
        share = counts;
        try {
            hit.run();
        } finally {
            attacker = before;
            share = shareBefore;
            resource = saved;
        }
    }
}
