package io.github.virtuouz.slop.core.api.effect;

import io.github.virtuouz.slop.core.impl.effect.EffectQueue;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Shapes one sees, drawn with particles; not what gear does, which is {@code api.gear.effect}. All
 * that is drawn in a tick goes to each player in one message at the end of it, holding what is near
 * enough for them to see, and their game makes the particles: the same ones, at the same places, as
 * the game's own particle packets would.
 *
 * <p>Draw with {@link #warn} what tells of an attack that is coming: it is seen from twice as far,
 * and for a player whose game lacks the core, who gets only a few of the game's packets a tick, it
 * is thinned along its whole shape but never left out. Call from the server thread.
 */
public final class Effects {
    /** As far as the game shows its own particles. */
    public static final double RANGE = 32;

    /** How far warnings are seen. */
    public static final double WARNING_RANGE = 64;

    private Effects() {}

    /** Draws decoration: the first to go where not all can be shown. */
    public static void draw(ServerLevel level, ParticleOptions particle, Shape shape) {
        EffectQueue.add(level, particle, shape, false);
    }

    /** Draws a warning of an attack. */
    public static void warn(ServerLevel level, ParticleOptions particle, Shape shape) {
        EffectQueue.add(level, particle, shape, true);
    }

    /** The same arguments as the game's {@code sendParticles}, to draw as it would. */
    public static void particles(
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
        cloud(
                level,
                particle,
                new Vec3(x, y, z),
                count,
                new Vec3(spreadX, spreadY, spreadZ),
                speed);
    }

    public static void dot(ServerLevel level, ParticleOptions particle, Vec3 at) {
        draw(level, particle, new Shape.Dot(at));
    }

    public static void fling(ServerLevel level, ParticleOptions particle, Vec3 at, Vec3 velocity) {
        draw(level, particle, new Shape.Fling(at, velocity));
    }

    /**
     * Scattered particles. As with the game's own packets, a count of zero means one that flies at
     * spread times speed.
     */
    public static void cloud(
            ServerLevel level,
            ParticleOptions particle,
            Vec3 at,
            int count,
            Vec3 spread,
            double speed) {
        draw(
                level,
                particle,
                count == 0
                        ? new Shape.Fling(at, spread.scale(speed))
                        : new Shape.Cloud(at, count, spread, speed));
    }

    public static void line(
            ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, double spacing) {
        draw(level, particle, new Shape.Line(from, to, spacing));
    }

    public static void arc(
            ServerLevel level,
            ParticleOptions particle,
            Vec3 center,
            double radius,
            double start,
            double sweep,
            int points) {
        draw(level, particle, new Shape.Arc(center, radius, start, sweep, points));
    }

    /** A flat circle, turned by its start angle. */
    public static void ring(
            ServerLevel level,
            ParticleOptions particle,
            Vec3 center,
            double radius,
            double start,
            int points) {
        arc(level, particle, center, radius, start, Math.PI * 2, points);
    }
}
