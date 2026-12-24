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
 * @param height of the boss's own box in the state, at scale 1: lower for one that kneels, so that
 *     nothing hits the air over its head; 0 for as standing
 */
public record WeakPose(
        List<PartSpec> parts, boolean headStill, int startTicks, int endTicks, float height) {
    /** It stands where it did. */
    public static final WeakPose NONE = new WeakPose(List.of(), false, 0, 0);

    /** With its own box as standing. */
    public WeakPose(List<PartSpec> parts, boolean headStill, int startTicks, int endTicks) {
        this(parts, headStill, startTicks, endTicks, 0);
    }

    /** Only parts that move. */
    public static WeakPose of(PartSpec... parts) {
        return new WeakPose(List.of(parts), false, 0, 0);
    }

    /** The same with its own box this high in the state. */
    public WeakPose withHeight(float low) {
        return new WeakPose(parts, headStill, startTicks, endTicks, low);
    }
}
