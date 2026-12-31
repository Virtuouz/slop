package io.github.virtuouz.slop.combat.impl.move;

import net.minecraft.world.phys.Vec3;

/**
 * An edge met somebody. Nothing is said yet about whether it hurt.
 *
 * @param attacker the entity's number
 * @param action which of the attacker's actions
 * @param blow the blow's name in the graph
 * @param side the hand it was done with
 * @param time when, in the server's ticks, between two of them
 * @param victim the entity's number
 * @param place where, in the world
 */
public record Contact(
        int attacker,
        int action,
        String blow,
        Graph.Side side,
        double time,
        int victim,
        Vec3 place,
        Vec3 normal,
        double power) {
    public Contact(
            int attacker,
            int action,
            String blow,
            Graph.Side side,
            double time,
            int victim,
            Vec3 place,
            Vec3 normal) {
        this(attacker, action, blow, side, time, victim, place, normal, 1);
    }

    /** Legacy and wire contacts have no server surface normal. */
    public Contact(
            int attacker,
            int action,
            String blow,
            Graph.Side side,
            double time,
            int victim,
            Vec3 place) {
        this(attacker, action, blow, side, time, victim, place, Vec3.ZERO);
    }
}
