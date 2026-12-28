package io.github.virtuouz.slop.bosses.aveline;

import java.util.List;
import net.minecraft.world.phys.Vec3;

/** When each piece of Aveline's armor leaves her and falls, as in aveline_story.mjs. */
public final class AvelineMoments {
    /**
     * In ticks of her death: a piece of armor strikes the ground. It lies this far right and ahead.
     */
    record Drop(String piece, int tick, double right, double ahead, float pitch) {}

    static final List<Drop> DROPS =
            List.of(
                    new Drop("shoulder_right", 29, 1.96, 0.27, 0.7F),
                    new Drop("forearm_left", 31, -2.25, 1.94, 1.1F),
                    new Drop("hip_side_r", 33, 1.37, 1.14, 0.95F),
                    new Drop("shoulder_left", 38, -3.08, -0.30, 0.65F),
                    new Drop("hip_front_l", 40, -0.16, 1.39, 1),
                    new Drop("shin_left", 42, -0.76, 1.99, 0.8F),
                    new Drop("hip_side_l", 45, -1.48, 1.33, 0.9F),
                    new Drop("hip_front_r", 48, 0.77, 2.08, 1.05F),
                    new Drop("shin_right", 51, 1.76, -0.99, 0.6F));

    /** When each piece leaves her in the last change. */
    static final List<Integer> LEAVES = List.of(41, 46, 48, 50, 53, 56, 58, 61, 64);

    /**
     * In ticks of her death: she loses her hold and tips over. All of her armor lies still by then.
     */
    static final int FALLS = 96;

    /** In ticks of her death: she strikes the ground, and the scythe with her. */
    static final int LIES = 125;

    /** In ticks of her death: her body begins to go to ash, and is gone. */
    public static final int CRUMBLES = 139;

    public static final int CRUMBLED = 153;

    /**
     * Places of her as she lies, from feet to head: right of her middle, up and ahead, in blocks.
     */
    static final List<Vec3> BODY =
            List.of(
                    new Vec3(0.36, 0.15, -1.2),
                    new Vec3(0.05, 0.3, -0.5),
                    new Vec3(-0.8, 0.4, -0.3),
                    new Vec3(-1.3, 0.5, -0.25),
                    new Vec3(-1.95, 0.5, 0.05));

    /** The same of the scythe, from its butt to the point of its blade. */
    static final List<Vec3> SCYTHE =
            List.of(
                    new Vec3(0.7, 0.1, 0.75),
                    new Vec3(-1.6, 0.1, 0.75),
                    new Vec3(-3.95, 0.1, 0.9),
                    new Vec3(-3.95, 0.1, 1.8),
                    new Vec3(-3.05, 0.1, 2.65));

    private AvelineMoments() {}
}
