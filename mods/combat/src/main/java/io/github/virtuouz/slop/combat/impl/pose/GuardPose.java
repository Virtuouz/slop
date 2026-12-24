package io.github.virtuouz.slop.combat.impl.pose;

import static io.github.virtuouz.slop.combat.impl.pose.Frame.direction;

import net.minecraft.world.phys.Vec3;

/** A weapon held across in front to block, and the jolt of a perfect block. */
public final class GuardPose {
    /** How long the flash of a perfect block shows, in ticks. */
    public static final double FLASH = 6;

    private static final double RAISE = 2;

    private GuardPose() {}

    /**
     * @param raised ticks since it went up
     * @param perfect ticks since a perfect block, or negative without one
     */
    public static Frame at(double raised, double perfect) {
        double jolt = perfect >= 0 && perfect < FLASH ? 1 - perfect / FLASH : 0;
        Vec3 hand = new Vec3(0.44, -0.34 + 0.07 * jolt, 0.72 - 0.12 * jolt);
        return new Frame(
                hand,
                direction(-76, 24 + 16 * jolt),
                new Vec3(0, 0.45, -0.9),
                direction(-34, -12 + 14 * jolt),
                direction(-78, 38 + 14 * jolt),
                new Vec3(0, 0.2, 1),
                -16 - 8 * jolt,
                0,
                Math.clamp(raised / RAISE, 0.0, 1.0));
    }
}
