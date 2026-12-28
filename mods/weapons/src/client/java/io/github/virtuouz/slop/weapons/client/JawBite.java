package io.github.virtuouz.slop.weapons.client;

import io.github.virtuouz.slop.core.client.look.Facets;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Two rows of teeth snap shut around the legs of what the Lockjaw caught, and hold on. */
final class JawBite {
    private static final int TEETH = 9;
    private static final double SNAP = 2.5;
    private static final double OPEN = 4;

    private static final int BONE = 0xE4D6B0;
    private static final int GUM = 0x5A1D22;

    private JawBite() {}

    static void draw(
            Facets facets, ClientLevel level, Entity victim, double age, int ticks, float partial) {
        double shut = Math.min(age / SNAP, (ticks - age) / OPEN);
        if (shut <= 0) return;
        shut = Mth.clamp(shut, 0, 1);
        shut *= shut;
        Vec3 at = victim.getPosition(partial);
        // Lit like the ground it bites through, but never lost in the dark.
        double light =
                0.4
                        + 0.6
                                * level.getMaxLocalRawBrightness(
                                        BlockPos.containing(at.add(0, 0.5, 0)))
                                / 15;
        double size = Mth.clamp(victim.getBbWidth(), 0.5, 3);
        double height = Mth.clamp(victim.getBbHeight() * 0.42, 0.35, 2.2);
        double wide = size * 0.62 + 0.14 + 0.3 * (1 - shut);
        double tooth = height * 0.62;
        // The lower jaw comes out of the floor and the upper one down on it.
        row(facets, at, wide, height * (0.42 * shut - 0.3), tooth, 0, shut, light);
        row(facets, at, wide, height * (1.02 + 0.9 * (1 - shut)), -tooth, 0.5, shut, light);
    }

    private static void row(
            Facets facets,
            Vec3 at,
            double wide,
            double base,
            double tooth,
            double turn,
            double shut,
            double light) {
        Vec3 before = root(at, wide, base, tooth, turn - 1);
        for (int i = 0; i < TEETH; i++) {
            Vec3 root = root(at, wide, base, tooth, i + turn);
            // Every third one is a fang.
            double length = tooth * (i % 3 == 0 ? 1.35 : 0.95);
            Vec3 in = at.subtract(root.x, at.y, root.z).multiply(1, 0, 1).normalize();
            Vec3 tip = root.add(in.scale(wide * (0.5 * shut - 0.25))).add(0, length, 0);
            Vec3 bend = root.lerp(tip, 0.55).subtract(in.scale(0.05));
            double thick = Math.abs(length) * 0.14;
            facets.shaft(before, root, 0.055, 0.055, Facets.shade(GUM, light));
            facets.shaft(root, bend, thick, thick * 0.6, Facets.shade(BONE, light * 0.86));
            facets.shaft(bend, tip, thick * 0.6, 0, Facets.shade(BONE, light));
            before = root;
        }
    }

    /** A jaw is no ring: both rows part toward the front and the back, and meet at the hinges. */
    private static Vec3 root(Vec3 at, double wide, double base, double tooth, double index) {
        double angle = 2 * Math.PI * index / TEETH;
        double hinge = tooth * 0.28 * Math.cos(2 * angle);
        return at.add(1.1 * wide * Math.cos(angle), base + hinge, wide * Math.sin(angle));
    }
}
