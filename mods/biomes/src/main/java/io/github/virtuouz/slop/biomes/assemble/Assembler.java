package io.github.virtuouz.slop.biomes.assemble;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.data.Ground;
import io.github.virtuouz.slop.biomes.data.Growth;
import io.github.virtuouz.slop.biomes.data.Life;
import io.github.virtuouz.slop.biomes.data.Location;
import io.github.virtuouz.slop.biomes.data.Mistake;
import io.github.virtuouz.slop.biomes.data.Mood;
import io.github.virtuouz.slop.biomes.data.PartKind;
import io.github.virtuouz.slop.biomes.data.Parts;
import io.github.virtuouz.slop.biomes.data.Places;
import io.github.virtuouz.slop.biomes.data.Problem;
import io.github.virtuouz.slop.biomes.data.Shape;
import io.github.virtuouz.slop.biomes.growth.Kind;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.jetbrains.annotations.Nullable;

/**
 * Reads the files of all data packs and makes a biome of the game out of each {@code biome} file.
 */
public final class Assembler {
    /** The folder in each namespace of a data pack. */
    private static final String FOLDER = SlopBiomes.MOD_ID + "/";

    private static final String BIOME = "biome";

    /** The registries of the world, which may still be open. */
    public interface Game {
        <T> MappedRegistry<T> registry(ResourceKey<? extends Registry<T>> key);
    }

    public record Made(Biome biome, OwnBiome own) {}

    /**
     * @param biomes also has a stand-in for every file with a mistake
     */
    public record Result(Map<ResourceLocation, Made> biomes, List<Problem> problems) {}

    private final Game game;
    private final ResourceManager resources;
    private final List<Problem> problems = new ArrayList<>();
    private final GrowthOrder<PlacedFeature> order;
    private final Map<PlacedFeature, Holder<PlacedFeature>> features;

    private Assembler(ResourceManager resources, Game game) {
        this.resources = resources;
        this.game = game;
        features = values(game.registry(Registries.PLACED_FEATURE));
        order =
                new GrowthOrder<>(
                        othersGrowth(game.registry(Registries.BIOME)),
                        feature -> name(features.get(feature)));
    }

    public static Result assemble(ResourceManager resources, Game game) {
        return new Assembler(resources, game).assemble();
    }

    /**
     * One thing as its files are now.
     *
     * @throws Mistake if it can't be used
     */
    public static Kind thing(ResourceManager resources, String id) {
        List<Problem> problems = new ArrayList<>();
        Parts parts = parts(resources, List.of(PartKind.THING), problems);
        String file = path(PartKind.THING.folder(), ResourceLocation.parse(id));
        for (Problem problem : problems) {
            if (problem.file().equals(file)) {
                throw new Mistake(problem.what());
            }
        }
        return ThingMaker.one(parts, id);
    }

    private Result assemble() {
        Parts parts = parts(resources, PartKind.FILES, problems);
        Map<ResourceLocation, Made> made = new LinkedHashMap<>();
        MappedRegistry<Biome> registry = game.registry(Registries.BIOME);
        Map<String, Biome> known = byId(registry);
        read(resources, BIOME, problems)
                .forEach((id, json) -> {
                    Biome other = known.get(id.toString());
                    if (other != null && OwnBiome.of(other).isEmpty()) {
                        problems.add(
                                new Problem(
                                        path(BIOME, id),
                                        "there is an ordinary biome with this id",
                                        true));
                        return;
                    }
                    made.put(
                            id,
                            json.flatMap(file -> make(parts, id, file, known))
                                    .orElseGet(() -> standIn(id)));
                });
        return new Result(made, List.copyOf(problems));
    }

    /** Replace whole fields before resolving bases, so a faded tree inherits the same plants. */
    private static void withBlocks(
            Map<String, JsonElement> things,
            ResourceLocation id,
            JsonElement file,
            List<Problem> problems) {
        JsonObject change;
        try {
            change = file.getAsJsonObject().deepCopy();
            for (var name : GsonHelper.getAsJsonArray(change, "requires")) {
                if (!BuiltInRegistries.BLOCK.containsKey(
                        ResourceLocation.parse(name.getAsString()))) {
                    return;
                }
            }
        } catch (RuntimeException e) {
            problems.add(
                    new Problem(
                            path("with_blocks", id),
                            "Expected block ids in requires: " + e.getMessage(),
                            true));
            return;
        }
        change.remove("requires");
        JsonElement old = things.get(id.toString());
        if (old != null && !old.isJsonObject()) {
            return;
        }
        JsonObject updated = old == null ? new JsonObject() : old.getAsJsonObject().deepCopy();
        change.entrySet().forEach(field -> updated.add(field.getKey(), field.getValue()));
        things.put(id.toString(), updated);
    }

