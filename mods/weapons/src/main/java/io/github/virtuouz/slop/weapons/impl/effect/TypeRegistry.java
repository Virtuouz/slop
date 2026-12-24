package io.github.virtuouz.slop.weapons.impl.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;

/**
 * Kinds of triggers, conditions, actions or prices by ID. In a file one is {@code {"type": id,
 * ...}}, or only the ID if it needs nothing else. Errors name the field.
 */
public final class TypeRegistry<T> {
    private final Map<ResourceLocation, MapCodec<? extends T>> types = new ConcurrentHashMap<>();
    private final String kind;
    private final Codec<T> codec;

    public TypeRegistry(String kind, Function<T, ResourceLocation> typeOf) {
        this.kind = kind;
        this.codec =
                Codec.PASSTHROUGH.flatXmap(this::parse, value -> write(value, typeOf.apply(value)));
    }

    public void register(ResourceLocation id, MapCodec<? extends T> type) {
        if (types.putIfAbsent(id, type) != null) {
            throw new IllegalStateException("There is already a " + kind + " " + id);
        }
    }

    public Codec<T> codec() {
        return codec;
    }

    private <D> DataResult<T> parse(Dynamic<D> dynamic) {
        var text = dynamic.asString().result();
        if (text.isPresent()) {
            return parse(dynamic.emptyMap().set("type", dynamic.createString(text.get())));
        }
        String name = dynamic.get("type").asString("");
        ResourceLocation id = name.isEmpty() ? null : ResourceLocation.tryParse(name);
        if (id == null) {
            return DataResult.error(() -> kind + " type: missing or not an ID");
        }
        // Prices are written without a namespace, which would read as vanilla's.
        if (id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)
                && !types.containsKey(id)) {
            id = EffectTypes.id(id.getPath());
        }
        MapCodec<? extends T> type = types.get(id);
        if (type == null) {
            return DataResult.error(() -> kind + " type: there is no " + name);
        }
        Set<String> known =
                type.keys(JsonOps.INSTANCE)
                        .map(key -> key.getAsString())
                        .collect(Collectors.toSet());
        var unknown =
                dynamic.asMapOpt()
                        .result()
                        .flatMap(map ->
                                map.map(pair -> pair.getFirst().asString(""))
                                        .filter(key -> !key.equals("type") && !known.contains(key))
                                        .findFirst());
        if (unknown.isPresent()) {
            return DataResult.error(() -> kind + " " + name + ": unknown field " + unknown.get());
        }
        return type.codec()
                .parse(dynamic)
                .map(value -> (T) value)
                .mapError(error -> kind + " " + name + ": " + error);
    }

    @SuppressWarnings("unchecked")
    private DataResult<Dynamic<?>> write(T value, ResourceLocation id) {
        MapCodec<T> type = (MapCodec<T>) types.get(id);
        if (type == null) {
            return DataResult.error(() -> kind + " type: there is no " + id);
        }
        return type.codec()
                .encodeStart(JsonOps.INSTANCE, value)
                .map(json -> {
                    json.getAsJsonObject().addProperty("type", id.toString());
                    return new Dynamic<>(JsonOps.INSTANCE, json);
                });
    }
}
