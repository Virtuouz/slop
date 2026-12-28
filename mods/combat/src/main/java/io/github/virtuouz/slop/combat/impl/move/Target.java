package io.github.virtuouz.slop.combat.impl.move;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody who may be struck in one tick. In between the box moves straight.
 *
 * @param id the entity's number
 * @param from the box as the tick began
 * @param to the box at its end
 */
public record Target(int id, AABB from, AABB to) {
    public AABB at(double part) {
        return part <= 0 ? from : part >= 1 ? to : from.move(shift().scale(part));
    }

    /** How far it moves in the tick. */
    public Vec3 shift() {
        return to.getCenter().subtract(from.getCenter());
    }
}
