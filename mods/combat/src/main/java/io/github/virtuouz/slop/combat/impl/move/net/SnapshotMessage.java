package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Timing;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Full state after spawn or correction. The current facing can differ from the throw lock. */
public record SnapshotMessage(
        int entity,
        MoveHeader header,
        long tick,
        Stand at,
        boolean ground,
        boolean holding,
        boolean rolling,
        double rollEnd,
        Vec3 rollDirection,
        Protection protection,
        Guard guard,
        String reason,
        List<Anchor> anchors,
        Optional<Active> active)
        implements CustomPacketPayload {
    /** Inclusive server ticks. An empty span ends before it starts. */
    public record Protection(long start, long last) {
        public static final Protection NONE = new Protection(0, -1);

        public boolean covers(long tick) {
            return tick >= start && tick <= last;
        }
    }

    public enum Guard {
        DOWN,
        WEAPON,
        SHIELD
    }

    public record Anchor(String name, Vec3 feet, double yaw) {}

    public record Active(
            RunMessage run,
            double start,
            double phase,
            String entry,
            double offset,
            Timing timing,
            int aerials,
            boolean hung) {
        public Active(
                RunMessage run,
                double start,
                double phase,
                String entry,
                double offset,
                Timing timing) {
            this(run, start, phase, entry, offset, timing, 0, false);
        }
    }

    public SnapshotMessage {
        anchors = List.copyOf(anchors);
    }

    public static final Type<SnapshotMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "move_snapshot"));
    public static final StreamCodec<FriendlyByteBuf, SnapshotMessage> CODEC =
            StreamCodec.of(SnapshotMessage::write, SnapshotMessage::read);

    private static void write(FriendlyByteBuf out, SnapshotMessage m) {
        out.writeVarInt(m.entity);
        m.header.write(out);
        out.writeVarLong(m.tick);
        out.writeVec3(m.at.feet());
        out.writeDouble(m.at.yaw());
        out.writeDouble(m.at.pitch());
        out.writeBoolean(m.ground);
        out.writeBoolean(m.holding);
        out.writeBoolean(m.rolling);
        out.writeDouble(m.rollEnd);
        out.writeVec3(m.rollDirection);
        out.writeVarLong(m.protection.start());
        out.writeVarLong(m.protection.last());
        out.writeEnum(m.guard);
        out.writeUtf(m.reason, 64);
        out.writeCollection(
                m.anchors,
                (buf, a) -> {
                    buf.writeUtf(a.name, 64);
                    buf.writeVec3(a.feet);
                    buf.writeDouble(a.yaw);
                });
        out.writeOptional(
                m.active,
                (buf, a) -> {
                    RunMessage.CODEC.encode(buf, a.run);
                    buf.writeDouble(a.start);
                    buf.writeDouble(a.phase);
                    buf.writeUtf(a.entry, 64);
                    buf.writeDouble(a.offset);
                    buf.writeCollection(a.timing.file(), FriendlyByteBuf::writeDouble);
                    buf.writeCollection(a.timing.real(), FriendlyByteBuf::writeDouble);
                    buf.writeVarInt(a.aerials);
                    buf.writeBoolean(a.hung);
                });
    }

    private static SnapshotMessage read(FriendlyByteBuf in) {
        return new SnapshotMessage(
                in.readVarInt(),
                MoveHeader.read(in),
                in.readVarLong(),
                new Stand(in.readVec3(), in.readDouble(), in.readDouble()),
                in.readBoolean(),
                in.readBoolean(),
                in.readBoolean(),
                in.readDouble(),
                in.readVec3(),
                new Protection(in.readVarLong(), in.readVarLong()),
                in.readEnum(Guard.class),
                in.readUtf(64),
                in.readList(buf -> new Anchor(buf.readUtf(64), buf.readVec3(), buf.readDouble())),
                in.readOptional(buf ->
                        new Active(
                                RunMessage.CODEC.decode(buf),
                                buf.readDouble(),
                                buf.readDouble(),
                                buf.readUtf(64),
                                buf.readDouble(),
                                new Timing(
                                        List.copyOf(buf.readList(FriendlyByteBuf::readDouble)),
                                        List.copyOf(buf.readList(FriendlyByteBuf::readDouble))),
                                buf.readVarInt(),
                                buf.readBoolean())));
    }

    @Override
    public Type<SnapshotMessage> type() {
        return TYPE;
    }

    /** An owner that ran out of prediction history can ask only for its own state. */
    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "move_resync"));

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }
}
