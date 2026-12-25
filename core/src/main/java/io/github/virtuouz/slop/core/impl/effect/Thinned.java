package io.github.virtuouz.slop.core.impl.effect;

import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.effect.Shape;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * A tick's drawings as a few of the game's own packets, for a player whose game lacks the core.
 * Warnings come first: every warning shape keeps at least a handful of particles spread along all
 * of it, even where that is more than the limit. Decoration gets what is left, clouds first, each
 * one packet as it is.
 */
public final class Thinned {
    /** What each warning shape keeps at least. */
    static final int WARNING_LEAST = 8;

    private Thinned() {}

    public static List<ClientboundLevelParticlesPacket> packets(
            List<EffectsPayload.Drawing> drawings, Vec3 eye, RandomSource random, int limit) {
        // Loose dots of one kind are one shape to the eye, such as a ring drawn dot by dot.
        Map<Object, List<ClientboundLevelParticlesPacket>> warnings = new LinkedHashMap<>();
        List<ClientboundLevelParticlesPacket> clouds = new ArrayList<>();
        List<ClientboundLevelParticlesPacket> dots = new ArrayList<>();
        List<ClientboundLevelParticlesPacket> sent = new ArrayList<>();
        int number = 0;
        for (EffectsPayload.Drawing drawing : drawings) {
            ParticleOptions particle = drawing.particle();
            if (drawing.shape() instanceof Shape.Cloud cloud) {
                (drawing.warning() ? sent : clouds)
                        .add(
                                packet(
                                        particle,
                                        eye,
                                        drawing.warning(),
                                        cloud.at(),
                                        cloud.spread(),
                                        cloud.speed(),
                                        cloud.size()));
                continue;
            }
            List<ClientboundLevelParticlesPacket> into = dots;
            if (drawing.warning()) {
                boolean loose = drawing.shape() instanceof Shape.Dot;
                into =
                        warnings.computeIfAbsent(
                                loose ? particle : number++, key -> new ArrayList<>());
            }
            List<ClientboundLevelParticlesPacket> list = into;
            // A count of zero makes the next numbers the particle's velocity.
            drawing.shape()
                    .particles(
                            random,
                            (x, y, z, vx, vy, vz) ->
                                    list.add(
                                            packet(
                                                    particle,
                                                    eye,
                                                    drawing.warning(),
                                                    new Vec3(x, y, z),
                                                    new Vec3(vx, vy, vz),
                                                    1,
                                                    0)));
        }
        shareWarnings(warnings.values(), limit - sent.size(), sent);
        int left = Math.max(0, limit - sent.size());
        evenly(clouds, Math.min(clouds.size(), (left + 1) / 2), sent);
        left = Math.max(0, limit - sent.size());
        evenly(dots, Math.min(dots.size(), left), sent);
        return sent;
    }

    private static void shareWarnings(
            Iterable<List<ClientboundLevelParticlesPacket>> shapes,
            int limit,
            List<ClientboundLevelParticlesPacket> into) {
        int least = 0;
        int more = 0;
        for (List<ClientboundLevelParticlesPacket> shape : shapes) {
            least += Math.min(WARNING_LEAST, shape.size());
            more += Math.max(0, shape.size() - WARNING_LEAST);
        }
        double share = more == 0 ? 0 : Math.clamp((double) (limit - least) / more, 0, 1);
        for (List<ClientboundLevelParticlesPacket> shape : shapes) {
            int keep =
                    Math.min(WARNING_LEAST, shape.size())
                            + (int) (Math.max(0, shape.size() - WARNING_LEAST) * share);
            evenly(shape, keep, into);
        }
    }

    /** Adds this many of them, from the first to the last, evenly. */
    private static void evenly(
            List<ClientboundLevelParticlesPacket> from,
            int count,
            List<ClientboundLevelParticlesPacket> into) {
        for (int i = 0; i < count; i++) {
            int at = count == 1 ? 0 : (int) ((long) i * (from.size() - 1) / (count - 1));
            into.add(from.get(at));
        }
    }

    private static ClientboundLevelParticlesPacket packet(
            ParticleOptions particle,
            Vec3 eye,
            boolean warning,
            Vec3 at,
            Vec3 spread,
            double speed,
            int count) {
        // A game shows nothing this far off unless the packet says to.
        boolean far = warning && at.distanceTo(eye) >= Effects.RANGE;
        return new ClientboundLevelParticlesPacket(
                particle,
                far,
                at.x,
                at.y,
                at.z,
                (float) spread.x,
                (float) spread.y,
                (float) spread.z,
                (float) speed,
                count);
    }
}
