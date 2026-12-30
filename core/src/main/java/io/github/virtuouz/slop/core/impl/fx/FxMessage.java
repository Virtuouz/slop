package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.SlopCore;
import io.netty.handler.codec.DecoderException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What the server says about one effect. {@link #BEGIN} carries everything, also for a player who
 * comes late; {@link #CHANGE} strength and values; {@link #END} whether it goes softly.
 *
 * @param second the far target of an effect between two, or null
 * @param age ticks it has been there already
 */
public record FxMessage(
        int what,
        int number,
        ResourceLocation effect,
        Target first,
        @Nullable Target second,
        float age,
        float strength,
        Map<String, Float> values,
        boolean softly)
        implements CustomPacketPayload {
    public static final int BEGIN = 0;
    public static final int CHANGE = 1;
    public static final int END = 2;
    public static final int MOST_VALUES = 16;

    /**
     * A mob or a place.
     *
     * @param entity its number in this player's game, or negative for a place
     */
    public record Target(int entity, Vec3 place, float yaw) {
        public static Target of(net.minecraft.world.entity.Entity entity) {
            return new Target(entity.getId(), entity.position(), entity.getYRot());
        }

        // Negative targets already carry a position and yaw. Keep -1 for a plain spot.
        public static Target spot(Vec3 at, float yaw, @Nullable BlockState surface) {
            return new Target(surface == null ? -1 : -2 - Block.getId(surface), at, yaw);
        }

        @Nullable
        public BlockState surface() {
            return entity < -1 ? Block.stateById(-2 - entity) : null;
        }

        public boolean isPlace() {
            return entity < 0;
        }

        static void write(FriendlyByteBuf buf, Target target) {
            buf.writeVarInt(target.entity + 1);
            if (target.isPlace()) {
                buf.writeVec3(target.place);
                buf.writeFloat(target.yaw);
            }
        }

        static Target read(FriendlyByteBuf buf) {
            int entity = buf.readVarInt() - 1;
            return entity >= 0
                    ? new Target(entity, Vec3.ZERO, 0)
                    : new Target(entity, buf.readVec3(), buf.readFloat());
        }
    }

    public static final Type<FxMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "fx"));

    public static final StreamCodec<FriendlyByteBuf, FxMessage> CODEC =
            StreamCodec.of(FxMessage::write, FxMessage::read);

    private static final ResourceLocation NONE =
            ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "none");

    public static FxMessage change(int number, float strength, Map<String, Float> values) {
        return new FxMessage(CHANGE, number, NONE, null, null, 0, strength, values, false);
    }

    public static FxMessage end(int number, boolean softly) {
        return new FxMessage(END, number, NONE, null, null, 0, 0, Map.of(), softly);
    }

    @Override
    public Type<FxMessage> type() {
        return TYPE;
    }

    private static void write(FriendlyByteBuf buf, FxMessage message) {
        buf.writeByte(message.what);
        buf.writeVarInt(message.number);
        if (message.what == END) {
            buf.writeBoolean(message.softly);
            return;
        }
        if (message.what == BEGIN) {
            buf.writeResourceLocation(message.effect);
            Target.write(buf, message.first);
            buf.writeBoolean(message.second != null);
            if (message.second != null) {
                Target.write(buf, message.second);
            }
            buf.writeFloat(message.age);
        }
        buf.writeFloat(message.strength);
        buf.writeVarInt(message.values.size());
        message.values.forEach((name, value) -> {
            buf.writeUtf(name, 32);
            buf.writeFloat(value);
        });
    }

    private static FxMessage read(FriendlyByteBuf buf) {
        int what = buf.readByte();
        int number = buf.readVarInt();
        if (what == END) {
            return end(number, buf.readBoolean());
        }
        if (what != BEGIN && what != CHANGE) {
            throw new DecoderException("no such effect message: " + what);
        }
        ResourceLocation effect = NONE;
        Target first = null, second = null;
        float age = 0;
        if (what == BEGIN) {
            effect = buf.readResourceLocation();
            first = Target.read(buf);
            if (buf.readBoolean()) {
                second = Target.read(buf);
            }
            age = buf.readFloat();
        }
        float strength = buf.readFloat();
        int count = buf.readVarInt();
        if (count < 0 || count > MOST_VALUES) {
            throw new DecoderException("too many values: " + count);
        }
        Map<String, Float> values = new HashMap<>();
        for (int i = 0; i < count; i++) {
            values.put(buf.readUtf(32), buf.readFloat());
        }
        return new FxMessage(what, number, effect, first, second, age, strength, values, false);
    }
}
