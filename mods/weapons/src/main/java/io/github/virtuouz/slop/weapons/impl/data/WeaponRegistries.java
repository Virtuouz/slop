package io.github.virtuouz.slop.weapons.impl.data;

import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.score.PowerCurve;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * The mod's data pack registries. They are synced, so players get the server's values, and like all
 * such registries they are read when the world starts.
 */
public final class WeaponRegistries {
    static final ResourceKey<Registry<Part>> PARTS_KEY = key("part");

    public static final ResourceKey<Registry<Loaded<WeaponType>>> TYPES = key("weapon_type");
    public static final ResourceKey<Registry<Loaded<Part>>> PARTS = key("part");
    public static final ResourceKey<Registry<Loaded<HeadClass>>> HEAD_CLASSES = key("head_class");
    public static final ResourceKey<Registry<Loaded<HandleLength>>> HANDLE_LENGTHS =
            key("handle_length");
    public static final ResourceKey<Registry<Loaded<Material>>> MATERIALS = key("material");
    public static final ResourceKey<Registry<Loaded<TradeData>>> FAMILIES = key("material_family");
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
        DynamicRegistries.registerSynced(HEAD_CLASSES, Loaded.codec(HeadClass.CODEC));
        DynamicRegistries.registerSynced(HANDLE_LENGTHS, Loaded.codec(HandleLength.CODEC));
        DynamicRegistries.registerSynced(MATERIALS, Loaded.codec(Material.CODEC));
        DynamicRegistries.registerSynced(FAMILIES, Loaded.codec(TradeData.CODEC));
        DynamicRegistries.registerSynced(RARITIES, Loaded.codec(Rarity.CODEC));
        DynamicRegistries.registerSynced(CURVES, Loaded.codec(CurveData.CODEC));
        DynamicRegistries.registerSynced(EFFECTS, Loaded.codec(EffectData.CODEC));
        DynamicRegistries.registerSynced(GEMS, Loaded.codec(GemData.CODEC));
        DynamicRegistries.registerSynced(NAMED, Loaded.codec(Named.CODEC));
        DynamicRegistries.registerSynced(SIZES, Loaded.codec(WeaponSize.CODEC));
        Kinds.register();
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
        return Kinds.of(registries).of(item).map(Kinds.Kind::type);
    }

    /** A blade or handle and its ID. */
    public record Fitting(ResourceLocation id, Part part) {}

    public static PowerCurve curve(HolderLookup.Provider registries) {
        return get(registries, CURVES, DEFAULT_CURVE).orElse(PowerCurve.DEFAULT);
    }

    /** What a pack's author should hear about: each line names the file. */
    public static List<String> problems(HolderLookup.Provider registries) {
        List<String> problems = new ArrayList<>();
        Loaded.report(registries, TYPES, problems);
        Loaded.report(registries, PARTS, problems);
        Loaded.report(registries, HEAD_CLASSES, problems);
        Loaded.report(registries, HANDLE_LENGTHS, problems);
        Loaded.report(registries, MATERIALS, problems);
        Loaded.report(registries, FAMILIES, problems);
        Loaded.report(registries, RARITIES, problems);
        Loaded.report(registries, CURVES, problems);
        Loaded.report(registries, EFFECTS, problems);
        Loaded.report(registries, GEMS, problems);
        Loaded.report(registries, NAMED, problems);
        Loaded.report(registries, SIZES, problems);
        return problems;
    }
}
