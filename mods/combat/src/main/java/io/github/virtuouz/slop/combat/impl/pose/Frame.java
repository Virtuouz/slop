package io.github.virtuouz.slop.combat.impl.pose;

import net.minecraft.world.phys.Vec3;

/**
 * How a player holds their weapon at one moment. Directions and places are seen from the player: x
 * toward the main hand's side, y up, z forward. So a left-handed player is the mirror image.
 *
 * @param hand where the weapon is gripped in first person, from the eyes
 * @param blade where the blade points in first person
 * @param face where the blade's flat side faces in first person
 * @param arm where the main arm points from its shoulder, as others see it
 * @param tool where the blade points as others see it
 * @param toolFace where its flat side faces as others see it
 * @param twist how far the body turns toward the main hand's side, in degrees
 * @param lean how far the upper body bends toward the enemy as others see it, in degrees
 * @param weight how much of this shows, the rest being the game's own pose (0 to 1)
 */
public record Frame(
        Vec3 hand,
        Vec3 blade,
        Vec3 face,
        Vec3 arm,
        Vec3 tool,
        Vec3 toolFace,
        double twist,
        double lean,
        double weight) {
    /** The blade's length from the grip, in the first person's blocks. */
    public static final double BLADE = 0.7;

    /** The direction {@code azimuth} degrees toward the main hand's side and {@code up}. */
    public static Vec3 direction(double azimuth, double up) {
        double a = Math.toRadians(azimuth);
        double e = Math.toRadians(up);
        return new Vec3(Math.sin(a) * Math.cos(e), Math.sin(e), Math.cos(a) * Math.cos(e));
    }

    /** The blade's tip in first person. */
    public Vec3 tip() {
        return hand.add(blade.scale(BLADE));
    }

    /** The pose {@code part} of the way from this one to {@code to}. */
    public Frame toward(Frame to, double part) {
        return new Frame(
                hand.lerp(to.hand, part),
                turn(blade, to.blade, part),
                turn(face, to.face, part),
                turn(arm, to.arm, part),
                turn(tool, to.tool, part),
                turn(toolFace, to.toolFace, part),
                twist + (to.twist - twist) * part,
                lean + (to.lean - lean) * part,
                weight + (to.weight - weight) * part);
    }

    private static Vec3 turn(Vec3 from, Vec3 to, double part) {
        Vec3 between = from.lerp(to, part);
        // Exactly opposite directions have no way between them.
        return between.lengthSqr() < 1.0E-6 ? to : between.normalize();
    }

    public Frame weighted(double newWeight) {
        return new Frame(hand, blade, face, arm, tool, toolFace, twist, lean, newWeight);
    }
}
