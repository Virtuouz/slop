package io.github.virtuouz.slop.core.impl.effect;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.effect.Shape;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * The drawings of one tick for one player. Places are written as short numbers counted from an
 * origin near the player, and each kind of particle only once. A message holds no more than {@link
 * #MOST_DRAWINGS} drawings of {@link #MOST_PARTICLES} particles, so that none can hold up a game.
 */
public record EffectsPayload(Vec3 origin, List<Drawing> drawings) implements CustomPacketPayload {
    public record Drawing(ParticleOptions particle, Shape shape, boolean warning) {}

    public static final int MOST_DRAWINGS = 4096;
    public static final int MOST_PARTICLES = 16384;

    public static final Type<EffectsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "effects"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EffectsPayload> CODEC =
            StreamCodec.of(EffectsPayload::write, EffectsPayload::read);

    @Override
    public Type<EffectsPayload> type() {
        return TYPE;
    }

    private static void write(RegistryFriendlyByteBuf buf, EffectsPayload payload) {
        Vec3 origin = payload.origin;
        buf.writeVec3(origin);
        List<ParticleOptions> particles = new ArrayList<>();
        int[] indices = new int[payload.drawings.size()];
        for (int i = 0; i < indices.length; i++) {
            ParticleOptions particle = payload.drawings.get(i).particle;
            int index = particles.indexOf(particle);
            if (index < 0) {
                index = particles.size();
                particles.add(particle);
            }
            indices[i] = index;
        }
        buf.writeVarInt(particles.size());
        particles.forEach(particle -> ParticleTypes.STREAM_CODEC.encode(buf, particle));
        buf.writeVarInt(indices.length);
        for (int i = 0; i < indices.length; i++) {
            Drawing drawing = payload.drawings.get(i);
            buf.writeVarInt(indices[i] * 2 + (drawing.warning ? 1 : 0));
            switch (drawing.shape) {
                case Shape.Dot dot -> {
                    buf.writeByte(0);
                    place(buf, origin, dot.at());
                }
                case Shape.Fling fling -> {
                    buf.writeByte(1);
                    place(buf, origin, fling.at());
                    place(buf, Vec3.ZERO, fling.velocity());
                }
                case Shape.Cloud cloud -> {
                    buf.writeByte(2);
                    place(buf, origin, cloud.at());
                    buf.writeVarInt(cloud.count());
                    place(buf, Vec3.ZERO, cloud.spread());
                    buf.writeFloat((float) cloud.speed());
                }
                case Shape.Line line -> {
                    buf.writeByte(3);
                    place(buf, origin, line.from());
                    place(buf, origin, line.to());
                    buf.writeFloat((float) line.spacing());
                }
                case Shape.Arc arc -> {
                    buf.writeByte(4);
                    place(buf, origin, arc.center());
                    buf.writeFloat((float) arc.radius());
                    buf.writeFloat((float) arc.start());
                    buf.writeFloat((float) arc.sweep());
                    buf.writeVarInt(arc.points());
                }
            }
        }
    }

    private static int count(RegistryFriendlyByteBuf buf) {
        int count = buf.readVarInt();
        if (count < 0 || count > MOST_DRAWINGS) {
            throw new DecoderException("too many drawings: " + count);
        }
        return count;
    }

    private static EffectsPayload read(RegistryFriendlyByteBuf buf) {
        Vec3 origin = buf.readVec3();
        int kinds = count(buf);
        List<ParticleOptions> particles = new ArrayList<>();
        for (int i = 0; i < kinds; i++) {
            particles.add(ParticleTypes.STREAM_CODEC.decode(buf));
        }
        int count = count(buf);
        List<Drawing> drawings = new ArrayList<>();
        long total = 0;
        for (int i = 0; i < count; i++) {
            int kind = buf.readVarInt();
            if (kind < 0 || kind / 2 >= particles.size()) {
                throw new DecoderException("no such particle: " + kind);
            }
            Shape shape =
                    switch (buf.readByte()) {
                        case 0 -> new Shape.Dot(place(buf, origin));
                        case 1 -> new Shape.Fling(place(buf, origin), place(buf, Vec3.ZERO));
                        case 2 ->
                                new Shape.Cloud(
                                        place(buf, origin),
                                        buf.readVarInt(),
                                        place(buf, Vec3.ZERO),
                                        buf.readFloat());
                        case 3 ->
                                new Shape.Line(
                                        place(buf, origin), place(buf, origin), buf.readFloat());
                        case 4 ->
                                new Shape.Arc(
                                        place(buf, origin),
                                        buf.readFloat(),
                                        buf.readFloat(),
                                        buf.readFloat(),
                                        buf.readVarInt());
                        default -> throw new DecoderException("unknown shape");
                    };
            total += shape.size();
            if (total > MOST_PARTICLES) {
                throw new DecoderException("too many particles");
            }
            drawings.add(new Drawing(particles.get(kind / 2), shape, kind % 2 == 1));
        }
        return new EffectsPayload(origin, drawings);
    }

    private static void place(RegistryFriendlyByteBuf buf, Vec3 origin, Vec3 at) {
        buf.writeFloat((float) (at.x - origin.x));
        buf.writeFloat((float) (at.y - origin.y));
        buf.writeFloat((float) (at.z - origin.z));
    }

    private static Vec3 place(RegistryFriendlyByteBuf buf, Vec3 origin) {
        return origin.add(buf.readFloat(), buf.readFloat(), buf.readFloat());
    }
}
