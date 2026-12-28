package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What players' games are told of ground that breaks away. */
public final class BreakMessages {
    /** As many flying blocks as one message may hold. */
    static final int MOST_PIECES = 64;

    private static final int LONGEST_SHAPE = 1 << 16;
    private static final int MOST_TOWERS = 64;

    private static final StreamCodec<ByteBuf, Tower> TOWER =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    Tower::x,
                    ByteBufCodecs.VAR_INT,
                    Tower::z,
                    ByteBufCodecs.VAR_INT.map(
                            radius -> Math.clamp(radius, 0, 16), radius -> radius),
                    Tower::radius,
                    ByteBufCodecs.VAR_INT,
                    Tower::height,
                    Tower::new);

    private BreakMessages() {}

    /**
     * This ground will go, or is going.
     *
     * @param shape the shape's file, from which the ground follows
     * @param age how many ticks ago the warning began
     * @param struck how many ticks ago the blow fell, or -1 as long as it hasn't
     * @param towers those on it, which don't go with the ground
     */
    public record Warning(
            UUID part,
            ResourceLocation id,
            String shape,
            Vec3 blow,
            int age,
            int total,
            int struck,
            List<Tower> towers)
            implements CustomPacketPayload {
        public static final Type<Warning> TYPE = new Type<>(SlopBosses.id("break_warning"));
        static final StreamCodec<RegistryFriendlyByteBuf, Warning> CODEC =
                StreamCodec.of(
                        (buf, m) -> {
                            UUIDUtil.STREAM_CODEC.encode(buf, m.part);
                            buf.writeResourceLocation(m.id);
                            buf.writeUtf(m.shape, LONGEST_SHAPE);
                            buf.writeVec3(m.blow);
                            buf.writeVarInt(m.age);
                            buf.writeVarInt(m.total);
                            buf.writeVarInt(m.struck);
                            TOWER.apply(ByteBufCodecs.list(MOST_TOWERS)).encode(buf, m.towers);
                        },
                        buf ->
                                new Warning(
                                        UUIDUtil.STREAM_CODEC.decode(buf),
                                        buf.readResourceLocation(),
                                        buf.readUtf(LONGEST_SHAPE),
                                        buf.readVec3(),
                                        buf.readVarInt(),
                                        buf.readVarInt(),
                                        buf.readVarInt(),
                                        TOWER.apply(ByteBufCodecs.list(MOST_TOWERS)).decode(buf)));

        @Override
        public Type<Warning> type() {
            return TYPE;
        }
    }

    /** Nothing is to be marked any more. */
    public record Over(UUID part) implements CustomPacketPayload {
        public static final Type<Over> TYPE = new Type<>(SlopBosses.id("break_over"));
        static final StreamCodec<RegistryFriendlyByteBuf, Over> CODEC =
                UUIDUtil.STREAM_CODEC.<RegistryFriendlyByteBuf>cast().map(Over::new, Over::part);

        @Override
        public Type<Over> type() {
            return TYPE;
        }
    }

    /** A block that comes back to its place. Only to look at. */
    public record Piece(BlockPos pos, BlockState state) {}

    public record Pieces(List<Piece> pieces) implements CustomPacketPayload {
        public static final Type<Pieces> TYPE = new Type<>(SlopBosses.id("break_pieces"));
        static final StreamCodec<RegistryFriendlyByteBuf, Pieces> CODEC =
                StreamCodec.of(
                        (buf, m) -> {
                            buf.writeVarInt(m.pieces.size());
                            for (Piece piece : m.pieces) {
                                buf.writeBlockPos(piece.pos);
                                buf.writeVarInt(Block.getId(piece.state));
                            }
                        },
                        buf -> {
                            int size = Math.min(buf.readVarInt(), MOST_PIECES);
                            List<Piece> pieces = new ArrayList<>();
                            for (int i = 0; i < size; i++) {
                                BlockPos pos = buf.readBlockPos();
                                pieces.add(new Piece(pos, Block.stateById(buf.readVarInt())));
                            }
                            return new Pieces(pieces);
                        });

        @Override
        public Type<Pieces> type() {
            return TYPE;
        }
    }

    /** This tower falls, away from there. The game that hears it still has its blocks. */
    public record Topple(Tower tower, Vec3 from) implements CustomPacketPayload {
        public static final Type<Topple> TYPE = new Type<>(SlopBosses.id("break_topple"));
        static final StreamCodec<RegistryFriendlyByteBuf, Topple> CODEC =
                StreamCodec.of(
                        (buf, m) -> {
                            TOWER.encode(buf, m.tower);
                            buf.writeVec3(m.from);
                        },
                        buf -> new Topple(TOWER.decode(buf), buf.readVec3()));

        @Override
        public Type<Topple> type() {
            return TYPE;
        }
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(Topple.TYPE, Topple.CODEC);
        PayloadTypeRegistry.playS2C().register(Warning.TYPE, Warning.CODEC);
        PayloadTypeRegistry.playS2C().register(Over.TYPE, Over.CODEC);
        PayloadTypeRegistry.playS2C().register(Pieces.TYPE, Pieces.CODEC);
    }

    static void send(ServerPlayer player, CustomPacketPayload message) {
        if (ServerPlayNetworking.canSend(player, message.type())) {
            ServerPlayNetworking.send(player, message);
        }
    }
}
