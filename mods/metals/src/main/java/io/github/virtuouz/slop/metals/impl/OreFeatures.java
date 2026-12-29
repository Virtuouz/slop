package io.github.virtuouz.slop.metals.impl;

import io.github.virtuouz.slop.metals.SlopMetals;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.GenerationStep;

/** Puts our ores into new land, in the biomes of the tags {@code slop_metals:has_ore/<metal>}. */
public final class OreFeatures {
    private OreFeatures() {}

    public static void register() {
        add("tin");
        add("silver");
        add("cobalt");
        add("bloodiron");
    }

    private static void add(String metal) {
        BiomeModifications.addFeature(
                BiomeSelectors.tag(
                        TagKey.create(Registries.BIOME, SlopMetals.id("has_ore/" + metal))),
                GenerationStep.Decoration.UNDERGROUND_ORES,
                ResourceKey.create(Registries.PLACED_FEATURE, SlopMetals.id("ore_" + metal)));
    }
}
