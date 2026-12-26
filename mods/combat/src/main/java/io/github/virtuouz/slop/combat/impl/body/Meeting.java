package io.github.virtuouz.slop.combat.impl.body;

import org.joml.Vector3f;

/**
 * Where the other one is, for a movement of two. In the model's pixels as the player sees it: to
 * the main hand's side, up from the own ground, and forward.
 *
 * @param body the place on their body that is nearest
 * @param middle what is halfway between the two
 * @param eyes where they look from
 */
public record Meeting(Vector3f body, Vector3f middle, Vector3f eyes) {
    /** Hands that are to touch the other one are drawn as if that place were so far in front. */
    public static final float AHEAD = 11;
}
