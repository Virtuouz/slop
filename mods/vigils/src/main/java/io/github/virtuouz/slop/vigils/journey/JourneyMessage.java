package io.github.virtuouz.slop.vigils.journey;

import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * How far somebody is, for everyone who sees them. Players' games count on by themselves until the
 * next one.
 *
 * @param who the player
 * @param picture what is drawn
 * @param stage what happened
 * @param done from 0 to 1
 * @param perTick how much is added each tick
 * @param fighting whether they are in a fight, when their view has to stay clear for longer
 * @param at where they stand
 * @param focus what the picture turns to
 */
public record JourneyMessage(
        UUID who,
        ResourceLocation picture,
        Stage stage,
        float done,
        float perTick,
        boolean fighting,
        Vec3 at,
        Vec3 focus)
        implements CustomPacketPayload {
    public enum Stage {
        /** It begins, or goes on at another pace. */
        GOES,
        /** A blow set it back. */
        HIT,
        /** Broken off. */
        STOPPED,
        /** Done, and the player is where they were. */
        DONE,
        /** They are gone from here. */
        LEFT,
        /** They have come out here. */
        CAME
    }

    public static final Type<JourneyMessage> TYPE = new Type<>(SlopVigils.id("journey"));
    public static final StreamCodec<FriendlyByteBuf, JourneyMessage> CODEC =
            StreamCodec.of(
                    (out, message) -> {
                        out.writeUUID(message.who);
                        out.writeResourceLocation(message.picture);
                        out.writeEnum(message.stage);
                        out.writeFloat(message.done);
                        out.writeFloat(message.perTick);
                        out.writeBoolean(message.fighting);
                        out.writeVec3(message.at);
                        out.writeVec3(message.focus);
                    },
                    in ->
                            new JourneyMessage(
                                    in.readUUID(),
                                    in.readResourceLocation(),
                                    in.readEnum(Stage.class),
                                    in.readFloat(),
                                    in.readFloat(),
                                    in.readBoolean(),
                                    in.readVec3(),
                                    in.readVec3()));

    @Override
    public Type<JourneyMessage> type() {
        return TYPE;
    }
}