    /** Every part file that is fine by itself. */
    private static Parts parts(
            ResourceManager resources, List<PartKind<?>> kinds, List<Problem> problems) {
        Map<PartKind<?>, Map<String, JsonElement>> all = new LinkedHashMap<>();
        for (PartKind<?> kind : kinds) {
            Map<String, JsonElement> files = new HashMap<>();
            read(resources, kind.folder(), problems)
                    .forEach((id, json) -> json.ifPresent(file -> files.put(id.toString(), file)));
            if (kind == PartKind.THING) {
                read(resources, "with_blocks", problems)
                        .forEach((id, json) ->
                                json.ifPresent(file -> withBlocks(files, id, file, problems)));
            }
            all.put(kind, files);
        }
        // Each is checked on its own, so a mistake is reported once, at the file that has it.
        Parts parts = new Parts(all);
        Map<PartKind<?>, Map<String, JsonElement>> fine = new HashMap<>();
        all.forEach((kind, files) -> {
            Map<String, JsonElement> good = new HashMap<>(files);
            files.keySet().stream()
                    .sorted()
                    .forEach(id -> {
                        try {
                            // By way of its id, to notice a file that is built on itself.
                            JsonObject whole =
                                    parts.resolve(kind, new JsonPrimitive(id), new ArrayList<>());
                            kind.read(whole);
                        } catch (Mistake e) {
                            good.remove(id);
                            problems.add(
                                    new Problem(
                                            path(kind.folder(), ResourceLocation.parse(id)),
                                            e.getMessage(),
                                            true));
                        }
                    });
            fine.put(kind, good);
        });
        return new Parts(fine);
    }

    private Optional<Made> make(
            Parts parts, ResourceLocation id, JsonElement file, Map<String, Biome> known) {
        String path = path(BIOME, id);
        if (!(file instanceof JsonObject json)) {
            problems.add(new Problem(path, "has to be an object", true));
            return Optional.empty();
        }
        List<String> mistakes = new ArrayList<>();
        List<String> hints = new ArrayList<>();
        Set<String> unknown = new TreeSet<>(json.keySet());
        PartKind.ALL.forEach(kind -> unknown.remove(kind.folder()));
        if (!unknown.isEmpty()) {
            mistakes.add("unknown field: " + String.join(", ", unknown));
        }
        Map<PartKind<?>, JsonObject> resolved = new HashMap<>();
        for (PartKind<?> kind : PartKind.ALL) {
            resolved.put(kind, resolve(parts, kind, json, mistakes, hints));
        }
        Optional<Ground> ground = read(PartKind.GROUND, resolved, mistakes);
        Optional<Shape> shape = read(PartKind.SHAPE, resolved, mistakes);
        Optional<Growth> growth = read(PartKind.GROWTH, resolved, mistakes);
        Optional<Mood> mood = read(PartKind.MOOD, resolved, mistakes);
        Optional<Life> life = read(PartKind.LIFE, resolved, mistakes);
        Optional<Places> places = read(PartKind.PLACES, resolved, mistakes);
        Optional<Location> location = read(PartKind.LOCATION, resolved, mistakes);
        if (!mistakes.isEmpty()) {
            problems.add(new Problem(path, String.join("; ", mistakes), true));
            return Optional.empty();
        }
        if (!shape.orElseThrow().isNone()
                && location.orElseThrow().dimensions().entrySet().stream()
                        .noneMatch(spot ->
                                spot.getKey().equals("minecraft:overworld")
                                        && spot.getValue().rare())) {
            hints.add("shape: only for a rare land in the Overworld, with every in its location");
        }
        Maker maker = new Maker(game, order, hints::add);
        MobSpawnSettings spawns =
                new LifeMaker(known, hints::add).make(life.orElseThrow(), location.orElseThrow());
        Biome biome = maker.biome(growth.orElseThrow(), mood.orElseThrow(), spawns);
        OwnBiome own =
                new OwnBiome(
                        id,
                        true,
                        json.has(PartKind.GROUND.folder())
                                ? maker.ground(ground.orElseThrow(), biome)
                                : null,
                        shape.orElseThrow(),
                        places.orElseThrow(),
                        location.orElseThrow(),
                        mood.orElseThrow().client(),
                        ThingMaker.things(parts, growth.orElseThrow(), hints::add));
        disagreements(biome).forEach(hints::add);
        hints.forEach(hint -> problems.add(new Problem(path, hint, false)));
        own.attach(biome);
        return Optional.of(new Made(biome, own));
    }

    private static JsonObject resolve(
            Parts parts,
            PartKind<?> kind,
            JsonObject biome,
            List<String> mistakes,
            List<String> hints) {
        JsonElement part = biome.get(kind.folder());
        if (part == null) {
            return new JsonObject();
        }
        List<String> found = new ArrayList<>();
        try {
            JsonObject whole = parts.resolve(kind, part, found);
            found.forEach(hint -> hints.add(kind + ": " + hint));
            return whole;
        } catch (Mistake e) {
            mistakes.add(kind + ": " + e.getMessage());
            return new JsonObject();
        }
    }

