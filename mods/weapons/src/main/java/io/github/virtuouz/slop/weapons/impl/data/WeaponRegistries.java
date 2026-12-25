package io.github.virtuouz.slop.weapons.impl.data;

import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.score.PowerCurve;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * The mod's data pack registries. They are synced, so players get the server's values, and like all
 * such registries they are read when the world starts.
 */
public final class WeaponRegistries {
    static final ResourceKey<Registry<Part>> PARTS_KEY = key("part");

    public static final ResourceKey<Registry<Loaded<WeaponType>>> TYPES = key("weapon_type");
    public static final ResourceKey<Registry<Loaded<Part>>> PARTS = key("part");
    public static final ResourceKey<Registry<Loaded<Material>>> MATERIALS = key("material");
    public static final ResourceKey<Registry<Loaded<Rarity>>> RARITIES = key("rarity");
    public static final ResourceKey<Registry<Loaded<PowerCurve>>> CURVES = key("power_curve");
    public static final ResourceKey<Registry<Loaded<EffectData>>> EFFECTS = key("effect");

    public static final ResourceKey<Registry<Loaded<GemData>>> GEMS = key("gem");

    public static final ResourceKey<Registry<Loaded<Named>>> NAMED = key("named");

    public static final ResourceKey<Registry<Loaded<WeaponSize>>> SIZES = key("size");

    private static final ResourceLocation DEFAULT_CURVE = id("default");

    private WeaponRegistries() {}

    public static void register() {
        DynamicRegistries.registerSynced(TYPES, Loaded.codec(WeaponType.CODEC));
        DynamicRegistries.registerSynced(PARTS, Loaded.codec(Part.CODEC));
        DynamicRegistries.registerSynced(MATERIALS, Loaded.codec(Material.CODEC));
        DynamicRegistries.registerSynced(RARITIES, Loaded.codec(Rarity.CODEC));
        DynamicRegistries.registerSynced(CURVES, Loaded.codec(CurveData.CODEC));
        DynamicRegistries.registerSynced(EFFECTS, Loaded.codec(EffectData.CODEC));
        DynamicRegistries.registerSynced(GEMS, Loaded.codec(GemData.CODEC));
        DynamicRegistries.registerSynced(NAMED, Loaded.codec(Named.CODEC));
        DynamicRegistries.registerSynced(SIZES, Loaded.codec(WeaponSize.CODEC));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }

    private static <T> ResourceKey<Registry<T>> key(String name) {
        return ResourceKey.createRegistryKey(id(name));
    }

    /** The entry, or empty if there is none or its file is broken. */
    public static <T> Optional<T> get(
            HolderLookup.Provider registries,
            ResourceKey<Registry<Loaded<T>>> registry,
            ResourceLocation id) {
        return registries
                .lookup(registry)
                .flatMap(lookup -> lookup.get(ResourceKey.create(registry, id)))
                .flatMap(holder -> holder.value().value());
    }

    public static Optional<WeaponType> typeOf(HolderLookup.Provider registries, Item item) {
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        return registries.lookup(TYPES).stream()
                .flatMap(lookup -> lookup.listElements())
                .map(Holder::value)
                .flatMap(loaded -> loaded.value().stream())
                .filter(type -> type.item().equals(itemId))
                .findFirst();
    }

    /** A blade or handle and its ID. */
    public record Fitting(ResourceLocation id, Part part) {}

    /** The blades or handles that fit this kind of weapon, sorted by ID. */
    public static List<Fitting> fitting(
            HolderLookup.Provider registries, WeaponType type, Part.Slot slot) {
        TagKey<Part> wanted = slot == Part.Slot.BLADE ? type.blades() : type.handles();
        return registries
                .lookup(PARTS)
                .flatMap(lookup -> lookup.get(TagKey.create(PARTS, wanted.location())))
                .stream()
                .flatMap(holders -> holders.stream())
                .flatMap(holder ->
                        holder.unwrapKey().stream()
                                .flatMap(key ->
                                        holder.value().value().stream()
                                                .map(part -> new Fitting(key.location(), part))))
                .filter(fitting -> fitting.part().slot() == slot)
                .sorted(Comparator.comparing(Fitting::id))
                .toList();
    }

    public static PowerCurve curve(HolderLookup.Provider registries) {
        return get(registries, CURVES, DEFAULT_CURVE).orElse(PowerCurve.DEFAULT);
    }

    /** What a pack's author should hear about: each line names the file. */
    public static List<String> problems(HolderLookup.Provider registries) {
        List<String> problems = new ArrayList<>();
        report(registries, TYPES, problems);
        report(registries, PARTS, problems);
        report(registries, MATERIALS, problems);
        report(registries, RARITIES, problems);
        report(registries, CURVES, problems);
        report(registries, EFFECTS, problems);
        report(registries, GEMS, problems);
        report(registries, NAMED, problems);
        report(registries, SIZES, problems);
        return problems;
    }

    private static <T> void report(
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
