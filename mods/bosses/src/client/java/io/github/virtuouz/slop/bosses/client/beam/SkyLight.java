package io.github.virtuouz.slop.bosses.client.beam;

import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import net.minecraft.world.phys.Vec3;

/**
 * A beam out of the sky as it stands at this moment, for what is drawn where it comes from: who
 * sends it, and the edges of the hole it falls through.
 *
 * @param seconds since the phase began
 * @param share how much of the phase is over, 0 to 1; of the fire always 1
 * @param toward what it aims at
 */
public record SkyLight(BeamPhase phase, float seconds, float share, Vec3 toward) {
    /** How strong the light behind the hole is, 0 to 1. */
    public float strength() {
        return switch (phase) {
            case CHARGE -> 0.75F * share * share;
            // It draws together, and all around goes dark.
            case SILENCE -> 0.75F * (1 - share) * (1 - share);
            case LINE -> 0.3F;
            case COLUMN -> Math.min(1, 0.3F + seconds);
            case FADE -> (1 - share) * (1 - share);
            case FIRE -> 0;
        };
    }
}
