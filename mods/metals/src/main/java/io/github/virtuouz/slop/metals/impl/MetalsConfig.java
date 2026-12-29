package io.github.virtuouz.slop.metals.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * {@code config/slop_metals.json}. The chain itself is data, see {@link Metal}, and so is what
 * melts where, see {@link Heat}.
 *
 * @param pickaxeGates whether each pickaxe opens the next material
 * @param heatGates whether some metals need a hotter furnace; it chooses recipes, so it counts from
 *     the next time those are read
 * @param steelSeconds how long an ingot of steel melts, also from the next time recipes are read
 * @param netherFuelSeconds how long a nether fuel burns in a Nether-fired furnace
 * @param anvilGates whether each anvil shapes metals only up to its level, and the game's diamond
 *     gear takes steel; the recipes count from the next time they are read
 * @param anvilHeat whether shaping needs a fire near the anvil
 * @param metalRecipes whether the new metals take the place of iron and gold in recipes, also from
 *     the next time recipes are read
 */
public record MetalsConfig(
        boolean pickaxeGates,
        boolean heatGates,
        int steelSeconds,
        int netherFuelSeconds,
        boolean anvilGates,
        boolean anvilHeat,
        boolean metalRecipes) {
    public static final MetalsConfig DEFAULT =
            new MetalsConfig(true, true, 40, 240, true, true, true);

    // Furnaces save their ticks as a short.
    private static final Codec<Integer> FURNACE_SECONDS = Codec.intRange(1, Short.MAX_VALUE / 20);

    public static final Codec<MetalsConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "pickaxe_gates",
                                                    Codec.BOOL,
                                                    DEFAULT.pickaxeGates)
                                            .forGetter(MetalsConfig::pickaxeGates),
                                    Settings.setting("heat_gates", Codec.BOOL, DEFAULT.heatGates)
                                            .forGetter(MetalsConfig::heatGates),
                                    Settings.setting(
                                                    "steel_melting_seconds",
                                                    FURNACE_SECONDS,
                                                    DEFAULT.steelSeconds)
                                            .forGetter(MetalsConfig::steelSeconds),
                                    Settings.setting(
                                                    "nether_fuel_seconds",
                                                    FURNACE_SECONDS,
                                                    DEFAULT.netherFuelSeconds)
                                            .forGetter(MetalsConfig::netherFuelSeconds),
                                    Settings.setting("anvil_gates", Codec.BOOL, DEFAULT.anvilGates)
                                            .forGetter(MetalsConfig::anvilGates),
                                    Settings.setting(
                                                    "anvil_needs_heat",
                                                    Codec.BOOL,
                                                    DEFAULT.anvilHeat)
                                            .forGetter(MetalsConfig::anvilHeat),
                                    Settings.setting(
                                                    "metal_recipes",
                                                    Codec.BOOL,
                                                    DEFAULT.metalRecipes)
                                            .forGetter(MetalsConfig::metalRecipes))
                            .apply(i, MetalsConfig::new));
}
