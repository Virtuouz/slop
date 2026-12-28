package io.github.virtuouz.slop.combat.impl.move;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Where a body stands and which way its blows go. That is not the camera: a move turns only when
 * and as far as it may.
 *
 * @param feet in the world
 * @param yaw as the game counts it, in degrees
 * @param pitch how far down
 */
public record Stand(Vec3 feet, double yaw, double pitch) {
    /**
     * A place in the world.
     *
     * @param p from the feet: x to the left, y up, z forward
     * @param tilt how far the node lets blades follow the look up and down
     * @param shoulders so many blocks above the feet they turn around for that
     */
    public Vec3 world(Vector3d p, double tilt, double shoulders) {
        double down = Math.toRadians(Math.clamp(pitch, -tilt, tilt));
        double up = p.y - shoulders;
        double y = shoulders + up * Math.cos(down) - p.z * Math.sin(down);
        double z = p.z * Math.cos(down) + up * Math.sin(down);
        double turn = Math.toRadians(yaw);
        double sin = Math.sin(turn);
        double cos = Math.cos(turn);
        return new Vec3(feet.x + p.x * cos - z * sin, feet.y + y, feet.z + p.x * sin + z * cos);
    }

    /** The same facing elsewhere. */
    public Stand at(Vec3 place) {
        return new Stand(place, yaw, pitch);
    }

    public Stand toward(Stand to, double part) {
        return new Stand(
                feet.lerp(to.feet, part),
                yaw + Mth.wrapDegrees(to.yaw - yaw) * part,
                pitch + (to.pitch - pitch) * part);
    }
}
