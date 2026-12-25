package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.effect.Shape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Particle shapes and sounds for miniboss moves, drawn through the core's {@link
 * io.github.virtuouz.slop.core.api.effect.Effects}: one message per player and tick, however much
 * is drawn. Every point is still a particle for a player's game to show, so draw big shapes every
 * few ticks, not on each one.
 */
final class Fx {
    /** A miniboss's signature color, from its bright glow to its dark edge. */
    record Theme(int glow, int dark) {
        /** Glowing dust. Sizes from 0.5 to 4 work, 1 is normal. */
        ParticleOptions dust(double size) {
            return new DustParticleOptions(Vec3.fromRGB24(glow).toVector3f(), (float) size);
        }

        /** Dust that fades from the glow to the dark color. */
        ParticleOptions fading(double size) {
            return new DustColorTransitionOptions(
                    Vec3.fromRGB24(glow).toVector3f(),
                    Vec3.fromRGB24(dark).toVector3f(),
                    (float) size);
        }

        ParticleOptions shade(double size) {
            return new DustParticleOptions(Vec3.fromRGB24(dark).toVector3f(), (float) size);
        }
    }

    static final Theme EMBER = new Theme(0xFF861E, 0x3A1408);
    static final Theme GRAVE = new Theme(0x7DFC6B, 0x1C3A18);
    static final Theme COLD = new Theme(0x6CC8FF, 0x16283F);
    static final Theme SILK = new Theme(0xD5F5DA, 0x5B665C);
    static final Theme VOID = new Theme(0xB86BFF, 0x1C0A33);
    static final Theme TOXIC = new Theme(0x9BFF3C, 0x23330C);
    static final Theme BLOOD = new Theme(0xFF2A22, 0x3A0508);

    /** More than zero while what is drawn warns of an attack. Server thread only. */
    private static int warnings;

    private Fx() {}

    /**
     * Draws what warns of an attack: see {@link io.github.virtuouz.slop.core.api.effect.Effects}.
     */
    static void warning(Runnable drawing) {
        warnings++;
        try {
            drawing.run();
        } finally {
            warnings--;
        }
    }

    /** Whether what is drawn now warns of an attack. */
    static boolean warns() {
        return warnings > 0;
    }

    private static void draw(ServerLevel level, ParticleOptions particle, Shape shape) {
        if (warns()) {
            Effects.warn(level, particle, shape);
        } else {
            Effects.draw(level, particle, shape);
        }
    }

    /** The same arguments as the game's {@code sendParticles}. */
    static void particles(
            ServerLevel level,
            ParticleOptions particle,
            double x,
            double y,
            double z,
            int count,
            double spreadX,
            double spreadY,
            double spreadZ,
            double speed) {
        Vec3 at = new Vec3(x, y, z);
        Vec3 spread = new Vec3(spreadX, spreadY, spreadZ);
        draw(
                level,
                particle,
                count == 0
                        ? new Shape.Fling(at, spread.scale(speed))
                        : new Shape.Cloud(at, count, spread, speed));
    }

    /** One particle that stays where it is. */
    static void dot(ServerLevel level, ParticleOptions particle, Vec3 at) {
        draw(level, particle, new Shape.Dot(at));
    }

    /** One particle that flies. Not for dust, which ignores speed. */
    static void fling(ServerLevel level, ParticleOptions particle, Vec3 at, Vec3 speed) {
        draw(level, particle, new Shape.Fling(at, speed));
    }

