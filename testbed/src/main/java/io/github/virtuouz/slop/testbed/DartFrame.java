package io.github.virtuouz.slop.testbed;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Each tracking client, including a new arrival, gets a whole interval. Zero means at rest. */
record DartFrame(
        int actor,
        boolean extended,
        int blow,
        Vec3 from,
        Vec3 to,
        DartMotion clip,
        float time,
        int age,
        Route route)
        implements CustomPacketPayload {
    DartFrame(int actor, boolean extended, int blow, Vec3 from, Vec3 to) {
        this(actor, extended, blow, from, to, extended ? DartMotion.LONG : DartMotion.SHORT, 0, 0);
    }

    DartFrame(
            int actor,
            boolean extended,
            int blow,
            Vec3 from,
            Vec3 to,
            DartMotion clip,
            float time,
            int age) {
        this(actor, extended, blow, from, to, clip, time, age, null);
    }

    // Horizontal approach and stab endpoints are known before a teleport arrives.
    record Route(Vec3 start, Vec3 front, Vec3 back, int ticks) {
        Vec3 at(double t, boolean through) {
            double duration = ticks + (through ? 8 : 0);
            if (t <= 0) return start;
            if (t >= duration) return through ? back : front;
            double approach = Math.min(1, t / ticks);
            // Ease in over three ticks, then catch up with the server's linear path.
            double x = Math.min(1, t / Math.min(3, ticks));
            approach *= x * (2 - x);
            Vec3 pos = start.lerp(front, approach).add(0, .36 * Math.sin(Math.PI * approach), 0);
            if (!through) return pos;
            // Lead the damped model slightly on the final stab. Ease to zero
            // before the last acknowledgement without crossing the endpoint.
            double u = Math.clamp((t - ticks) / 6.25, 0, 1);
            return pos.add(back.subtract(front).scale(u + u * u * (1 - u)));
        }
    }

    // Attacks occupy 1 through 5. A hook stays attached at the server anchor.
    static final int HOOK = 6;
    static final Type<DartFrame> TYPE = new Type<>(DartTrial.id("dart_frame"));
    static final StreamCodec<FriendlyByteBuf, DartFrame> CODEC =
            StreamCodec.of(
                    (b, f) -> {
                        b.writeVarInt(f.actor);
                        b.writeBoolean(f.extended);
                        b.writeVarInt(f.blow);
                        b.writeVec3(f.from);
                        b.writeVec3(f.to);
                        b.writeEnum(f.clip);
                        b.writeFloat(f.time);
                        b.writeVarInt(f.age);
                        b.writeBoolean(f.route != null);
                        if (f.route != null) {
                            b.writeVec3(f.route.start);
                            b.writeVec3(f.route.front);
                            b.writeVec3(f.route.back);
                            b.writeVarInt(f.route.ticks);
                        }
                    },
                    b ->
                            new DartFrame(
                                    b.readVarInt(),
                                    b.readBoolean(),
                                    b.readVarInt(),
                                    b.readVec3(),
                                    b.readVec3(),
                                    b.readEnum(DartMotion.class),
                                    b.readFloat(),
                                    b.readVarInt(),
                                    b.readBoolean()
                                            ? new Route(
                                                    b.readVec3(),
                                                    b.readVec3(),
                                                    b.readVec3(),
                                                    b.readVarInt())
                                            : null));

    public Type<DartFrame> type() {
        return TYPE;
    }

    Vec3 tip(double partial) {
        return from.lerp(to, partial);
    }
}
