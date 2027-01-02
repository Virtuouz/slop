package io.github.virtuouz.slop.combat.impl.effect;

import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Cosmetic edge sampling. All distances are blocks, time is in game ticks. */
public final class ScytheCut {
    private ScytheCut() {}

    public static double light(double speed) {
        double fraction = Math.clamp((speed - .18) / 1.16, 0, 1);
        return fraction * fraction * (2 - fraction);
    }

    public static double turn(Vec3 before, Vec3 after) {
        return Math.atan2(before.cross(after).length(), before.dot(after));
    }

    public static boolean visible(double age, double turn) {
        return age >= 0 && age < 4 && turn <= Math.toRadians(200);
    }

    @Nullable
    public static HammerContact.Surface floor(BlockGetter world, Vec3 edge) {
        var hit = HammerContact.below(world, edge.add(0, .09, 0), .441);
        return hit == null || hit.water() || Math.abs(edge.y - hit.point().y) > .350001
                ? null
                : hit;
    }
}
