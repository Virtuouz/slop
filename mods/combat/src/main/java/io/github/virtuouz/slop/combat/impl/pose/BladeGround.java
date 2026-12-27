package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.core.api.combat.BladeModel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Lowers the back of a blade until the first of its pixels meets the ground. */
public final class BladeGround {
    private BladeGround() {}

    /**
     * @param grip where the hand is, in blocks
     * @param way horizontal direction of the blade, one block long
     * @param width size of the whole picture in blocks
     * @return elevation above horizontal in radians, also negative
     */
    public static double angle(
            BladeModel.Outline outline,
            double width,
            Vec3 grip,
            Vec3 way,
            Iterable<VoxelShape> ground,
            double fallback) {
        double best = -Math.PI / 2;
        for (VoxelShape shape : ground) {
            for (AABB box : shape.toAabbs()) {
                // Where the vertical plane through the grip crosses this stair tread.
                double near = 0;
                double far = width * 1.5;
                if (Math.abs(way.x) < 1E-7) {
                    if (grip.x < box.minX || grip.x > box.maxX) {
                        continue;
                    }
                } else {
                    double a = (box.minX - grip.x) / way.x;
                    double b = (box.maxX - grip.x) / way.x;
                    near = Math.max(near, Math.min(a, b));
                    far = Math.min(far, Math.max(a, b));
                }
                if (Math.abs(way.z) < 1E-7) {
                    if (grip.z < box.minZ || grip.z > box.maxZ) {
                        continue;
                    }
                } else {
                    double a = (box.minZ - grip.z) / way.z;
                    double b = (box.maxZ - grip.z) / way.z;
                    near = Math.max(near, Math.min(a, b));
                    far = Math.min(far, Math.max(a, b));
                }
                if (near >= far) {
                    continue;
                }
                double height = box.maxY - grip.y;
                for (BladeModel.Point point : outline.back()) {
                    double radius = width * Math.hypot(point.along(), point.across());
                    if (radius < near || height < -radius) {
                        continue;
                    }
                    // This point moves on a circle. It can meet the top, or either lip.
                    double lip = Math.acos(near / radius);
                    double at = Math.min(lip, Math.asin(Math.min(1, height / radius)));
                    if (far < radius && at < Math.acos(far / radius)) {
                        at = Math.min(at, -Math.acos(far / radius));
                    }
                    if (at >= -lip) {
                        best = Math.max(best, at + Math.atan2(point.across(), point.along()));
                    }
                }
            }
        }
        return best == -Math.PI / 2 ? fallback : Math.clamp(best, -1.2, 0.9);
    }
}
