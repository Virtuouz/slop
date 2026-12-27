package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The server confirms a hit. Only this makes sparks and the short hold.
 *
 * @param contact its time counts from the start of the node, as the two games' clocks differ
 * @param hurt whether it did damage, or a guard or a roll stopped it
 */
public record ContactMessage(Contact contact, boolean hurt) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ContactMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "move_contact"));

    public static final StreamCodec<FriendlyByteBuf, ContactMessage> CODEC =
            StreamCodec.of(
                    (to, message) -> {
                        Contact contact = message.contact;
                        to.writeVarInt(contact.attacker());
                        to.writeVarInt(contact.action());
                        to.writeUtf(contact.blow(), 32);
                        to.writeEnum(contact.side());
                        to.writeFloat((float) contact.time());
                        to.writeVarInt(contact.victim());
                        to.writeVec3(contact.place());
                        to.writeBoolean(message.hurt);
                    },
                    from ->
                            new ContactMessage(
                                    new Contact(
                                            from.readVarInt(),
                                            from.readVarInt(),
                                            from.readUtf(32),
                                            from.readEnum(Graph.Side.class),
                                            from.readFloat(),
                                            from.readVarInt(),
                                            from.readVec3()),
                                    from.readBoolean()));

    @Override
    public CustomPacketPayload.Type<ContactMessage> type() {
        return TYPE;
    }
}
