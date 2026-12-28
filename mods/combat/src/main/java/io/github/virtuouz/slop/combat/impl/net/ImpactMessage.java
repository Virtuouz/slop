package io.github.virtuouz.slop.combat.impl.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A blow met somebody. The direction is in the world. Several blows at the same moment, such as
 * those of both hands, are one.
 *
 * @param number the swing's, or a move's action
 * @param blow which of the blows in the move's node it is, from 0, and 0 for a swing. Of several at
 *     once the last
 */
public record ImpactMessage(
        int attacker,
        int number,
        int blow,
        int target,
        Reaction reaction,
        float x,
        float z,
        float tilt,
        float force)
        implements CustomPacketPayload {
    public enum Reaction {
        NONE,
        FLINCH,
        STAGGER,
        THROW,
        LIFT,
        DUCK;

        /** Whether the enemy only sways and keeps its feet on the ground. */
        public boolean stands() {
            return this == FLINCH || this == STAGGER || this == DUCK;
        }
    }

    public static final Type<ImpactMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "impact"));

    static final StreamCodec<FriendlyByteBuf, ImpactMessage> CODEC =
            StreamCodec.of(
                    (to, m) -> {
                        to.writeVarInt(m.attacker);
                        to.writeVarInt(m.number);
                        to.writeVarInt(m.blow);
                        to.writeVarInt(m.target);
                        to.writeEnum(m.reaction);
                        to.writeFloat(m.x);
                        to.writeFloat(m.z);
                        to.writeFloat(m.tilt);
                        to.writeFloat(m.force);
                    },
                    from ->
                            new ImpactMessage(
                                    from.readVarInt(),
                                    from.readVarInt(),
                                    from.readVarInt(),
                                    from.readVarInt(),
                                    from.readEnum(Reaction.class),
                                    from.readFloat(),
                                    from.readFloat(),
                                    from.readFloat(),
                                    from.readFloat()));

    @Override
    public Type<ImpactMessage> type() {
        return TYPE;
    }
}
