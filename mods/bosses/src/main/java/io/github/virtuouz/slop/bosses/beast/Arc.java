package io.github.virtuouz.slop.bosses.beast;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What a swipe reaches: a part of a circle before her. The server hits by it and a player's game
 * draws it.
 *
 * @param at her feet
 * @param yaw where its middle looks
 * @param radius how far it reaches
 * @param half degrees from its middle to either side; 180 for a whole circle
 * @param side 1 goes from her right to her left, -1 the other way, and 0 from both sides to the
 *     middle
 */
public record Arc(Vec3 at, float yaw, double radius, double half, int side) {
    /** The blades pass this high over her feet. */
    static final double LOW = 0.2;

    static final double HIGH = 3;

    public Vec3 front() {
        return Vec3.directionFromRotation(0, yaw);
    }

    /**
     * A place in it.
     *
     * @param angle degrees from its middle to her right
     */
    public Vec3 point(double angle, double out) {
        Vec3 way = Vec3.directionFromRotation(0, (float) (yaw + angle));
        return at.add(way.x * out, 0, way.z * out);
    }

    /**
     * Whether it reaches a body, once the blade has gone this share of its way. As the lines on the
     * ground show it: whoever stands with their middle outside of them is out.
     */
    boolean touches(AABB body, double share, double low, double high) {
        if (body.maxY < at.y + low || body.minY > at.y + high) {
            return false;
        }
        double x = (body.minX + body.maxX) / 2 - at.x;
        double z = (body.minZ + body.maxZ) / 2 - at.z;
        double away = Math.sqrt(x * x + z * z);
        if (away > radius) {
            return false;
        }
        // Whoever is inside of her is hit whichever way she looks.
        if (away < 0.3 || half >= 180) {
            return true;
        }
        double angle = Mth.wrapDegrees(Math.toDegrees(Math.atan2(z, x)) - 90 - yaw);
        if (Math.abs(angle) > half) {
            return false;
        }
        // Degrees from where the blade began.
        double from = half - (side == 0 ? Math.abs(angle) : angle * side);
        return from <= share * half * (side == 0 ? 1 : 2);
    }

    CompoundTag save(CompoundTag tag) {
        tag.putFloat("yaw", yaw);
        tag.putDouble("radius", radius);
        tag.putDouble("half", half);
        tag.putInt("side", side);
        return tag;
    }

    /** The one that an effect at this place shows. */
    public static Arc load(CompoundTag tag, Vec3 at) {
        return new Arc(
                at,
                tag.getFloat("yaw"),
                tag.getDouble("radius"),
                tag.getDouble("half"),
                tag.getInt("side"));
    }
}
