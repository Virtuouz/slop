package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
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

    private BreakMessages() {}

    /**
     * This ground will go, or is going.
     *
     * @param shape the shape's file, from which the ground follows
     * @param age how many ticks ago the warning began
     * @param struck how many ticks ago the blow fell, or -1 as long as it hasn't
     */
    public record Warning(
            UUID part, ResourceLocation id, String shape, Vec3 blow, int age, int total, int struck)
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
                        },
                        buf ->
                                new Warning(
                                        UUIDUtil.STREAM_CODEC.decode(buf),
                                        buf.readResourceLocation(),
                                        buf.readUtf(LONGEST_SHAPE),
                                        buf.readVec3(),
                                        buf.readVarInt(),
                                        buf.readVarInt(),
                                        buf.readVarInt()));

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

    /** A block that flies off, or comes back to its place. Only to look at. */
    public record Piece(BlockPos pos, BlockState state) {}

    /**
     * @param from where the blow fell nearest to them, away from which they fly
     * @param rising whether they come back
     */
    public record Pieces(Blow from, boolean rising, List<Piece> pieces)
            implements CustomPacketPayload {
        public static final Type<Pieces> TYPE = new Type<>(SlopBosses.id("break_pieces"));
        static final StreamCodec<RegistryFriendlyByteBuf, Pieces> CODEC =
                StreamCodec.of(
                        (buf, m) -> {
                            buf.writeVec3(m.from.at());
                            buf.writeVec3(m.from.half());
                            buf.writeBoolean(m.rising);
                            buf.writeVarInt(m.pieces.size());
                            for (Piece piece : m.pieces) {
                                buf.writeBlockPos(piece.pos);
                                buf.writeVarInt(Block.getId(piece.state));
                            }
                        },
                        buf -> {
                            Blow from = new Blow(buf.readVec3(), buf.readVec3());
                            boolean rising = buf.readBoolean();
                            int size = Math.min(buf.readVarInt(), MOST_PIECES);
                            List<Piece> pieces = new ArrayList<>();
                            for (int i = 0; i < size; i++) {
                                BlockPos pos = buf.readBlockPos();
                                pieces.add(new Piece(pos, Block.stateById(buf.readVarInt())));
                            }
                            return new Pieces(from, rising, pieces);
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
                            buf.writeVarInt(m.tower.x());
                            buf.writeVarInt(m.tower.z());
                            buf.writeVarInt(m.tower.radius());
                            buf.writeVarInt(m.tower.height());
                            buf.writeVec3(m.from);
                        },
                        buf ->
                                new Topple(
                                        new Tower(
                                                buf.readVarInt(),
                                                buf.readVarInt(),
                                                Math.clamp(buf.readVarInt(), 0, 16),
                                                buf.readVarInt()),
                                        buf.readVec3()));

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
