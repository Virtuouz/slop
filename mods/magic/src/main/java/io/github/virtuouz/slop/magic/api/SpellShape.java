package io.github.virtuouz.slop.magic.api;

import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.Messages;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * One drawing, sent again with the same number when it changes and at least every ten ticks for
 * newcomers. No entities, blocks or saved state. All distances in blocks, age and time left in
 * ticks. A target of zero means a fixed place. Each painter decides how to read the dimensions and
 * way.
 */
public record SpellShape(
        int number,
        ResourceLocation painter,
        Vec3 at,
        Vec3 way,
        int target,
        float width,
        float height,
        float health,
        int hits,
        int age,
        int left) {
    private static final AtomicInteger NEXT = new AtomicInteger();
    private static final double RANGE = 64;

    public static int next() {
        return NEXT.incrementAndGet();
    }

    public enum Side {
        OWN,
        FRIEND,
        FOE
    }

    /** Each viewer gets the caster's standing with them by the same rule as gems. */
    public void show(Cast cast) {
        for (ServerPlayer viewer : cast.level().players()) {
            if (viewer.distanceToSqr(at) <= RANGE * RANGE) {
                Side side =
                        viewer == cast.caster()
                                ? Side.OWN
                                : Effects.areFriends(cast.caster(), viewer)
                                        ? Side.FRIEND
                                        : Side.FOE;
                Messages.send(
                        viewer,
                        new View(this, cast.caster().getId(), cast.color(), side, cast.texture()));
            }
        }
    }

    public record View(
            SpellShape shape, int owner, int color, Side side, Optional<ResourceLocation> texture)
            implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(SlopMagic.id("shape"));
        public static final StreamCodec<FriendlyByteBuf, View> CODEC =
                StreamCodec.ofMember(View::write, View::read);

        @Override
        public Type<View> type() {
            return TYPE;
        }

        private void write(FriendlyByteBuf out) {
            out.writeVarInt(shape.number);
            out.writeResourceLocation(shape.painter);
            out.writeVec3(shape.at);
            out.writeVector3f(shape.way.toVector3f());
            out.writeVarInt(shape.target);
            out.writeFloat(shape.width);
            out.writeFloat(shape.height);
            out.writeFloat(shape.health);
            out.writeVarInt(shape.hits);
            out.writeVarInt(shape.age);
            out.writeVarInt(shape.left);
            out.writeVarInt(owner);
            out.writeInt(color);
            out.writeEnum(side);
            out.writeOptional(texture, FriendlyByteBuf::writeResourceLocation);
        }

        private static View read(FriendlyByteBuf in) {
            SpellShape shape =
                    new SpellShape(
                            in.readVarInt(),
                            in.readResourceLocation(),
                            in.readVec3(),
                            new Vec3(in.readVector3f()),
                            in.readVarInt(),
                            in.readFloat(),
                            in.readFloat(),
                            in.readFloat(),
                            in.readVarInt(),
                            in.readVarInt(),
                            in.readVarInt());
            return new View(
                    shape,
                    in.readVarInt(),
                    in.readInt(),
                    in.readEnum(Side.class),
                    in.readOptional(FriendlyByteBuf::readResourceLocation));
        }
    }
}