    /** A scattered cloud. */
    static void burst(
            ServerLevel level,
            ParticleOptions particle,
            Vec3 at,
            int count,
            double spread,
            double speed) {
        particles(level, particle, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    static void line(
            ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, double spacing) {
        draw(level, particle, new Shape.Line(from, to, spacing));
    }

    /** A line that wavers like lightning. Jagged is how far it strays, in blocks. */
    static void crackle(
            ServerLevel level,
            ParticleOptions particle,
            Vec3 from,
            Vec3 to,
            double spacing,
            double jagged) {
        int bends = Math.max(2, (int) (from.distanceTo(to) / 1.5));
        Vec3 last = from;
        for (int i = 1; i <= bends; i++) {
            Vec3 next = from.lerp(to, (double) i / bends);
            if (i < bends) {
                next = next.offsetRandom(level.getRandom(), (float) (jagged * 2));
            }
            line(level, particle, last, next, spacing);
            last = next;
        }
    }

    /** Threads winding around a line. Raise phase every tick to make them turn. */
    static void helix(
            ServerLevel level,
            ParticleOptions particle,
            Vec3 from,
            Vec3 to,
            double radius,
            double spacing,
            int threads,
            double phase) {
        Vec3 way = to.subtract(from);
        Vec3 ahead = way.normalize();
        Vec3 side = side(ahead);
        Vec3 up = side.cross(ahead);
        int points = Math.max(1, (int) Math.ceil(way.length() / spacing));
        for (int i = 0; i <= points; i++) {
            Vec3 at = from.lerp(to, (double) i / points);
            for (int thread = 0; thread < threads; thread++) {
                double angle = phase + i * spacing * 1.6 + Math.PI * 2 * thread / threads;
                dot(
                        level,
                        particle,
                        at.add(side.scale(Math.cos(angle) * radius))
                                .add(up.scale(Math.sin(angle) * radius)));
            }
        }
    }

    /** A flat circle, turned by phase. */
    static void ring(
            ServerLevel level,
            ParticleOptions particle,
            Vec3 center,
            double radius,
            int points,
            double phase) {
        draw(level, particle, new Shape.Arc(center, radius, phase, Math.PI * 2, points));
    }

    /** A flat star with its points on a circle: 5 with skip 2 is a pentagram. */
    static void star(
            ServerLevel level,
            ParticleOptions particle,
            Vec3 center,
            double radius,
            int points,
            int skip,
            double spacing,
            double phase) {
        for (int i = 0; i < points; i++) {
            line(
                    level,
                    particle,
                    around(center, radius, phase + Math.PI * 2 * i / points),
                    around(center, radius, phase + Math.PI * 2 * (i + skip) / points),
                    spacing);
        }
    }

    /** Particles racing outward along the ground. Not for dust. */
    static void shockwave(
            ServerLevel level, ParticleOptions particle, Vec3 center, int points, double speed) {
        for (int i = 0; i < points; i++) {
            Vec3 way = around(Vec3.ZERO, 1, Math.PI * 2 * i / points);
            fling(level, particle, center.add(way.scale(0.5)), way.scale(speed));
        }
    }

    /** Particles drawn in from around a point, for something that gathers strength. */
    static void gather(
            ServerLevel level, ParticleOptions particle, Vec3 to, double radius, int count) {
        for (int i = 0; i < count; i++) {
            Vec3 way = Vec3.ZERO.offsetRandom(level.getRandom(), 2).normalize();
            // These slow down by themselves, so aim a little past the point.
            fling(level, particle, to.add(way.scale(radius)), way.scale(-radius * 0.12));
        }
    }

    /** An upright pillar. */
    static void column(
            ServerLevel level,
            ParticleOptions particle,
            Vec3 foot,
            double height,
            double width,
            int count,
            double speed) {
        particles(
                level,
                particle,
                foot.x,
                foot.y + height / 2,
                foot.z,
                count,
                width / 2,
                height / 4,
                width / 2,
                speed);
    }

    /** Bits of the ground itself flying up. Shows nothing over air. */
    static void debris(ServerLevel level, Vec3 at, int count, double spread) {
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
        if (!ground.isAir()) {
            particles(
                    level,
                    new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    at.x,
                    at.y + 0.1,
                    at.z,
                    count,
                    spread,
                    0.1,
                    spread,
                    0.15);
        }
    }

    static void sound(ServerLevel level, Vec3 at, SoundEvent sound, double volume, double pitch) {
        level.playSound(
                null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, (float) volume, (float) pitch);
    }

    /** A point on a flat circle. */
    static Vec3 around(Vec3 center, double radius, double angle) {
        return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    /** A level direction at right angles to this one. */
    static Vec3 side(Vec3 ahead) {
        Vec3 side = ahead.cross(new Vec3(0, 1, 0));
        return side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
    }
}
