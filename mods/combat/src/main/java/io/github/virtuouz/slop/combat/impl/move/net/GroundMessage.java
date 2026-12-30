package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.GroundContact;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

public record GroundMessage(Visit visit, GroundContact contact) implements CustomPacketPayload {
    public static final Type<GroundMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "move_ground"));

    public static final StreamCodec<FriendlyByteBuf, GroundMessage> CODEC =
            StreamCodec.of(
                    (to, message) -> {
                        MoveHeader.writeVisit(to, message.visit);
                        GroundContact hit = message.contact;
                        to.writeVarInt(hit.attacker());
                        to.writeUtf(hit.blow(), 32);
                        to.writeEnum(hit.side());
                        to.writeDouble(hit.time());
                        to.writeDouble(hit.phase());
                        to.writeDouble(hit.clip());
                        to.writeVec3(hit.place());
                        to.writeEnum(hit.normal());
                        to.writeVarInt(Block.getId(hit.state()));
                        to.writeDouble(hit.speed());
                        to.writeByte(hit.impact());
                    },
                    from ->
                            new GroundMessage(
                                    MoveHeader.readVisit(from),
                                    new GroundContact(
                                            from.readVarInt(),
                                            from.readUtf(32),
                                            from.readEnum(Graph.Side.class),
                                            from.readDouble(),
                                            from.readDouble(),
                                            from.readDouble(),
                                            from.readVec3(),
                                            from.readEnum(Direction.class),
                                            Block.stateById(from.readVarInt()),
                                            from.readDouble(),
                                            from.readByte())));

    @Override
    public Type<GroundMessage> type() {
        return TYPE;
    }
}
