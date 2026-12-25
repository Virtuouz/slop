package io.github.virtuouz.slop.core.api.gear;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * A registry entry that may have failed to read. Minecraft refuses to load a world when a registry
 * entry is wrong, so a broken file becomes an empty entry that is reported and then ignored.
 */
public record Loaded<T>(Optional<T> value, String error) {
    public static <T> Codec<Loaded<T>> codec(Codec<T> codec) {
        return new Codec<>() {
            @Override
            public <D> DataResult<Pair<Loaded<T>, D>> decode(DynamicOps<D> ops, D input) {
                DataResult<T> result = codec.parse(ops, input);
                Loaded<T> loaded =
                        result.error()
                                .map(e -> new Loaded<>(Optional.<T>empty(), e.message()))
                                .orElseGet(() -> new Loaded<>(result.result(), ""));
                return DataResult.success(Pair.of(loaded, input));
            }

            @Override
            public <D> DataResult<D> encode(Loaded<T> loaded, DynamicOps<D> ops, D prefix) {
                // A broken entry travels as an empty one, which the player's game can't read
                // either.
                return loaded.value()
                        .map(value -> codec.encode(value, ops, prefix))
                        .orElseGet(() -> DataResult.success(ops.createMap(Map.of())));
            }
        };
    }

    /** The entry of a data pack registry, or empty if there is none or it couldn't be read. */
    public static <T> Optional<T> get(
            HolderLookup.Provider registries,
            ResourceKey<Registry<Loaded<T>>> registry,
            ResourceLocation id) {
        return registries
                .lookup(registry)
                .flatMap(lookup -> lookup.get(ResourceKey.create(registry, id)))
                .flatMap(holder -> holder.value().value());
    }

    /** What a pack's author should hear about: a line for each broken file, with its name. */
    public static <T> void report(
            HolderLookup.Provider registries,
            ResourceKey<Registry<Loaded<T>>> registry,
            List<String> problems) {
        registries
                .lookupOrThrow(registry)
                .listElements()
                .filter(holder -> holder.value().value().isEmpty())
                .forEach(holder -> {
                    ResourceLocation id = holder.key().location();
                    problems.add(
                            "data/"
                                    + id.getNamespace()
                                    + "/"
                                    + registry.location().getNamespace()
                                    + "/"
                                    + registry.location().getPath()
                                    + "/"
                                    + id.getPath()
                                    + ".json is skipped: "
                                    + holder.value().error());
                });
    }
}
