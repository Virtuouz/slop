package io.github.virtuouz.slop.combat.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The area one attack covers. Pure geometry: it knows nothing about entities or the world, so the
 * server, the player's game and tests get the same answer.
 *
 * <p>Code adds new shapes with {@link HitShapes#register}.
 */
public interface HitShape {
    /** The ID the shape was registered with, written as {@code type} in data. */
    ResourceLocation type();

    /**
     * Whether the shape touches a hitbox. To be lenient, a caller passes a larger box.
     *
     * @param origin the attacker's eyes
     * @param yRot the attacker's yaw in degrees, as Minecraft counts it
     * @param xRot the attacker's pitch in degrees, positive looking down
     */
    boolean hits(Vec3 origin, float yRot, float xRot, AABB box);

    /** No point of the shape is further from the origin than this, seen from above. */
    double range();

    /** The same shape reaching further, for items and effects that add reach. */
    HitShape longer(double blocks);
}
