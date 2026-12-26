package io.github.virtuouz.slop.biomes.assemble;

import com.mojang.serialization.Lifecycle;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.biome.Biome;

/**
 * Adds our biomes once all registries of a world are read and before the game closes them.
 *
 * @param reading how the game reads one of them
 * @param count how many it will read
 */
public record Joining(
        RegistryDataLoader.LoadingFunction reading,
        int count,
        ResourceManager resources,
        List<WritableRegistry<?>> read)
        implements RegistryDataLoader.LoadingFunction {
    /**
     * Without the id of a data pack, or the game would tell players to look into their own copy of
     * that pack for a file that doesn't exist. This way they get the whole biome.
     */
    private static final RegistrationInfo SENT_WHOLE =
            new RegistrationInfo(Optional.empty(), Lifecycle.stable());

    public Joining(
            RegistryDataLoader.LoadingFunction reading, int count, ResourceManager resources) {
        this(reading, count, resources, new ArrayList<>());
    }

    @Override
    public void apply(RegistryDataLoader.Loader<?> loader, RegistryOps.RegistryInfoLookup lookup) {
        reading.apply(loader, lookup);
        read.add(loader.registry());
        if (read.size() == count && find(Registries.BIOME).isPresent()) {
            join();
        }
    }

    private void join() {
        try {
            Assembler.Result result = Assembler.assemble(resources, this::registry);
            WritableRegistry<Biome> biomes = registry(Registries.BIOME);
            result.biomes()
                    .forEach((id, made) ->
                            biomes.register(
                                    ResourceKey.create(Registries.BIOME, id),
                                    made.biome(),
                                    SENT_WHOLE));
            SlopBiomes.report(result);
        } catch (RuntimeException e) {
            SlopBiomes.LOGGER.error("Could not add the biomes, going on without them", e);
        }
    }

    private Optional<WritableRegistry<?>> find(ResourceKey<? extends Registry<?>> key) {
        return read.stream().filter(registry -> registry.key().equals(key)).findFirst();
    }

    @SuppressWarnings("unchecked")
    private <T> MappedRegistry<T> registry(ResourceKey<? extends Registry<T>> key) {
        return (MappedRegistry<T>) find(key).orElseThrow();
    }
}
