package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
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
import java.util.function.Function;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * The files of moves. Read as the world starts and sent to players as they join, so both sides make
 * the same plans. A file with a mistake is reported by name and left out.
 */
public final class MoveData {
    public static final ResourceKey<Registry<Loaded<Graph>>> GRAPHS = key("graph");
    public static final ResourceKey<Registry<Loaded<BladePath>>> PATHS = key("path");

    public static final ResourceKey<Registry<Loaded<Profile>>> PROFILES = key("profile");
    public static final ResourceKey<Registry<Loaded<Plan.Manifest>>> MANIFESTS = key("manifest");
    public static final ResourceKey<Registry<Loaded<Plan.SupportIndex>>> SUPPORT = key("support");

    // A pack can replace a path or companion without replacing the graph.
    private static final Map<RegistryAccess, Map<ResourceLocation, DataResult<Plan>>> PLANS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<RegistryAccess, Map<ResourceLocation, DataResult<Plan.Bundle>>>
            BUNDLES = Collections.synchronizedMap(new WeakHashMap<>());

    // Loaded normally sends {} on failure. For Profile that would silently select v1.
    static final Codec<Loaded<Profile>> SYNC =
            Codec.either(Codec.STRING, Profile.CODEC)
                    .xmap(
                            value ->
                                    value.map(
                                            error -> new Loaded<>(Optional.empty(), error),
                                            profile -> new Loaded<>(Optional.of(profile), "")),
                            loaded ->
                                    loaded.value()
                                            .<Either<String, Profile>>map(Either::right)
                                            .orElseGet(() -> Either.left(loaded.error())));

    private MoveData() {}

    // Only consulted by the player's game. The integrated server shares these classes.
    private static Function<Plan.Bundle, Optional<String>> art =
            bundle -> Optional.of("art not loaded");

    public static void clientArt(Function<Plan.Bundle, Optional<String>> check) {
        art = check;
    }

    public static Optional<String> artProblem(Plan.Bundle bundle) {
        return art.apply(bundle);
    }

    public static void register() {
        Calibration.register();
        DynamicRegistries.registerSynced(GRAPHS, Loaded.codec(Graph.STAGED));
        DynamicRegistries.registerSynced(PATHS, Loaded.codec(BladePath.CODEC));
        DynamicRegistries.registerSynced(PROFILES, Loaded.codec(Profile.CODEC), SYNC);
        DynamicRegistries.registerSynced(MANIFESTS, Loaded.codec(Plan.Manifest.CODEC));
        DynamicRegistries.registerSynced(SUPPORT, Loaded.codec(Plan.SupportIndex.CODEC));
        ServerLifecycleEvents.SERVER_STARTING.register(
                server -> problems(server.registryAccess()).forEach(SlopCombat.LOGGER::warn));
    }

    private static <T> ResourceKey<Registry<T>> key(String name) {
        return ResourceKey.createRegistryKey(
                ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, name));
    }

    /** The move with this ID, or empty if there is none or its file has a mistake. */
    public static Optional<Plan> plan(RegistryAccess registries, ResourceLocation id) {
        if (declared(registries, id)) return bundle(registries, id).result().map(Plan.Bundle::root);
        return read(registries, id).result();
    }

    public static boolean declared(RegistryAccess data, ResourceLocation id) {
        return data.registry(PROFILES)
                .flatMap(r -> r.getOptional(id))
                .filter(p -> !p.value().equals(Optional.of(Profile.LEGACY)))
                .isPresent();
    }

    private static DataResult<Plan> read(RegistryAccess data, ResourceLocation id) {
        return PLANS.computeIfAbsent(data, k -> Collections.synchronizedMap(new HashMap<>()))
                .computeIfAbsent(
                        id,
                        k -> {
                            var profile =
                                    data.registry(PROFILES)
                                            .flatMap(r -> r.getOptional(id))
                                            .orElse(new Loaded<>(Optional.of(Profile.LEGACY), ""));
                            if (profile.value().isEmpty())
                                return DataResult.error(() ->
                                        file(ResourceKey.create(PROFILES, id))
                                                + ": "
                                                + profile.error());
                            return required(data, GRAPHS, id)
                                    .flatMap(graph ->
                                            profile.value().orElseThrow().rules().isEmpty()
                                                            && graph.legacyProblem() != null
                                                    ? DataResult.<Graph>error(graph::legacyProblem)
                                                    : DataResult.success(graph))
                                    .flatMap(graph ->
                                            Plan.of(id, graph, clip -> path(data, clip))
                                                    .mapError(message ->
                                                            file(ResourceKey.create(GRAPHS, id))
                                                                    + ": "
                                                                    + message)
                                                    .map(plan ->
                                                            new Plan(
                                                                    id,
                                                                    graph,
                                                                    plan.paths(),
                                                                    profile.value()
                                                                            .orElseThrow())));
                        });
    }

    private static <T> DataResult<T> required(
            RegistryAccess data, ResourceKey<Registry<Loaded<T>>> key, ResourceLocation id) {
        var loaded =
                data.registry(key)
                        .flatMap(r -> r.getOptional(id))
                        .orElse(new Loaded<>(Optional.empty(), "missing"));
        return loaded.value()
                .map(DataResult::success)
                .orElseGet(() ->
                        DataResult.error(
                                () -> file(ResourceKey.create(key, id)) + ": " + loaded.error()));
    }

    public static DataResult<Plan.Bundle> bundle(RegistryAccess data, ResourceLocation id) {
        return BUNDLES.computeIfAbsent(data, k -> Collections.synchronizedMap(new HashMap<>()))
                .computeIfAbsent(
                        id,
                        key ->
                                stage(data, key)
                                        .mapError(message ->
                                                file(ResourceKey.create(PROFILES, key))
                                                        + " refused: "
                                                        + message));
    }

    private static DataResult<Plan.Bundle> stage(RegistryAccess data, ResourceLocation id) {
        return required(data, PROFILES, id)
                .flatMap(profile -> {
                    if (profile.rules().isEmpty())
                        return DataResult.error(() -> "requires version 2");
                    var manifest = profile.rules().get().binding().manifest();
                    return required(data, MANIFESTS, manifest)
                            .flatMap(m ->
                                    Plan.bind(
                                                    id,
                                                    m,
                                                    graph -> read(data, graph),
                                                    support -> required(data, SUPPORT, support))
                                            .flatMap(bundle -> Calibration.check(data, bundle)));
                });
    }

    /** A guard can use a path without running an attack graph. */
    @Nullable
    public static BladePath path(RegistryAccess registries, ResourceLocation id) {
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
        registries
                .registry(PROFILES)
                .ifPresent(all ->
                        all.keySet().stream()
                                .filter(id -> declared(registries, id))
                                .forEach(id ->
                                        bundle(registries, id)
                                                .error()
                                                .ifPresent(
                                                        error -> problems.add(error.message()))));
        return problems;
    }

    private static Optional<String> problem(
            RegistryAccess registries, ResourceKey<Loaded<Graph>> key, Loaded<Graph> loaded) {
        if (loaded.value().isEmpty()) {
            return Optional.of(skipped(key, loaded.error()));
        }
        Graph graph = loaded.value().get();
        if (!declared(registries, key.location()) && graph.legacyProblem() != null)
            return Optional.of(skipped(key, graph.legacyProblem()));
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
