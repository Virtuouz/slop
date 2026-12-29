package io.github.virtuouz.slop.weapons.impl.data;

import com.google.common.collect.MapMaker;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries.Fitting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * Which blades and handles make which kind of weapon. Asked for every weapon every tick and for
 * every one that is drawn, so it is worked out once, and again when tags are read anew.
 *
 * <p>What a weapon is, its item says. Its parts only decide when one of them is swapped.
 */
public final class Kinds {
    // By the registry of weapon types: a player's game has its own beside that of its server.
    private static final Map<Object, Kinds> BUILT = new MapMaker().weakKeys().makeMap();
    private static final Kinds NONE = new Kinds(Map.of(), Map.of(), new Links());

    /**
     * @param twoHanded whether it takes both hands, before what is on a weapon
     * @param ours whether its item is one of ours, so that a workbench can make it
     * @param tags the tags of weapon types it is in
     */
    public record Kind(
            ResourceLocation id,
            WeaponType type,
            boolean twoHanded,
            boolean ours,
            List<Fitting> blades,
            List<Fitting> handles,
            Set<ResourceLocation> tags) {
        /** The parts that fit, sorted by ID. */
        public List<Fitting> parts(Part.Slot slot) {
            return slot == type.core() ? blades : slot == type.mount() ? handles : List.of();
        }

        public boolean takes(Part.Slot slot, ResourceLocation part) {
            return parts(slot).stream().anyMatch(fitting -> fitting.id().equals(part));
        }

        /** Whether an effect is for weapons of this kind. */
        public boolean takes(EffectData effect) {
            return effect.typeTag().map(tags::contains).orElse(true);
        }

        public Item item() {
            return BuiltInRegistries.ITEM.get(type.item());
        }
    }

    /** What there is besides the kinds and parts. */
    static final class Links {
        Set<ResourceLocation> classes = Set.of();
        Map<ResourceLocation, HandleLength> lengths = Map.of();
        Function<ResourceLocation, Set<ResourceLocation>> partTags = tag -> Set.of();
        Map<ResourceLocation, Set<ResourceLocation>> typeTags = Map.of();
        Predicate<ResourceLocation> ours = item -> true;
    }

    private final List<Kind> kinds;
    private final Map<ResourceLocation, Kind> byId = new HashMap<>();
    private final Map<ResourceLocation, Kind> byItem = new HashMap<>();
    private final Map<Part.Slot, List<Fitting>> parts = new HashMap<>();
    // Every class with every length there is a part of, and the kinds that they make.
    private final Map<ResourceLocation, Map<ResourceLocation, List<ResourceLocation>>> table =
            new TreeMap<>();
    private final List<String> problems = new ArrayList<>();

    Kinds(Map<ResourceLocation, WeaponType> types, Map<ResourceLocation, Part> all, Links links) {
        Map<ResourceLocation, WeaponType> sorted = new TreeMap<>(types);
        Map<ResourceLocation, ResourceLocation> fits = new TreeMap<>();
        all.forEach((id, part) ->
                part.fits()
                        .or(() -> fromTags(sorted, links, part.slot(), id))
                        .ifPresent(found -> fits.put(id, found)));
        for (Part.Slot slot : Part.Slot.values()) {
            parts.put(slot, fitting(all, (id, part) -> part.slot() == slot));
        }
        List<Kind> made = new ArrayList<>();
        sorted.forEach((id, type) -> {
            Kind kind =
                    new Kind(
                            id,
                            type,
                            type.ownHands()
                                    .or(() ->
                                            type.handle()
                                                    .map(links.lengths::get)
                                                    .map(HandleLength::twoHanded))
                                    .orElse(false),
                            links.ours.test(type.item()),
                            parts(all, fits, links, type, type.core()),
                            parts(all, fits, links, type, type.mount()),
                            Set.copyOf(links.typeTags.getOrDefault(id, Set.of())));
            made.add(kind);
            byId.put(id, kind);
            Kind other = byItem.putIfAbsent(type.item(), kind);
            if (other != null) {
                problem(id, "item: " + type.item() + " is that of " + other.id() + " already");
            }
        });
        kinds = List.copyOf(made);
        fill(all, fits);
        check(all, links);
    }

