package io.github.virtuouz.slop.core.client.fx;

/** Temporary changes to the visible floor share the same eviction budget. */
interface GroundMark extends FxLayer {
    void retire(FxDraw d, boolean now);

    boolean active(FxDraw d);
}
