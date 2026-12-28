package io.github.virtuouz.slop.fortune.impl;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.fortune.SlopFortune;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;

/**
 * The odds, from data packs: {@code data/<namespace>/slop_fortune}. {@code finds} and {@code mobs}
 * are ours alone, so a pack replaces those. Files in {@code rooms} and {@code ladders} of all
 * namespaces count together.
 */
public final class FortuneFiles extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static final Codec<Map<ResourceLocation, Double>> ROOMS =
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.doubleRange(-1000, 1000));
    private static final Codec<List<ResourceLocation>> LADDER =
            ResourceLocation.CODEC.listOf().fieldOf("items").codec();

    /**
     * @param rooms how much better the finds of a loot table are, 0 if it isn't here
     * @param ladders the items that one of them can turn into, itself included
     */
    record Loaded(
            FindOdds finds,
            MobOdds mobs,
            Map<ResourceLocation, Double> rooms,
            Map<Item, List<Item>> ladders) {}

    private static volatile Loaded loaded =
            new Loaded(FindOdds.NONE, MobOdds.NONE, Map.of(), Map.of());

    public FortuneFiles() {
        super(new Gson(), "slop_fortune");
    }

    static Loaded get() {
        return loaded;
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopFortune.id("files");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        loaded = read(files);
    }

    static Loaded read(Map<ResourceLocation, JsonElement> files) {
        Map<ResourceLocation, Double> rooms = new HashMap<>();
        Map<Item, List<Item>> ladders = new HashMap<>();
        // In a fixed order, so that two files about the same thing always end the same way.
        files.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    ResourceLocation id = entry.getKey();
                    if (id.getPath().startsWith("rooms/")) {
                        read(ROOMS, id, entry.getValue()).ifPresent(rooms::putAll);
                    } else if (id.getPath().startsWith("ladders/")) {
                        read(LADDER, id, entry.getValue())
                                .ifPresent(ids -> {
                                    // An item of a mod that isn't there is left out.
                                    List<Item> items =
                                            ids.stream()
                                                    .flatMap(item ->
                                                            BuiltInRegistries.ITEM
                                                                    .getOptional(item)
                                                                    .stream())
                                                    .toList();
                                    items.forEach(item -> ladders.put(item, items));
                                });
                    }
                });
        return new Loaded(
                one(FindOdds.CODEC, files, "finds").orElse(FindOdds.NONE),
                one(MobOdds.CODEC, files, "mobs").orElse(MobOdds.NONE),
                Map.copyOf(rooms),
                Map.copyOf(ladders));
    }

    private static <T> Optional<T> one(
            Codec<T> codec, Map<ResourceLocation, JsonElement> files, String name) {
        ResourceLocation id = SlopFortune.id(name);
        return Optional.ofNullable(files.get(id)).flatMap(json -> read(codec, id, json));
    }

    private static <T> Optional<T> read(Codec<T> codec, ResourceLocation id, JsonElement json) {
        DataResult<T> read = codec.parse(JsonOps.INSTANCE, json);
        read.error()
                .ifPresent(error ->
                        SlopFortune.LOGGER.error(
                                "{} can't be loaded and is left out: {}", id, error.message()));
        // Not the part that could be read: odds with one step missing are other odds.
        return read.result();
    }
}
