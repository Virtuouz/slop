package io.github.virtuouz.slop.combat.impl.move;

import java.util.OptionalDouble;
import net.minecraft.world.phys.Vec3;

/** What a leap has to know of the world before it takes off. Tests give it one without a world. */
public interface Room {
    /** Whether the whole body fits here, standing upright. */
    boolean fits(Vec3 feet);

    /**
     * How high the ground is that a body comes down on from here.
     *
     * @param deep how far down to look
     * @return empty if there is none, or none to stand on safely: lava and water
     */
    OptionalDouble ground(Vec3 feet, double deep);

    /** Whether no part of a body that stands here is in water or lava. */
    default boolean dry(Vec3 feet) {
        return true;
    }
}
