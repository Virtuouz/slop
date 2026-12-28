package io.github.virtuouz.slop.biomes.data;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.biomes.data.Thing.Span;
import java.util.Optional;

/**
 * Where a {@link Thing} stands in a biome, and how many of it.
 *
 * @param apart how many blocks there are from one to the next, on average
 * @param share how many of these spots have one
 * @param groves they only stand in groves, with clearings between
 * @param rows they stand in straight rows
 * @param slope how many blocks the land may rise or fall within two blocks around it
 * @param height between which heights
 * @param water how near to water, and how deep in it
 * @param beside only next to another thing
 * @param room how many blocks around its middle are kept free of other things. By default as much
 *     as it needs.
 */
public record Stand(
        double apart,
        double share,
        Optional<Groves> groves,
        Optional<Rows> rows,
        Span slope,
        Span height,
        Optional<Water> water,
        Optional<Beside> beside,
        Optional<Double> room) {
    /** The land has this much of it, in pieces about so many blocks across. */
    public record Groves(double share, double size) {
        static final Codec<Groves> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(Thing.number(0, 1), "share", 0.5)
                                                        .forGetter(Groves::share),
                                                Fields.optional(Thing.number(8, 500), "size", 40.0)
                                                        .forGetter(Groves::size))
                                        .apply(instance, Groves::new)));
    }

    /**
     * @param between two rows, in blocks. In a row it is {@code apart}.
     */
    public record Rows(double between) {
        static final Codec<Rows> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(Thing.number(2, 64), "between", 8.0)
                                                        .forGetter(Rows::between))
                                        .apply(instance, Rows::new)));
    }

    /**
     * @param within so many blocks there has to be water. 0 if it doesn't matter.
     * @param depth how deep in the water it may stand
     */
    public record Water(double within, double depth) {
        static final Codec<Water> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(Thing.number(0, 16), "within", 0.0)
                                                        .forGetter(Water::within),
                                                Fields.optional(Thing.number(0, 16), "depth", 0.0)
                                                        .forGetter(Water::depth))
                                        .apply(instance, Water::new)));
    }

    /** Within so many blocks from the edge of that thing, which the same land has to have. */
    public record Beside(String thing, double within) {
        static final Codec<Beside> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.ID.fieldOf("thing").forGetter(Beside::thing),
                                                Fields.optional(Thing.number(1, 12), "within", 3.0)
                                                        .forGetter(Beside::within))
                                        .apply(instance, Beside::new)));
    }

    static final Codec<Stand> CODEC =
            Fields.strict(
                            RecordCodecBuilder.<Stand>mapCodec(instance ->
                                    instance.group(
                                                    Fields.optional(
                                                                    Thing.number(2, 256),
                                                                    "apart",
                                                                    8.0)
                                                            .forGetter(Stand::apart),
                                                    Fields.optional(
                                                                    Thing.number(0, 1),
                                                                    "share",
                                                                    1.0)
                                                            .forGetter(Stand::share),
                                                    Fields.optional(Groves.CODEC, "groves")
                                                            .forGetter(Stand::groves),
                                                    Fields.optional(Rows.CODEC, "rows")
                                                            .forGetter(Stand::rows),
                                                    Fields.optional(
                                                                    Span.codec(0, 64),
                                                                    "slope",
                                                                    new Span(0, 3))
                                                            .forGetter(Stand::slope),
                                                    Fields.optional(
                                                                    Span.codec(-2048, 2048),
                                                                    "height",
                                                                    new Span(-2048, 2048))
                                                            .forGetter(Stand::height),
                                                    Fields.optional(Water.CODEC, "water")
                                                            .forGetter(Stand::water),
                                                    Fields.optional(Beside.CODEC, "beside")
                                                            .forGetter(Stand::beside),
                                                    Fields.optional(Thing.number(0, 16), "room")
                                                            .forGetter(Stand::room))
                                            .apply(instance, Stand::new)))
                    .validate(stand ->
                            stand.rows.isPresent() && stand.beside.isPresent()
                                    ? DataResult.error(() -> "rows and beside don't go together")
                                    : DataResult.success(stand));

    /** Every field at its default. */
    public static final Stand ANYWHERE =
            CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();

    /** How many there are in a chunk on average, if the land suits them everywhere. */
    public double inChunk() {
        double spots = 256 / (apart * rows.map(Rows::between).orElse(apart));
        return spots * share * groves.map(Groves::share).orElse(1.0);
    }
}
