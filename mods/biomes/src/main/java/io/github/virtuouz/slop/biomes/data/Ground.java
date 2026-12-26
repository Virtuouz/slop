package io.github.virtuouz.slop.biomes.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.util.ExtraCodecs;

/**
 * The blocks of the land, each written as in commands, such as {@code minecraft:basalt[axis=y]}.
 * Where nothing is given, the ground is what the dimension has.
 *
 * @param below under the top block, from there down
 * @param rock the inside of the land, which shows in walls and on sides. Bands by height, again and
 *     again.
 * @param underside from the lowest block up: the Nether's ceiling and the bottom of islands
 * @param cliff on steep land, instead of top and below. Bands like rock.
 * @param underWater under any fluid, instead of top and below, from there down
 * @param shore level with the sea, instead of top and below, from there down
 * @param patches other blocks here and there, the first that fits
 * @param above what is different from a height up. Those have no {@code above} of their own.
 */
public record Ground(
        Optional<String> top,
        Optional<Layers> below,
        Optional<Layers> rock,
        Optional<Layers> underside,
        Optional<Layers> cliff,
        Optional<Layers> underWater,
        Optional<Layers> shore,
        Optional<Map<String, Patch>> patches,
        Map<Integer, Ground> above) {

    /** Blocks one after the other, each so many blocks thick. */
    public record Layers(List<Layer> list) {
        public record Layer(String block, int thickness) {}

        /** Of one layer, and of all together. */
        private static final int THICKEST = 48;

        /** A block alone is so thick, about as much as the dirt under grass. */
        private static final int ALONE = 3;

        static final Codec<Layers> CODEC =
                ExtraCodecs.JSON.comapFlatMap(Layers::read, Layers::write);

        /** A block, an object of blocks, or a list of objects for a block that comes twice. */
        private static DataResult<Layers> read(JsonElement json) {
            if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
                return DataResult.success(
                        new Layers(List.of(new Layer(json.getAsString(), ALONE))));
            }
            List<Layer> layers = new ArrayList<>();
            List<JsonElement> objects = json instanceof JsonArray a ? a.asList() : List.of(json);
            for (JsonElement object : objects) {
                if (!(object instanceof JsonObject blocks)) {
                    return DataResult.error(() ->
                            "neither a block nor blocks with their thickness, such as"
                                    + " { \"minecraft:dirt\": 3 }: "
                                    + object);
                }
                for (Map.Entry<String, JsonElement> entry : blocks.entrySet()) {
                    int thickness = thickness(entry.getValue());
                    if (thickness == 0) {
                        return DataResult.error(() ->
                                entry.getKey()
                                        + ": not a whole number from 1 to "
                                        + THICKEST
                                        + ": "
                                        + entry.getValue());
                    }
                    layers.add(new Layer(entry.getKey(), thickness));
                }
            }
            int all = layers.stream().mapToInt(Layer::thickness).sum();
            return all > THICKEST
                    ? DataResult.error(() -> all + " blocks together, more than " + THICKEST)
                    : DataResult.success(new Layers(List.copyOf(layers)));
        }

        /** 0 if it isn't one. */
        private static int thickness(JsonElement json) {
            if (!(json instanceof JsonPrimitive value) || !value.isNumber()) {
                return 0;
            }
            double number = value.getAsDouble();
            return number >= 1 && number <= THICKEST && number == Math.rint(number)
                    ? (int) number
                    : 0;
        }

        private JsonElement write() {
            JsonArray objects = new JsonArray();
            for (Layer layer : list) {
                JsonObject object = new JsonObject();
                object.addProperty(layer.block, layer.thickness);
                objects.add(object);
            }
            return objects;
        }
    }

    /** Where a patch can be. */
    public enum Face {
        TOP,
        CLIFF,
        UNDER_WATER,
        UNDERSIDE;

        /** One or a list. */
        static final Codec<List<Face>> LIST =
                ExtraCodecs.JSON.flatXmap(
                        json -> {
                            JsonArray list = new JsonArray();
                            list.add(json);
                            return Fields.oneOf(values())
                                    .listOf(1, values().length)
                                    .parse(
                                            JsonOps.INSTANCE,
                                            json.isJsonArray() ? json.getAsJsonArray() : list);
                        },
                        faces ->
                                Fields.oneOf(values())
                                        .listOf()
                                        .encodeStart(JsonOps.INSTANCE, faces));
    }

    public enum Shape {
        SPOTS,
        VEINS;

        static final Codec<Shape> CODEC = Fields.oneOf(values());
    }

    public enum Edge {
        SHARP,
        FRAYED;

        static final Codec<Edge> CODEC = Fields.oneOf(values());
    }

    /**
     * @param share how much of the land it gets, whatever other patches there are
     * @param size about how many blocks a patch is across. With 1 every block is by itself.
     * @param depth how many blocks deep
     */
    public record Patch(double share, int size, Shape shape, Edge edge, List<Face> on, int depth) {
        private static final int LARGEST = 200;
        private static final int DEEPEST = 8;

        static final Codec<Patch> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(Codec.doubleRange(0, 1), "share")
                                                        .flatXmap(
                                                                Patch::needed,
                                                                share ->
                                                                        DataResult.success(
                                                                                Optional.of(share)))
                                                        .forGetter(Patch::share),
                                                Fields.optional(
                                                                Codec.intRange(1, LARGEST),
                                                                "size",
                                                                12)
                                                        .forGetter(Patch::size),
                                                Fields.optional(Shape.CODEC, "shape", Shape.SPOTS)
                                                        .forGetter(Patch::shape),
                                                Fields.optional(Edge.CODEC, "edge", Edge.SHARP)
                                                        .forGetter(Patch::edge),
                                                Fields.optional(Face.LIST, "on", List.of(Face.TOP))
                                                        .forGetter(Patch::on),
                                                Fields.optional(
                                                                Codec.intRange(1, DEEPEST),
                                                                "depth",
                                                                1)
                                                        .forGetter(Patch::depth))
                                        .apply(instance, Patch::new)));

        private static DataResult<Double> needed(Optional<Double> share) {
            return share.map(DataResult::success)
                    .orElseGet(() -> DataResult.error(() -> "a patch needs a share, 0 to 1"));
        }
    }

    private static final MapCodec<Ground> FIELDS =
            RecordCodecBuilder.<Ground>mapCodec(instance ->
                            instance.group(
                                            Fields.optional(Codec.STRING, "top")
                                                    .forGetter(Ground::top),
                                            Fields.optional(Layers.CODEC, "below")
                                                    .forGetter(Ground::below),
                                            Fields.optional(Layers.CODEC, "rock")
                                                    .forGetter(Ground::rock),
                                            Fields.optional(Layers.CODEC, "underside")
                                                    .forGetter(Ground::underside),
                                            Fields.optional(Layers.CODEC, "cliff")
                                                    .forGetter(Ground::cliff),
                                            Fields.optional(Layers.CODEC, "under_water")
                                                    .forGetter(Ground::underWater),
                                            Fields.optional(Layers.CODEC, "shore")
                                                    .forGetter(Ground::shore),
                                            Fields.optional(
                                                            Codec.unboundedMap(
                                                                    Codec.STRING, Patch.CODEC),
                                                            "patches")
                                                    .forGetter(Ground::patches))
                                    .apply(instance, Ground::withoutAbove))
                    .validate(Ground::check);

    static final Codec<Ground> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            FIELDS.forGetter(ground -> ground),
                                            Fields.optional(
                                                            Codec.unboundedMap(
                                                                    Codec.STRING.comapFlatMap(
                                                                            Ground::height,
                                                                            String::valueOf),
                                                                    Fields.strict(FIELDS)),
                                                            "above",
                                                            Map.of())
                                                    .forGetter(Ground::above))
                                    .apply(instance, Ground::withAbove)));

    private static Ground withoutAbove(
            Optional<String> top,
            Optional<Layers> below,
            Optional<Layers> rock,
            Optional<Layers> underside,
            Optional<Layers> cliff,
            Optional<Layers> underWater,
            Optional<Layers> shore,
            Optional<Map<String, Patch>> patches) {
        return new Ground(top, below, rock, underside, cliff, underWater, shore, patches, Map.of());
    }

    private Ground withAbove(Map<Integer, Ground> tiers) {
        return new Ground(top, below, rock, underside, cliff, underWater, shore, patches, tiers);
    }

    /** This one where it says something, and {@code under} for the rest. */
    public Ground over(Ground under) {
        return withoutAbove(
                top.or(under::top),
                below.or(under::below),
                rock.or(under::rock),
                underside.or(under::underside),
                cliff.or(under::cliff),
                underWater.or(under::underWater),
                shore.or(under::shore),
                patches.or(under::patches));
    }

    private static DataResult<Integer> height(String text) {
        return text.matches("-?[0-9]{1,4}")
                ? DataResult.success(Integer.parseInt(text))
                : DataResult.error(() -> "not a height, such as \"120\": " + text);
    }

    private static DataResult<Ground> check(Ground ground) {
        for (Face face : Face.values()) {
            double all =
                    ground.patches.orElse(Map.of()).values().stream()
                            .filter(patch -> patch.on.contains(face))
                            .mapToDouble(Patch::share)
                            .sum();
            // A little more is only what adding up makes of 0.7 and 0.3.
            if (all > 1.000001) {
                return DataResult.error(() ->
                        String.format(
                                Locale.ROOT,
                                "patches: the shares on %s add up to %.2f, more than 1",
                                face.name().toLowerCase(Locale.ROOT),
                                all));
            }
        }
        return DataResult.success(ground);
    }
}
