package io.github.virtuouz.slop.bosses.entity;

import java.util.List;

/**
 * How a boss is in its weak state, where that differs from standing still.
 *
 * @param parts the place and size of parts in the state, by their names in the kind: the model
 *     kneels or bows
 * @param headStill the head doesn't turn to the target, also while it gets up, as that would tip a
 *     bowed face out of its hitbox
 * @param startTicks how long {@code weak_start} takes, over which the parts go to their places; 0
 *     for quickly
 * @param endTicks how long {@code weak_end} takes; 0 for a second, with the parts quickly back
 */
public record WeakPose(List<PartSpec> parts, boolean headStill, int startTicks, int endTicks) {
    /** It stands where it did. */
    public static final WeakPose NONE = new WeakPose(List.of(), false, 0, 0);

    /** Only parts that move. */
    public static WeakPose of(PartSpec... parts) {
        return new WeakPose(List.of(parts), false, 0, 0);
    }
}
