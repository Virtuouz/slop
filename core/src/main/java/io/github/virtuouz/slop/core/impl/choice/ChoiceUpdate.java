package io.github.virtuouz.slop.core.impl.choice;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.choice.ChoiceEntry;
import io.github.virtuouz.slop.core.api.choice.ChoiceRow;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The whole row after the last request processed this tick. Empty clears the display. */
public record ChoiceUpdate(int number, Optional<View> view) implements CustomPacketPayload {
    public record View(ResourceLocation provider, ChoiceRow row, boolean locked) {}

    public static final Type<ChoiceUpdate> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "choices"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ChoiceEntry> ENTRY =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC,
                    ChoiceEntry::id,
                    ItemStack.STREAM_CODEC,
                    ChoiceEntry::icon,
                    ByteBufCodecs.VAR_INT,
                    ChoiceEntry::amount,
                    ByteBufCodecs.VAR_LONG,
                    ChoiceEntry::readyAt,
                    ByteBufCodecs.VAR_INT,
                    ChoiceEntry::restTicks,
                    ChoiceEntry::new);
    private static final StreamCodec<RegistryFriendlyByteBuf, ChoiceRow> ROW =
            StreamCodec.composite(
                    ENTRY.apply(ByteBufCodecs.list(ChoiceRow.MAX_ENTRIES)),
                    ChoiceRow::entries,
                    ByteBufCodecs.VAR_INT,
                    ChoiceRow::active,
                    ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC),
                    ChoiceRow::selected,
                    ChoiceRow::new);
    private static final StreamCodec<RegistryFriendlyByteBuf, View> VIEW =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC,
                    View::provider,
                    ROW,
                    View::row,
                    ByteBufCodecs.BOOL,
                    View::locked,
                    View::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, ChoiceUpdate> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    ChoiceUpdate::number,
                    ByteBufCodecs.optional(VIEW),
                    ChoiceUpdate::view,
                    ChoiceUpdate::new);

    @Override
    public Type<ChoiceUpdate> type() {
        return TYPE;
    }
}
