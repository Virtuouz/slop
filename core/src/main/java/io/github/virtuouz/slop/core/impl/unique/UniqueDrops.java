package io.github.virtuouz.slop.core.impl.unique;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.unique.PlainUnique;
import io.github.virtuouz.slop.core.api.unique.Unique;
import io.github.virtuouz.slop.core.api.unique.Unique.Kind;
import io.github.virtuouz.slop.core.api.unique.Uniques;
import io.github.virtuouz.slop.core.impl.Guard;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/** Indexed once per world. An absent source mod simply never asks. */
public final class UniqueDrops {
    private UniqueDrops() {}

    private record Key(Kind kind, ResourceLocation id) {}

    record Entry(ResourceLocation id, Unique.Source source, Uniques.Maker maker) {
        boolean won(RandomSource random) {
            return random.nextDouble() < source.chance();
        }

        Optional<ItemStack> make(ServerLevel level, RandomSource random) {
            return Guard.get(
                    maker, () -> maker.make(id, level.registryAccess(), random), Optional.empty());
        }
    }

    private static final List<Consumer<HolderLookup.Provider>> READERS = new ArrayList<>();
    private static final Map<Key, List<Entry>> BY_SOURCE = new HashMap<>();

    public static void initialize() {
        Carriers.register();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            BY_SOURCE.clear();
            var registries = server.registryAccess();
            List<String> errors = new ArrayList<>();
            PlainUnique.registries().forEach(key -> Loaded.report(registries, key, errors));
            errors.forEach(SlopCore.LOGGER::error);
            READERS.forEach(reader -> reader.accept(registries));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BY_SOURCE.clear());
    }

    public static <T> void register(
            ResourceKey<Registry<Loaded<T>>> registry,
            Function<T, Unique> fields,
            Uniques.Maker maker) {
        READERS.add(registries ->
                registries
                        .lookupOrThrow(registry)
                        .listElements()
                        .forEach(holder -> {
                            var id = holder.key().location();
                            holder.value()
                                    .value()
                                    .map(fields)
                                    .ifPresent(recipe -> {
                                        for (var source : recipe.sources()) {
                                            var key = new Key(source.kind(), source.id());
                                            BY_SOURCE
                                                    .computeIfAbsent(
                                                            key, ignored -> new ArrayList<>())
                                                    .add(new Entry(id, source, maker));
                                        }
                                    });
                        }));
    }

    static List<Entry> entries(Kind kind, ResourceLocation id) {
        return BY_SOURCE.getOrDefault(new Key(kind, id), List.of());
    }

    public static Stream<ItemStack> draw(
            ServerLevel level, Kind kind, ResourceLocation id, RandomSource random) {
        var claimed = new HashSet<ResourceLocation>();
        return entries(kind, id).stream()
                .filter(entry -> entry.won(random))
                .flatMap(entry ->
                        entry
                                .make(level, random)
                                .filter(stack ->
                                        entry.source.exclusive().map(claimed::add).orElse(true))
                                .stream());
    }

    public static void trades(Villager villager) {
        if (!(villager.level() instanceof ServerLevel level)) return;
        var data = villager.getVillagerData();
        var id = BuiltInRegistries.VILLAGER_PROFESSION.getKey(data.getProfession());
        for (var entry : entries(Kind.TRADE, id)) {
            if (data.getLevel() == entry.source.level() && entry.won(villager.getRandom())) {
                entry.make(level, villager.getRandom())
                        .ifPresent(stack ->
                                villager.getOffers()
                                        .add(
                                                new MerchantOffer(
                                                        new ItemCost(
                                                                Items.EMERALD,
                                                                entry.source.emeralds()),
                                                        stack,
                                                        1,
                                                        0,
                                                        0)));
            }
        }
    }
}
