package io.github.virtuouz.slop.core.api.unique;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/** Fields shared by a plain item and a mod's own recipe. */
public record Unique(
        Optional<ResourceLocation> ability,
        Optional<ResourceLocation> frame,
        List<Look> looks,
        List<Source> sources) {
    public enum Kind implements StringRepresentable {
        BOSS,
        EVENT,
        CARRIER,
        CHEST,
        TRADE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** One model per step. A renderer may also draw its own light layer. */
    public record Look(int model, Optional<ResourceLocation> glow, boolean glint) {
        private static final Codec<Look> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.intRange(1, 16777215)
                                                .fieldOf("model")
                                                .forGetter(Look::model),
                                        ResourceLocation.CODEC
                                                .optionalFieldOf("glow")
                                                .forGetter(Look::glow),
                                        Codec.BOOL
                                                .optionalFieldOf("glint", false)
                                                .forGetter(Look::glint))
                                .apply(i, Look::new));
    }

    public record Source(
            Kind kind,
            ResourceLocation id,
            double chance,
            int level,
            int emeralds,
            Optional<ResourceLocation> exclusive) {
        public Source(Kind kind, ResourceLocation id, double chance, int level, int emeralds) {
            this(kind, id, chance, level, emeralds, Optional.empty());
        }

        private static final Codec<Double> CHANCE =
                Codec.DOUBLE.validate(n ->
                        n > 0 && n < 1
                                ? DataResult.success(n)
                                : DataResult.error(() -> "chance must be above 0 and below 1"));
        public static final Codec<Source> CODEC =
                DataCodecs.strict(
                        RecordCodecBuilder.create(i ->
                                i.group(
                                                StringRepresentable.fromEnum(Kind::values)
                                                        .fieldOf("kind")
                                                        .forGetter(Source::kind),
                                                ResourceLocation.CODEC
                                                        .fieldOf("id")
                                                        .forGetter(Source::id),
                                                CHANCE.optionalFieldOf("chance", 0.03)
                                                        .forGetter(Source::chance),
                                                Codec.intRange(1, 5)
                                                        .optionalFieldOf("level", 5)
                                                        .forGetter(Source::level),
                                                Codec.intRange(1, 64)
                                                        .optionalFieldOf("emeralds", 32)
                                                        .forGetter(Source::emeralds),
                                                ResourceLocation.CODEC
                                                        .optionalFieldOf("exclusive")
                                                        .forGetter(Source::exclusive))
                                        .apply(i, Source::new)),
                        "kind",
                        "id",
                        "chance",
                        "level",
                        "emeralds",
                        "exclusive");
    }

    public static final MapCodec<Unique> FIELDS =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("ability")
                                            .forGetter(Unique::ability),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("frame")
                                            .forGetter(Unique::frame),
                                    Look.CODEC
                                            .listOf()
                                            .optionalFieldOf("looks", List.of())
                                            .forGetter(Unique::looks),
                                    Source.CODEC
                                            .listOf()
                                            .optionalFieldOf("sources", List.of())
                                            .forGetter(Unique::sources))
                            .apply(i, Unique::new));
}
