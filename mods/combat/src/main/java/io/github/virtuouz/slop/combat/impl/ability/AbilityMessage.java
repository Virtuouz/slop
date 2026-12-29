package io.github.virtuouz.slop.combat.impl.ability;

import io.github.virtuouz.slop.combat.SlopCombat;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * What a player's game has to know of its own abilities: which of them rest and for how long, and
 * the lock after the last one. Its own game counts the ticks down.
 *
 * @param resting each ability whose cooldown runs
 * @param lock ticks for which abilities of other kinds of weapon are shut
 * @param spared the kind of weapon whose abilities the lock leaves open
 */
public record AbilityMessage(List<Resting> resting, int lock, Optional<ResourceLocation> spared)
        implements CustomPacketPayload {
    /** No message holds more than this. */
    public static final int MOST = 32;

    /**
     * @param left ticks until it is ready
     * @param whole ticks of the whole cooldown
     */
    public record Resting(ResourceLocation ability, int left, int whole) {}

    public static final CustomPacketPayload.Type<AbilityMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "abilities"));

    public static final StreamCodec<FriendlyByteBuf, AbilityMessage> CODEC =
            StreamCodec.of(
                    (to, message) -> {
                        to.writeVarInt(message.resting.size());
                        for (Resting one : message.resting) {
                            to.writeResourceLocation(one.ability);
                            to.writeVarInt(one.left);
                            to.writeVarInt(one.whole);
                        }
                        to.writeVarInt(message.lock);
                        to.writeOptional(message.spared, FriendlyByteBuf::writeResourceLocation);
                    },
                    from -> {
                        int size = from.readVarInt();
                        if (size < 0 || size > MOST) {
                            throw new IllegalArgumentException("Too many abilities: " + size);
                        }
                        Resting[] resting = new Resting[size];
                        for (int i = 0; i < size; i++) {
                            resting[i] =
                                    new Resting(
                                            from.readResourceLocation(),
                                            from.readVarInt(),
                                            from.readVarInt());
                        }
                        return new AbilityMessage(
                                List.of(resting),
                                from.readVarInt(),
                                from.readOptional(FriendlyByteBuf::readResourceLocation));
                    });

    public AbilityMessage {
        resting = List.copyOf(resting);
    }

    @Override
    public CustomPacketPayload.Type<AbilityMessage> type() {
        return TYPE;
    }
}