    private static List<Fitting> fitting(
            Map<ResourceLocation, Part> all, BiPredicate<ResourceLocation, Part> which) {
        return all.entrySet().stream()
                .filter(entry -> which.test(entry.getKey(), entry.getValue()))
                .map(entry -> new Fitting(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(Fitting::id))
                .toList();
    }

    private static List<Fitting> parts(
            Map<ResourceLocation, Part> all,
            Map<ResourceLocation, ResourceLocation> fits,
            Links links,
            WeaponType type,
            Part.Slot slot) {
        Set<ResourceLocation> named = tagged(links, type, slot);
        Optional<ResourceLocation> wanted = wanted(type, slot);
        return fitting(
                all,
                (id, part) ->
                        part.slot() == slot
                                && (named.contains(id)
                                        || wanted.isPresent()
                                                && wanted.get().equals(fits.get(id))));
    }

    /** A part of an older pack says nothing itself, but a kind's tag may list it. */
    private static Optional<ResourceLocation> fromTags(
            Map<ResourceLocation, WeaponType> types,
            Links links,
            Part.Slot slot,
            ResourceLocation part) {
        return types.values().stream()
                .filter(type -> tagged(links, type, slot).contains(part))
                .flatMap(type -> wanted(type, slot).stream())
                .findFirst();
    }

    private static Optional<ResourceLocation> wanted(WeaponType type, Part.Slot slot) {
        return slot.core() ? type.head() : type.handle();
    }

    private static Set<ResourceLocation> tagged(Links links, WeaponType type, Part.Slot slot) {
        return (slot.core() ? type.blades() : type.handles())
                .map(tag -> links.partTags.apply(tag.location()))
                .orElse(Set.of());
    }

    private void fill(
            Map<ResourceLocation, Part> all, Map<ResourceLocation, ResourceLocation> fits) {
        Map<Part.Slot, Set<ResourceLocation>> used = new HashMap<>();
        fits.forEach((id, found) ->
                used.computeIfAbsent(all.get(id).slot(), slot -> new TreeSet<>()).add(found));
        fill(used, Part.Slot.BLADE, Part.Slot.HANDLE);
        fill(used, Part.Slot.LIMBS, Part.Slot.GRIP);
    }

    private void fill(Map<Part.Slot, Set<ResourceLocation>> used, Part.Slot core, Part.Slot mount) {
        for (ResourceLocation head : used.getOrDefault(core, Set.of())) {
            for (ResourceLocation length : used.getOrDefault(mount, Set.of())) {
                table.computeIfAbsent(head, key -> new TreeMap<>())
                        .put(
                                length,
                                kinds.stream()
                                        .filter(kind ->
                                                kind.type().head().equals(Optional.of(head))
                                                        && kind.type()
                                                                .handle()
                                                                .equals(Optional.of(length)))
                                        .map(Kind::id)
                                        .toList());
            }
        }
    }

    private void check(Map<ResourceLocation, Part> all, Links links) {
        for (Kind kind : kinds) {
            kind.type()
                    .head()
                    .filter(id -> !links.classes.contains(id))
                    .ifPresent(id -> problem(kind.id(), "head: there is no head class " + id));
            kind.type()
                    .handle()
                    .filter(id -> !links.lengths.containsKey(id))
                    .ifPresent(id -> problem(kind.id(), "handle: there is no handle length " + id));
            if (!kind.ours()) {
                problem(
                        kind.id(),
                        "item: "
                                + kind.type().item()
                                + " is none of Slop Weapons' items, so no workbench makes this"
                                + " kind. See slop_weapons:items in the mod's README");
            }
            for (Part.Slot slot : List.of(kind.type().core(), kind.type().mount())) {
                if (kind.parts(slot).isEmpty()) {
                    problem(kind.id(), "there is no " + slot.getSerializedName() + " for it");
                }
            }
        }
        new TreeMap<>(all)
                .forEach((id, part) -> {
                    part.headClass()
                            .filter(found -> !links.classes.contains(found))
                            .ifPresent(found ->
                                    problems.add(file("part", id) + "class: there is no " + found));
                    part.length()
                            .filter(found -> !links.lengths.containsKey(found))
                            .ifPresent(found ->
                                    problems.add(
                                            file("part", id) + "length: there is no " + found));
                    if (kinds.stream().noneMatch(kind -> kind.takes(part.slot(), id))) {
                        problems.add(file("part", id) + "no kind of weapon has it");
                    }
                });
        table.forEach((head, row) ->
                row.forEach((length, made) -> {
                    if (made.size() > 1) {
                        problems.add(
                                "Weapon types "
                                        + made
                                        + " are all "
                                        + head
                                        + " with "
                                        + length
                                        + ". A workbench makes the first");
                    }
                }));
    }

    private void problem(ResourceLocation kind, String what) {
        problems.add(file("weapon_type", kind) + what);
    }

    private static String file(String folder, ResourceLocation id) {
        return "data/"
                + id.getNamespace()
                + "/slop_weapons/"
                + folder
                + "/"
                + id.getPath()
                + ".json: ";
    }

    static void register() {
        CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> BUILT.clear());
    }

    /** The kinds of this world. The same object until something about them changed. */
    public static Kinds of(HolderLookup.Provider registries) {
        var types = registries.lookup(WeaponRegistries.TYPES);
        if (types.isEmpty()) {
            return NONE;
        }
        Kinds found = BUILT.get(types.get());
        return found != null
                ? found
                : BUILT.computeIfAbsent(types.get(), key -> read(registries, types.get()));
    }

