package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

/** The files about patterns and materials, found by what they are about and not by their name. */
public final class TrimData {
    /** Where trims count, from the head down. */
    static final List<EquipmentSlot> SLOTS =
            List.of(
                    EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.FEET);

    private record Index(
            Map<ResourceLocation, PatternData> patterns,
            Map<ResourceLocation, MaterialData> materials) {}

    // The files of a world never change while it runs. In a game that is both server and player,
    // each has its own.
    private static final Map<HolderLookup.Provider, Index> INDEXES = new WeakHashMap<>();

    private TrimData() {}

    public static Optional<PatternData> pattern(
            HolderLookup.Provider registries, ResourceLocation pattern) {
        return Optional.ofNullable(index(registries).patterns.get(pattern));
    }

    public static Optional<MaterialData> material(
            HolderLookup.Provider registries, ResourceLocation material) {
        return Optional.ofNullable(index(registries).materials.get(material));
    }

    private static Index index(HolderLookup.Provider registries) {
        synchronized (INDEXES) {
            return INDEXES.computeIfAbsent(
                    registries,
                    key ->
                            new Index(
                                    byName(
                                            key,
                                            ArmorRegistries.TRIM_PATTERNS,
                                            PatternData::pattern,
                                            null),
                                    byName(
                                            key,
                                            ArmorRegistries.TRIM_MATERIALS,
                                            MaterialData::material,
                                            null)));
        }
    }

    /** The first file by name counts, if two are about the same. */
    private static <T> Map<ResourceLocation, T> byName(
            HolderLookup.Provider registries,
            ResourceKey<Registry<Loaded<T>>> registry,
            Function<T, ResourceLocation> about,
            List<String> problems) {
        Map<ResourceLocation, T> found = new HashMap<>();
        for (GearRolls.Entry<T> entry : GearRolls.all(registries, registry)) {
            ResourceLocation of = about.apply(entry.value());
            if (found.putIfAbsent(of, entry.value()) != null && problems != null) {
                problems.add(
                        registry.location()
                                + " "
                                + entry.id()
                                + " is skipped: another file is about "
                                + of
                                + " already");
            }
        }
        return found;
    }

    /** What a pack's author should hear about. */
    public static List<String> problems(HolderLookup.Provider registries) {
        List<String> problems = new ArrayList<>();
        byName(registries, ArmorRegistries.TRIM_PATTERNS, PatternData::pattern, problems);
        byName(registries, ArmorRegistries.TRIM_MATERIALS, MaterialData::material, problems);
        return problems;
    }

    /** The ID of a pattern or material, unless it was made up inside an item. */
    static Optional<ResourceLocation> id(Holder<?> pattern) {
        return pattern.unwrapKey().map(ResourceKey::location);
    }
}
