package io.github.virtuouz.slop.packs.impl;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

/** How a worn pack is drawn, for everybody. The wearer chooses. */
public enum PackLook implements StringRepresentable {
    FULL,
    SMALL,
    HIDDEN;

    public static final Codec<PackLook> CODEC = StringRepresentable.fromEnum(PackLook::values);

    static final StreamCodec<ByteBuf, PackLook> STREAM_CODEC =
            ByteBufCodecs.idMapper(
                    ByIdMap.continuous(
                            PackLook::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO),
                    PackLook::ordinal);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
