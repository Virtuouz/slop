package io.github.virtuouz.slop.bosses.attack;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A straight way over the land, seen from above. It is followed step by step from its start, so
 * that it goes up a hill and down again as whatever runs along it does.
 */
public final class Track {
    private final Vec3 from;
    private final Vec3 way;
    private final double length;
    private final double[] heights;

    /** Only the direction across the land counts. */
    public Track(Level level, Vec3 from, Vec3 direction, double length) {
        this(level, from, direction, length, Terrain.UP, Terrain.DOWN);
    }

    /**
     * For something that stays under a roof and doesn't jump up walls.
     *
     * @param up how much higher the land may be from one block to the next
     * @param down how much lower
     */
    public Track(Level level, Vec3 from, Vec3 direction, double length, int up, int down) {
        this.from = from;
        this.length = length;
        Vec3 flat = direction.multiply(1, 0, 1);
        way = flat.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : flat.normalize();
        heights = new double[Mth.ceil(length) + 1];
        double near = from.y;
        for (int i = 0; i < heights.length; i++) {
            double here =
                    Terrain.height(level, from.x + way.x * i, from.z + way.z * i, near, up, down);
            // Over a gap or the edge of what is loaded it goes straight on.
            near = Double.isNaN(here) ? near : here;
            heights[i] = near;
        }
    }

    public double length() {
        return length;
    }

    /** On the ground, so many blocks from the start. */
    public Vec3 at(double along) {
        double s = Math.clamp(along, 0, length);
        int i = Math.min((int) s, heights.length - 1);
        double height = Mth.lerp(s - i, heights[i], heights[Math.min(i + 1, heights.length - 1)]);
        return new Vec3(from.x + way.x * s, height, from.z + way.z * s);
    }

    public Vec3 end() {
        return at(length);
    }

    /**
     * Whether something as wide as twice {@code half} touches a body while it goes from one place
     * to another.
     *
     * @param low its lower edge over the ground
     * @param high its upper edge
     */
    public boolean touches(
            AABB body, double start, double stop, double half, double low, double high) {
        double x = (body.minX + body.maxX) / 2 - from.x;
        double z = (body.minZ + body.maxZ) / 2 - from.z;
        double room = body.getXsize() / 2;
        double along = x * way.x + z * way.z;
        double across = Math.abs(x * way.z - z * way.x);
        if (along < start - room || along > stop + room || across > half + room) {
            return false;
        }
        double ground = at(along).y;
        return body.maxY > ground + low && body.minY < ground + high;
    }
}
