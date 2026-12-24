package io.github.virtuouz.slop.bosses.beam;

import net.minecraft.resources.ResourceLocation;

/** A beam that was fired. */
public interface BeamHandle {
    ResourceLocation id();

    BeamDefinition definition();

    /** Ticks since it was fired. */
    int age();

    BeamPhase phase();

    /** Its fire is out too, or it was cancelled. */
    boolean over();

    /** Takes it and its fire away at once. */
    void cancel();
}
