package io.github.virtuouz.slop.core.api.scene;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/** Things a scene file names by {@code type}. */
final class TypeRegistry<T> {
    private final Map<ResourceLocation, MapCodec<? extends T>> types = new ConcurrentHashMap<>();
    private final MapCodec<T> codec;

    TypeRegistry(String what, Function<T, ResourceLocation> typeOf) {
        codec =
                ResourceLocation.CODEC
                        .comapFlatMap(
                                id ->
                                        types.containsKey(id)
                                                ? DataResult.success(id)
                                                : DataResult.error(
                                                        () -> "unknown " + what + " type " + id),
                                Function.identity())
                        .dispatchMap("type", typeOf, types::get);
    }

    void register(ResourceLocation id, MapCodec<? extends T> type) {
        if (types.putIfAbsent(id, type) != null) {
            throw new IllegalStateException(id + " is registered twice");
        }
    }

    MapCodec<T> codec() {
        return codec;
    }
}