    private static Kinds read(
            HolderLookup.Provider registries,
            HolderLookup.RegistryLookup<Loaded<WeaponType>> types) {
        Links links = new Links();
        links.classes = all(registries, WeaponRegistries.HEAD_CLASSES).keySet();
        links.lengths = all(registries, WeaponRegistries.HANDLE_LENGTHS);
        Map<ResourceLocation, Set<ResourceLocation>> parts =
                registries.lookup(WeaponRegistries.PARTS).map(Kinds::tags).orElse(Map.of());
        links.partTags = tag -> parts.getOrDefault(tag, Set.of());
        links.typeTags = new HashMap<>();
        tags(types)
                .forEach((tag, ids) ->
                        ids.forEach(id ->
                                links.typeTags
                                        .computeIfAbsent(id, key -> new HashSet<>())
                                        .add(tag)));
        links.ours = item -> BuiltInRegistries.ITEM.get(item) instanceof WeaponItem;
        return new Kinds(
                all(registries, WeaponRegistries.TYPES),
                all(registries, WeaponRegistries.PARTS),
                links);
    }

    private static <T> Map<ResourceLocation, T> all(
            HolderLookup.Provider registries, ResourceKey<Registry<Loaded<T>>> registry) {
        return registries.lookup(registry).stream()
                .flatMap(HolderLookup::listElements)
                .filter(holder -> holder.value().value().isPresent())
                .collect(
                        Collectors.toMap(
                                holder -> holder.key().location(),
                                holder -> holder.value().value().orElseThrow()));
    }

    /** What each tag holds. */
    private static <T> Map<ResourceLocation, Set<ResourceLocation>> tags(
            HolderLookup.RegistryLookup<T> lookup) {
        return lookup.listTags()
                .collect(
                        Collectors.toMap(
                                tag -> tag.key().location(),
                                tag ->
                                        tag.stream()
                                                .flatMap(holder -> holder.unwrapKey().stream())
                                                .map(ResourceKey::location)
                                                .collect(Collectors.toSet())));
    }

    /** All kinds, sorted by ID. */
    public List<Kind> all() {
        return kinds;
    }

    public Optional<Kind> of(Item item) {
        return Optional.ofNullable(byItem.get(BuiltInRegistries.ITEM.getKey(item)));
    }

    public Optional<Kind> of(ResourceLocation id) {
        return Optional.ofNullable(byId.get(id));
    }

    /**
     * What a weapon becomes with these parts: it stays what it is if it can, else the first kind
     * that takes both. With one part unknown nothing else can be said, so then it only stays.
     */
    public Optional<Kind> with(
            Kind now, Optional<ResourceLocation> blade, Optional<ResourceLocation> handle) {
        if (now.type().ranged()) return Optional.empty();
        boolean known =
                blade.map(id -> isPart(Part.Slot.BLADE, id)).orElse(false)
                        && handle.map(id -> isPart(Part.Slot.HANDLE, id)).orElse(false);
        return Stream.concat(
                        Stream.of(now),
                        known
                                ? kinds.stream()
                                        .filter(Kind::ours)
                                        .filter(kind -> !kind.type().ranged())
                                : Stream.of())
                .filter(kind ->
                        takes(kind, Part.Slot.BLADE, blade)
                                && takes(kind, Part.Slot.HANDLE, handle))
                .findFirst();
    }

    /**
     * Whether an effect came to this kind by a swapped part: it isn't for it, but for another one
     * that a workbench makes. One that no such kind takes was given on purpose, and works.
     */
    public boolean isLeftOver(Kind kind, EffectData effect) {
        return !kind.takes(effect)
                && kinds.stream().anyMatch(other -> other.ours() && other.takes(effect));
    }

    /** A part that isn't there, or that no data describes any more, fits everything. */
    private boolean takes(Kind kind, Part.Slot slot, Optional<ResourceLocation> part) {
        return part.filter(id -> isPart(slot, id)).map(id -> kind.takes(slot, id)).orElse(true);
    }

    private boolean isPart(Part.Slot slot, ResourceLocation id) {
        return parts.get(slot).stream().anyMatch(fitting -> fitting.id().equals(id));
    }

    /** Every blade or every handle, sorted by ID. */
    public List<Fitting> parts(Part.Slot slot) {
        return parts.get(slot);
    }

    /** By head class and handle length, those that some part has: the kinds they make. */
    public Map<ResourceLocation, Map<ResourceLocation, List<ResourceLocation>>> table() {
        return table;
    }

    /** The combinations that make no kind, such as {@code axe + short}. */
    public List<String> gaps() {
        List<String> gaps = new ArrayList<>();
        table.forEach((head, row) ->
                row.forEach((length, made) -> {
                    if (made.isEmpty()) {
                        gaps.add(shown(head) + " + " + shown(length));
                    }
                }));
        return gaps;
    }

    /** An ID, short if it is one of ours. */
    public static String shown(ResourceLocation id) {
        return id.getNamespace().equals("slop_weapons") ? id.getPath() : id.toString();
    }

    /** What a pack's author should hear about. */
    public List<String> problems() {
        return problems;
    }
}
