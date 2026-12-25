package io.github.virtuouz.slop.bosses.field;

import io.github.virtuouz.slop.bosses.SlopBosses;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What the server tells a player's game about force fields. */
public final class FieldMessages {
    private FieldMessages() {}

    /** A field is there. */
    public record Start(
            int id,
            ResourceKey<Level> dimension,
            Vec3 center,
            FieldType field,
            int ticksLeft,
            float strength)
            implements CustomPacketPayload {
        public static final Type<Start> TYPE = new Type<>(SlopBosses.id("field"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Start::id,
                        ResourceKey.streamCodec(Registries.DIMENSION),
                        Start::dimension,
                        ByteBufCodecs.fromCodec(Vec3.CODEC),
                        Start::center,
                        ByteBufCodecs.fromCodecWithRegistries(FieldType.CODEC),
                        Start::field,
                        ByteBufCodecs.VAR_INT,
                        Start::ticksLeft,
                        ByteBufCodecs.FLOAT,
                        Start::strength,
                        Start::new);

        @Override
        public Type<Start> type() {
            return TYPE;
        }
    }

    /** A field is gone. */
    public record End(int id) implements CustomPacketPayload {
        public static final Type<End> TYPE = new Type<>(SlopBosses.id("field_end"));
        public static final StreamCodec<RegistryFriendlyByteBuf, End> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, End::id, End::new);

        @Override
        public Type<End> type() {
            return TYPE;
        }
    }

    /** What a field has of the player this is sent to. */
    public record Held(int id, boolean held, int freeTicks) implements CustomPacketPayload {
        public static final Type<Held> TYPE = new Type<>(SlopBosses.id("field_grip"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Held> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Held::id,
                        ByteBufCodecs.BOOL,
                        Held::held,
                        ByteBufCodecs.VAR_INT,
                        Held::freeTicks,
                        Held::new);

        @Override
        public Type<Held> type() {
            return TYPE;
        }
    }

    /** A field got weaker or stronger. */
    public record Strength(int id, float strength) implements CustomPacketPayload {
        public static final Type<Strength> TYPE = new Type<>(SlopBosses.id("field_strength"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Strength> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Strength::id,
                        ByteBufCodecs.FLOAT,
                        Strength::strength,
                        Strength::new);

        @Override
        public Type<Strength> type() {
            return TYPE;
        }
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(Strength.TYPE, Strength.CODEC);
        PayloadTypeRegistry.playS2C().register(Start.TYPE, Start.CODEC);
        PayloadTypeRegistry.playS2C().register(End.TYPE, End.CODEC);
        PayloadTypeRegistry.playS2C().register(Held.TYPE, Held.CODEC);
    }
}
