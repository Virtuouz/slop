package io.github.virtuouz.slop.bosses.sky;

import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The whole state of one break made with {@link SkyBreaks}. The ages are in ticks before now, NaN
 * for what has not happened.
 */
public record SkyMessage(
        UUID id, boolean remove, SkyPane pane, float crack, float broken, float close, float ticks)
        implements CustomPacketPayload {
    public static final Type<SkyMessage> TYPE = new Type<>(SlopBosses.id("sky"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SkyMessage> CODEC =
            StreamCodec.of(
                    (buf, m) -> {
                        buf.writeUUID(m.id);
                        buf.writeBoolean(m.remove);
                        m.pane.write(buf);
                        buf.writeFloat(m.crack);
                        buf.writeFloat(m.broken);
                        buf.writeFloat(m.close);
                        buf.writeFloat(m.ticks);
                    },
                    buf ->
                            new SkyMessage(
                                    buf.readUUID(),
                                    buf.readBoolean(),
                                    SkyPane.read(buf),
                                    buf.readFloat(),
                                    buf.readFloat(),
                                    buf.readFloat(),
                                    buf.readFloat()));

    @Override
    public Type<SkyMessage> type() {
        return TYPE;
    }
}
