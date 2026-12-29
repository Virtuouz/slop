package io.github.virtuouz.slop.combat.impl.move;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * The files of moves. Read as the world starts and sent to players as they join, so both sides make
 * the same plans. A file with a mistake is reported by name and left out.
 */
public final class MoveData {
    public static final ResourceKey<Registry<Loaded<Graph>>> GRAPHS = key("graph");
    public static final ResourceKey<Registry<Loaded<BladePath>>> PATHS = key("path");

    // By the registry itself: a new world, or another server, has a new one.
    private static final Map<Registry<Loaded<Graph>>, Map<ResourceLocation, Optional<Plan>>> PLANS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private MoveData() {}

    public static void register() {
        DynamicRegistries.registerSynced(GRAPHS, Loaded.codec(Graph.CODEC));
        DynamicRegistries.registerSynced(PATHS, Loaded.codec(BladePath.CODEC));
        ServerLifecycleEvents.SERVER_STARTING.register(
                server -> problems(server.registryAccess()).forEach(SlopCombat.LOGGER::warn));
    }

    private static <T> ResourceKey<Registry<T>> key(String name) {
        return ResourceKey.createRegistryKey(
                ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, name));
    }

    /** The move with this ID, or empty if there is none or its file has a mistake. */
    public static Optional<Plan> plan(RegistryAccess registries, ResourceLocation id) {
        Registry<Loaded<Graph>> graphs = registries.registry(GRAPHS).orElse(null);
        if (graphs == null) {
            // A player's game on a server without the engine.
            return Optional.empty();
        }
        return PLANS.computeIfAbsent(graphs, key -> Collections.synchronizedMap(new HashMap<>()))
                .computeIfAbsent(
                        id,
                        key ->
                                graphs.getOptional(id)
                                        .flatMap(Loaded::value)
                                        .flatMap(graph ->
                                                Plan.of(id, graph, path -> path(registries, path))
                                                        .result()));
    }

    private static BladePath path(RegistryAccess registries, ResourceLocation id) {
        return registries
                .registry(PATHS)
                .flatMap(paths -> paths.getOptional(id))
                .flatMap(Loaded::value)
                .orElse(null);
    }

    /** What the author of a pack should hear about: each line names the file. */
    public static List<String> problems(RegistryAccess registries) {
        List<String> problems = new ArrayList<>();
        registries
                .registry(PATHS)
                .ifPresent(paths ->
                        paths.entrySet()
                                .forEach(entry -> {
                                    if (entry.getValue().value().isEmpty()) {
                                        problems.add(
                                                skipped(entry.getKey(), entry.getValue().error()));
                                    }
                                }));
        registries
                .registry(GRAPHS)
                .ifPresent(graphs ->
                        graphs.entrySet()
                                .forEach(entry ->
                                        problem(registries, entry.getKey(), entry.getValue())
                                                .ifPresent(problems::add)));
        return problems;
    }

    private static Optional<String> problem(
            RegistryAccess registries, ResourceKey<Loaded<Graph>> key, Loaded<Graph> loaded) {
        if (loaded.value().isEmpty()) {
            return Optional.of(skipped(key, loaded.error()));
        }
        Graph graph = loaded.value().get();
        return Plan.of(key.location(), graph, path -> path(registries, path))
                .error()
                .map(error -> skipped(key, error.message()))
                // What an ability's move is worth is measured, not weighed against its time.
                .or(() ->
                        AbilityData.isMove(registries, key.location())
                                ? Optional.empty()
                                : graph.unbalanced().map(what -> file(key) + ": " + what));
    }

    private static String skipped(ResourceKey<?> key, String why) {
        return file(key) + " is skipped: " + why;
    }

    private static String file(ResourceKey<?> key) {
        return "data/"
                + key.location().getNamespace()
                + "/"
                + SlopCombat.MOD_ID
                + "/"
                + key.registry().getPath()
                + "/"
                + key.location().getPath()
                + ".json";
    }
}
