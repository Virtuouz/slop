package io.github.virtuouz.slop.bosses.aveline;

import java.util.List;

/** When each piece of Aveline's armor leaves her and falls, as in aveline_story.mjs. */
final class AvelineMoments {
    /** In ticks of her death: a piece of armor strikes the ground, right and ahead of her. */
    record Drop(String piece, int tick, double right, double ahead, float pitch) {}

    static final List<Drop> DROPS =
            List.of(
                    new Drop("shoulder_right", 37, 0.73, 0.24, 0.7F),
                    new Drop("forearm_left", 44, -0.73, -0.16, 1.1F),
                    new Drop("shoulder_left", 50, -0.73, -0.16, 0.65F),
                    new Drop("hip_front_l", 55, -0.49, 0.17, 1),
                    new Drop("hip_side_l", 61, -0.84, -0.17, 0.9F),
                    new Drop("hip_side_r", 68, 0.84, 0.22, 0.95F),
                    new Drop("shin_left", 74, -0.42, -0.16, 0.8F),
                    new Drop("hip_front_r", 79, 0.47, 0.57, 1.05F),
                    new Drop("shin_right", 83, 0.42, 0.24, 0.6F));

    /** When each piece leaves her in the last change. */
    static final List<Integer> LEAVES = List.of(41, 46, 48, 50, 53, 56, 58, 61, 64);

    private AvelineMoments() {}
}
