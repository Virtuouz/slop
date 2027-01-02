package io.github.virtuouz.slop.poi.impl;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Catalog;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.LootTheme;
import io.github.virtuouz.slop.poi.planner.data.Parts;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Shape;
import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.data.Trial;
import io.github.virtuouz.slop.poi.site.SiteKinds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/**
 * The data pack registries. Players never get them, so they can join without the mod. Like all such
 * registries they are read when the world starts.
 */
public final class PoiRegistries {
    public static final ResourceKey<Registry<Loaded<Poi>>> POIS = key(Catalog.POI);
    public static final ResourceKey<Registry<Loaded<Purpose>>> PURPOSES = key(Catalog.PURPOSE);
    public static final ResourceKey<Registry<Loaded<RoomType>>> ROOMS = key(Catalog.ROOM);
    public static final ResourceKey<Registry<Loaded<Style>>> STYLES = key(Catalog.STYLE);
    public static final ResourceKey<Registry<Loaded<History>>> HISTORIES = key(Catalog.HISTORY);

    public static final ResourceKey<Registry<Loaded<Shape>>> SHAPES = key(Catalog.SHAPE);

    public static final ResourceKey<Registry<Loaded<Piece.File>>> PIECES = key(Catalog.PIECE);

    public static final ResourceKey<Registry<Loaded<Parts>>> PARTS = key(Catalog.PARTS);

    public static final ResourceKey<Registry<Loaded<LootTheme>>> LOOT_THEMES =
            key(Catalog.LOOT_THEME);

    public static final ResourceKey<Registry<Loaded<Trial>>> TRIALS = key(Catalog.TRIAL);

    private PoiRegistries() {}

    public static void register() {
        DynamicRegistries.register(POIS, Loaded.codec(Poi.CODEC));
        DynamicRegistries.register(PURPOSES, Loaded.codec(Purpose.CODEC));
        DynamicRegistries.register(ROOMS, Loaded.codec(RoomType.CODEC));
        DynamicRegistries.register(STYLES, Loaded.codec(Style.CODEC));
        DynamicRegistries.register(HISTORIES, Loaded.codec(History.CODEC));
        DynamicRegistries.register(SHAPES, Loaded.codec(Shape.CODEC));
        DynamicRegistries.register(PIECES, Loaded.codec(Piece.File.CODEC));
        DynamicRegistries.register(PARTS, Loaded.codec(Parts.CODEC));
        DynamicRegistries.register(LOOT_THEMES, Loaded.codec(LootTheme.CODEC));
        DynamicRegistries.register(TRIALS, Loaded.codec(Trial.CODEC));
    }

    private static <T> ResourceKey<Registry<T>> key(String name) {
        return ResourceKey.createRegistryKey(
                ResourceLocation.fromNamespaceAndPath(SlopPoi.MOD_ID, name));
    }

    /** What the server's data packs add up to, and everything that is wrong with them. */
    public record Read(Catalog catalog, List<Catalog.Problem> problems) {}

    public static Read read(MinecraftServer server) {
        List<Catalog.Problem> problems = new ArrayList<>();
        Catalog.Files files =
                new Catalog.Files(
                        entries(server, POIS, problems),
                        entries(server, PURPOSES, problems),
                        entries(server, ROOMS, problems),
                        entries(server, STYLES, problems),
                        entries(server, HISTORIES, problems),
                        entries(server, SHAPES, problems),
                        roomTags(server),
                        pieces(server, problems),
                        entries(server, PARTS, problems),
                        entries(server, LOOT_THEMES, problems),
                        entries(server, TRIALS, problems));
        Set<String> lootTables = new TreeSet<>();
        server.reloadableRegistries()
                .getKeys(Registries.LOOT_TABLE)
                .forEach(id -> lootTables.add(id.toString()));
        Catalog catalog =
                Catalog.of(
                        files,
                        new Catalog.Known(
                                id ->
                                        BuiltInRegistries.BLOCK.containsKey(
                                                ResourceLocation.parse(id)),
                                id ->
                                        BuiltInRegistries.ENTITY_TYPE.containsKey(
                                                ResourceLocation.parse(id)),
                                lootTables::contains,
                                SiteKinds::check));
        problems.addAll(catalog.problems());
        return new Read(catalog, List.copyOf(problems));
    }

    private static <T> Map<String, T> entries(
            MinecraftServer server,
            ResourceKey<Registry<Loaded<T>>> key,
            List<Catalog.Problem> problems) {
        Map<String, T> entries = new LinkedHashMap<>();
        server.registryAccess()
                .registryOrThrow(key)
                .holders()
                .sorted((a, b) -> a.key().location().compareTo(b.key().location()))
                .forEach(holder -> {
                    String id = holder.key().location().toString();
                    holder.value()
                            .value()
                            .ifPresentOrElse(
                                    value -> entries.put(id, value),
                                    () ->
                                            problems.add(
                                                    new Catalog.Problem(
                                                            key.location().getPath(),
                                                            id,
                                                            holder.value().error(),
                                                            true)));
                });
        return entries;
    }

    /** The piece files with their structures, which may also be ones saved in this world. */
    public static Map<String, Piece> pieces(
            MinecraftServer server, List<Catalog.Problem> problems) {
        Map<String, Piece> pieces = new LinkedHashMap<>();
        entries(server, PIECES, problems)
                .forEach((id, file) -> {
                    List<Piece.Variant> variants = new ArrayList<>();
                    for (String structure : file.structures()) {
                        try {
                            variants.add(variant(server, structure, file.at()));
                        } catch (RuntimeException e) {
                            problems.add(
                                    new Catalog.Problem(
                                            Catalog.PIECE,
                                            id,
                                            "structures: " + structure + ": " + e.getMessage(),
                                            false));
                        }
                    }
                    if (!variants.isEmpty()) {
                        pieces.put(id, Piece.of(file, variants));
                    }
                });
        return pieces;
    }

    private static Piece.Variant variant(MinecraftServer server, String structure, Piece.At at) {
        return PieceLoader.read(
                server.getStructureManager()
                        .get(ResourceLocation.parse(structure))
                        .orElseThrow(() -> new IllegalArgumentException("there is no such file"))
                        .save(new CompoundTag()),
                at);
    }

    private static Map<String, Set<String>> roomTags(MinecraftServer server) {
        Map<String, Set<String>> tags = new LinkedHashMap<>();
        server.registryAccess()
                .registryOrThrow(ROOMS)
                .getTags()
                .forEach(tag -> {
                    Set<String> members = new TreeSet<>();
                    tag.getSecond()
                            .forEach(holder ->
                                    holder.unwrapKey()
                                            .ifPresent(room ->
                                                    members.add(room.location().toString())));
                    tags.put(tag.getFirst().location().toString(), members);
                });
        return tags;
    }
}