    private static <T> Optional<T> read(
            PartKind<T> kind, Map<PartKind<?>, JsonObject> resolved, List<String> mistakes) {
        try {
            return Optional.of(kind.read(resolved.get(kind)));
        } catch (Mistake e) {
            mistakes.add(kind + ": " + e.getMessage());
            return Optional.empty();
        }
    }

    /** An empty biome under the id of a file with a mistake. See {@link OwnBiome#whole}. */
    private Made standIn(ResourceLocation id) {
        Maker maker = new Maker(game, order, hint -> {});
        JsonObject nothing = new JsonObject();
        Biome biome =
                maker.biome(
                        PartKind.GROWTH.read(nothing),
                        PartKind.MOOD.read(nothing),
                        new MobSpawnSettings.Builder().build());
        OwnBiome own = new OwnBiome(id, false, null, Places.NONE, Location.NOWHERE);
        own.attach(biome);
        return new Made(biome, own);
    }

    /** Growth of this biome whose order other biomes don't agree on. */
    private List<String> disagreements(Biome biome) {
        return order.conflicts().stream()
                .filter(conflict -> uses(biome, conflict.first()) && uses(biome, conflict.second()))
                .map(conflict ->
                        "growth.features: biomes of other mods have "
                                + name(features.get(conflict.first()))
                                + " and "
                                + name(features.get(conflict.second()))
                                + " in different orders, which can stop the game")
                .toList();
    }

    private boolean uses(Biome biome, PlacedFeature feature) {
        return biome.getGenerationSettings().features().stream()
                .flatMap(step -> step.unwrap().right().orElseThrow().stream())
                .anyMatch(holder -> holder == features.get(feature));
    }

    /** What the biomes that aren't ours list, the game's first and then by id. */
    private List<List<List<PlacedFeature>>> othersGrowth(MappedRegistry<Biome> biomes) {
        Map<String, PlacedFeature> byId = byId(game.registry(Registries.PLACED_FEATURE));
        return byId(biomes).entrySet().stream()
                .filter(entry -> OwnBiome.of(entry.getValue()).isEmpty())
                .sorted(
                        Comparator.comparing((Map.Entry<String, Biome> entry) ->
                                        !entry.getKey().startsWith("minecraft:"))
                                .thenComparing(Map.Entry::getKey))
                .map(entry ->
                        entry.getValue().getGenerationSettings().features().stream()
                                .map(step -> known(step, byId))
                                .toList())
                .toList();
    }

    private static List<PlacedFeature> known(
            HolderSet<PlacedFeature> step, Map<String, PlacedFeature> byId) {
        // A step may also be a tag, which has no content before the world is loaded.
        return step.unwrap().right().stream()
                .flatMap(List::stream)
                .map(holder ->
                        holder.unwrapKey()
                                .map(key -> byId.get(key.location().toString()))
                                .orElseGet(() -> holder.isBound() ? holder.value() : null))
                .filter(feature -> feature != null)
                .toList();
    }

    /** The files of one folder. Empty for one that isn't JSON. */
    private static Map<ResourceLocation, Optional<JsonElement>> read(
            ResourceManager resources, String folder, List<Problem> problems) {
        Map<ResourceLocation, Optional<JsonElement>> files = new TreeMap<>();
        FileToIdConverter names = FileToIdConverter.json(FOLDER + folder);
        for (Map.Entry<ResourceLocation, Resource> entry :
                names.listMatchingResources(resources).entrySet()) {
            ResourceLocation id = names.fileToId(entry.getKey());
            try (Reader reader = entry.getValue().openAsReader()) {
                files.put(id, Optional.of(JsonParser.parseReader(reader)));
            } catch (IOException | JsonParseException e) {
                files.put(id, Optional.empty());
                problems.add(
                        new Problem(path(folder, id), "not valid JSON: " + e.getMessage(), true));
            }
        }
        return files;
    }

    private static String path(String folder, ResourceLocation id) {
        return "data/" + id.getNamespace() + "/" + FOLDER + folder + "/" + id.getPath() + ".json";
    }

    /**
     * @param holder null for one that a biome has written into itself, without an id
     */
    private static String name(@Nullable Holder<?> holder) {
        return holder == null ? "?" : holder.unwrapKey().orElseThrow().location().toString();
    }

    /**
     * The entries of a registry with their holders, whose values can't be asked for before the
     * registry is closed. Entries that are equal are one, with the first id.
     */
    static <T> Map<T, Holder<T>> values(MappedRegistry<T> registry) {
        return registry.byValue.entrySet().stream()
                .sorted(Comparator.comparing(entry -> entry.getValue().key().location()))
                .collect(
                        Collectors.toMap(
                                Map.Entry::getKey,
                                Map.Entry::getValue,
                                (a, b) -> a,
                                LinkedHashMap::new));
    }

    static <T> Map<String, T> byId(MappedRegistry<T> registry) {
        Map<String, T> values = new HashMap<>();
        new IdentityHashMap<>(registry.byValue)
                .forEach((value, holder) -> values.put(holder.key().location().toString(), value));
        return values;
    }
}
