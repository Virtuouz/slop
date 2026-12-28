package io.github.virtuouz.slop.packs.impl;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

/** The six packs, each made from the one before it. */
public enum PackKind {
    LEATHER,
    COPPER,
    IRON,
    STEEL,
    DIAMOND,
    NETHERITE;

    public static final List<PackKind> ALL = List.of(values());

    static final StreamCodec<ByteBuf, PackKind> STREAM_CODEC =
            ByteBufCodecs.idMapper(
                    ByIdMap.continuous(
                            PackKind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.CLAMP),
                    PackKind::ordinal);

    /** As in the names of files and settings. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
