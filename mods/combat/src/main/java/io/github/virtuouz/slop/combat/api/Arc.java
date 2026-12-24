package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A slice of a circle in front of the attacker: a swing.
 *
 * <p>Seen from above it is exactly that. Its height is a band around the eyes that tilts with the
 * pitch, at most 60 degrees, so looking up or down reaches higher or lower.
 *
 * @param reach blocks from the eyes to the edge, seen from above
 * @param angle the whole opening in degrees, half to each side
 * @param height how thick the band is in blocks
 */
public record Arc(double reach, double angle, double height) implements HitShape {
    public static final ResourceLocation TYPE =
            ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "arc");
    private static final double MAX_TILT = Math.tan(Math.toRadians(60));
    private static final double EPSILON = 1.0E-7;

    static final MapCodec<Arc> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    number("reach", 0.1, 16).fieldOf("reach").forGetter(Arc::reach),
                                    number("angle", 1, 360).fieldOf("angle").forGetter(Arc::angle),
                                    number("height", 0.1, 16)
                                            .optionalFieldOf("height", 3.0)
                                            .forGetter(Arc::height))
                            .apply(i, Arc::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public boolean hits(Vec3 origin, float yRot, float xRot, AABB box) {
        // The nearest point of the box, seen from above, that lies inside the slice.
        double near;
        double x = Math.clamp(origin.x, box.minX, box.maxX) - origin.x;
        double z = Math.clamp(origin.z, box.minZ, box.maxZ) - origin.z;
        double closest = Math.hypot(x, z);
        double yaw = Math.toRadians(yRot);
        double half = Math.toRadians(angle / 2);
        if (angle >= 360
                || closest < EPSILON
                || x * -Math.sin(yaw) + z * Math.cos(yaw) >= closest * Math.cos(half) - EPSILON) {
            near = closest;
        } else {
            // The closest point is outside, so the box can only reach in across one of the edges.
            near = Math.min(entry(origin, yaw - half, box), entry(origin, yaw + half, box));
        }
        if (near > reach + EPSILON) {
            return false;
        }
        double far =
                Math.min(
                        reach,
                        Math.hypot(
                                Math.max(
                                        Math.abs(box.minX - origin.x),
                                        Math.abs(box.maxX - origin.x)),
                                Math.max(
                                        Math.abs(box.minZ - origin.z),
                                        Math.abs(box.maxZ - origin.z))));
        double tilt = Math.clamp(Math.tan(Math.toRadians(-xRot)), -MAX_TILT, MAX_TILT);
        double low = origin.y + Math.min(tilt * near, tilt * far) - height / 2;
        double high = origin.y + Math.max(tilt * near, tilt * far) + height / 2;
        return box.maxY >= low && box.minY <= high;
    }

    /** How far along an edge of the slice the box begins, seen from above. */
    private static double entry(Vec3 origin, double yaw, AABB box) {
        double[] from = {origin.x, origin.z};
        double[] direction = {-Math.sin(yaw), Math.cos(yaw)};
        double[] min = {box.minX, box.minZ};
        double[] max = {box.maxX, box.maxZ};
        double enter = 0;
        double leave = Double.POSITIVE_INFINITY;
        for (int axis = 0; axis < 2; axis++) {
            if (Math.abs(direction[axis]) < EPSILON) {
                if (from[axis] < min[axis] - EPSILON || from[axis] > max[axis] + EPSILON) {
                    return Double.POSITIVE_INFINITY;
                }
                continue;
            }
            double a = (min[axis] - from[axis]) / direction[axis];
            double b = (max[axis] - from[axis]) / direction[axis];
            enter = Math.max(enter, Math.min(a, b));
            leave = Math.min(leave, Math.max(a, b));
        }
        return enter <= leave + EPSILON ? enter : Double.POSITIVE_INFINITY;
    }

    @Override
    public double range() {
        return reach;
    }

    @Override
    public Arc longer(double blocks) {
        return new Arc(reach + blocks, angle, height);
    }
}
