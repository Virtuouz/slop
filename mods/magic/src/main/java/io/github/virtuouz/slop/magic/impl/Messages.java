package io.github.virtuouz.slop.magic.impl;

import io.github.virtuouz.slop.core.api.config.SyncedSettings;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.trace.Grade;
import io.github.virtuouz.slop.magic.impl.trace.Judge;
import io.github.virtuouz.slop.magic.impl.trace.TracePoint;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** What the player's game and the server tell each other. */
public final class Messages {
    private static SyncedSettings<Settings> settings;

    private Messages() {}

    /** The server's settings, which the player's game draws and judges by. */
    public record Settings(MagicConfig config) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Settings> TYPE = payload("settings");
        static final StreamCodec<ByteBuf, Settings> CODEC =
                ByteBufCodecs.fromCodec(MagicConfig.CODEC).map(Settings::new, Settings::config);

        @Override
        public CustomPacketPayload.Type<Settings> type() {
            return TYPE;
        }
    }

    /** The player begins to trace a spell of the book in their hand. */
    public record Begin(int number, ResourceLocation spell) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Begin> TYPE = payload("begin");
        static final StreamCodec<ByteBuf, Begin> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Begin::number,
                        ResourceLocation.STREAM_CODEC,
                        Begin::spell,
                        Begin::new);

        @Override
        public CustomPacketPayload.Type<Begin> type() {
            return TYPE;
        }
    }

    /** The player gave a sigil up. */
    public record Stop(int number) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Stop> TYPE = payload("stop");
        static final StreamCodec<ByteBuf, Stop> CODEC =
                ByteBufCodecs.VAR_INT.map(Stop::new, Stop::number);

        @Override
        public CustomPacketPayload.Type<Stop> type() {
            return TYPE;
        }
    }

    /**
     * What the player drew. Anything else than a proper trace is read as one without points, which
     * is refused as nonsense, and not as an error, which would throw the player out.
     */
    public record Trace(int number, List<TracePoint> points) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Trace> TYPE = payload("trace");
        public static final StreamCodec<ByteBuf, Trace> CODEC =
                StreamCodec.of(Trace::write, Trace::read);

        public Trace {
            points = List.copyOf(points);
        }

        private static void write(ByteBuf buffer, Trace trace) {
            VarInt.write(buffer, trace.number);
            VarInt.write(buffer, trace.points.size());
            int before = 0;
            for (TracePoint point : trace.points) {
                buffer.writeShort(Math.round(point.x() * TracePoint.STEPS));
                buffer.writeShort(Math.round(point.y() * TracePoint.STEPS));
                VarInt.write(buffer, point.time() - before);
                before = point.time();
            }
        }

        private static Trace read(ByteBuf buffer) {
            int number = 0;
            List<TracePoint> points = new ArrayList<>();
            try {
                number = VarInt.read(buffer);
                int count = VarInt.read(buffer);
                int time = 0;
                for (int i = 0; i < count && count <= Judge.MOST_POINTS; i++) {
                    float x = buffer.readShort() / TracePoint.STEPS;
                    float y = buffer.readShort() / TracePoint.STEPS;
                    time = Math.addExact(time, VarInt.read(buffer));
                    points.add(new TracePoint(x, y, time));
                }
            } catch (RuntimeException e) {
                points.clear();
            }
            if (buffer.isReadable()) {
                points.clear();
                buffer.skipBytes(buffer.readableBytes());
            }
            return new Trace(number, points);
        }

        @Override
        public CustomPacketPayload.Type<Trace> type() {
            return TYPE;
        }
    }

    /** The attack key with a wand. */
    public record Attack() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Attack> TYPE = payload("attack");
        static final StreamCodec<ByteBuf, Attack> CODEC = StreamCodec.unit(new Attack());

        @Override
        public CustomPacketPayload.Type<Attack> type() {
            return TYPE;
        }
    }

    /** What the server makes of a trace. */
    public record Judged(int number, Grade grade) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Judged> TYPE = payload("judged");
        static final StreamCodec<ByteBuf, Judged> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Judged::number,
                        ByteBufCodecs.idMapper(i -> Grade.values()[i], Grade::ordinal),
                        Judged::grade,
                        Judged::new);

        @Override
        public CustomPacketPayload.Type<Judged> type() {
            return TYPE;
        }
    }

    /** The sigil or the spell in the hand is over, for whatever reason. */
    public record Ended(int number) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Ended> TYPE = payload("ended");
        static final StreamCodec<ByteBuf, Ended> CODEC =
                ByteBufCodecs.VAR_INT.map(Ended::new, Ended::number);

        @Override
        public CustomPacketPayload.Type<Ended> type() {
            return TYPE;
        }
    }

    /**
     * @param left ticks until the spell can be cast again
     * @param ticks how long that takes in all
     */
    public record Cooldown(ResourceLocation spell, int left, int ticks) {
        static final StreamCodec<ByteBuf, Cooldown> CODEC =
                StreamCodec.composite(
                        ResourceLocation.STREAM_CODEC,
                        Cooldown::spell,
                        ByteBufCodecs.VAR_INT,
                        Cooldown::left,
                        ByteBufCodecs.VAR_INT,
                        Cooldown::ticks,
                        Cooldown::new);
    }

    /** All cooldowns of the player that run. */
    public record Cooldowns(List<Cooldown> running) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Cooldowns> TYPE = payload("cooldowns");
        static final StreamCodec<ByteBuf, Cooldowns> CODEC =
                Cooldown.CODEC.apply(ByteBufCodecs.list()).map(Cooldowns::new, Cooldowns::running);

        @Override
        public CustomPacketPayload.Type<Cooldowns> type() {
            return TYPE;
        }
    }

    public record TrialKey(int key) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<TrialKey> TYPE = payload("trial_key");

        public CustomPacketPayload.Type<TrialKey> type() {
            return TYPE;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S()
                .register(TrialKey.TYPE, ByteBufCodecs.VAR_INT.map(TrialKey::new, TrialKey::key));
        ServerPlayNetworking.registerGlobalReceiver(
                TrialKey.TYPE,
                (message, context) -> Casting.skill(context.player(), message.key()));
        PayloadTypeRegistry.playS2C().register(SpellShape.View.TYPE, SpellShape.View.CODEC);
        settings =
                SyncedSettings.register(
                        Settings.TYPE,
                        Settings.CODEC,
                        () -> new Settings(MagicConfig.get()),
                        Parts.SETTINGS);
        PayloadTypeRegistry.playC2S().register(Begin.TYPE, Begin.CODEC);
        PayloadTypeRegistry.playC2S().register(Stop.TYPE, Stop.CODEC);
        PayloadTypeRegistry.playC2S().register(Trace.TYPE, Trace.CODEC);
        PayloadTypeRegistry.playC2S().register(Attack.TYPE, Attack.CODEC);
        PayloadTypeRegistry.playS2C().register(Judged.TYPE, Judged.CODEC);
        PayloadTypeRegistry.playS2C().register(Ended.TYPE, Ended.CODEC);
        PayloadTypeRegistry.playS2C().register(Cooldowns.TYPE, Cooldowns.CODEC);
        // All arrive on the server's thread.
        ServerPlayNetworking.registerGlobalReceiver(
                Begin.TYPE,
                (message, context) ->
                        Casting.begin(context.player(), message.number(), message.spell()));
        ServerPlayNetworking.registerGlobalReceiver(
                Stop.TYPE, (message, context) -> Casting.stop(context.player(), message.number()));
        ServerPlayNetworking.registerGlobalReceiver(
                Trace.TYPE,
                (message, context) ->
                        Casting.trace(context.player(), message.number(), message.points()));
        ServerPlayNetworking.registerGlobalReceiver(
                Attack.TYPE, (message, context) -> Casting.attack(context.player()));
    }

    /** For the player's game, which receives them. */
    public static SyncedSettings<Settings> settings() {
        return settings;
    }

    public static void send(ServerPlayer player, CustomPacketPayload message) {
        if (player.connection != null && ServerPlayNetworking.canSend(player, message.type())) {
            ServerPlayNetworking.send(player, message);
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payload(
            String name) {
        return new CustomPacketPayload.Type<>(SlopMagic.id(name));
    }
}
