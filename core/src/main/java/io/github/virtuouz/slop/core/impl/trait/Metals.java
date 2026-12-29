package io.github.virtuouz.slop.core.impl.trait;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.impl.gear.GearMods;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Which traits there are, and which of them are in an item. */
public final class Metals {
    public static final ResourceKey<Registry<Loaded<Trait>>> TRAITS =
            ResourceKey.createRegistryKey(
                    ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "trait"));

    private Metals() {}

    static void register() {
        // Without a metal of this kind nothing is sent, so the core alone asks nothing of a
        // player's game.
        DynamicRegistries.registerSynced(
                TRAITS, Loaded.codec(Trait.CODEC), DynamicRegistries.SyncOption.SKIP_WHEN_EMPTY);
    }

    public static Optional<Trait> trait(HolderLookup.Provider registries, ResourceLocation id) {
        return Loaded.get(registries, TRAITS, id);
    }

    static boolean any(HolderLookup.Provider registries) {
        return registries
                .lookup(TRAITS)
                .filter(all -> all.listElementIds().findAny().isPresent())
                .isPresent();
    }

    /** The traits' IDs, and how much of the item each metal is. A gear mod's word comes first. */
    public static Map<ResourceLocation, Double> of(
            ItemStack stack, HolderLookup.Provider registries) {
        if (stack.isEmpty()) {
            return Map.of();
        }
        for (GearMod mod : GearMods.all()) {
            Map<ResourceLocation, Double> metals = mod.metals(stack, registries);
            if (!metals.isEmpty()) {
                return metals;
            }
        }
        return registries
                .lookup(TRAITS)
                .flatMap(all ->
                        all.listElements()
                                .filter(holder ->
                                        holder.value()
                                                .value()
                                                .filter(t -> t.isOf(stack))
                                                .isPresent())
                                .map(holder -> holder.key().location())
                                .min(ResourceLocation::compareTo))
                .map(id -> Map.of(id, 1.0))
                .orElse(Map.of());
    }

    static void report(HolderLookup.Provider registries) {
        List<String> problems = new ArrayList<>();
        Loaded.report(registries, TRAITS, problems);
        problems.forEach(SlopCore.LOGGER::error);
    }
}
