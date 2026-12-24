package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.score.ScoreSettings;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code config/slop_weapons.json}.
 *
 * @param gemsPerWeapon the most gems one weapon has at work
 * @param activeGems the most gems at work for one player, both hands together
 * @param gemChests loot tables that may hold a gem
 */
public record WeaponConfig(
        double powerScale,
        double maxShare,
        int gemsPerWeapon,
        int activeGems,
        List<ResourceLocation> gemChests) {
    private static final List<ResourceLocation> CHESTS =
            List.of(
                    ResourceLocation.withDefaultNamespace("chests/ancient_city"),
                    ResourceLocation.withDefaultNamespace("chests/bastion_treasure"),
                    ResourceLocation.withDefaultNamespace("chests/end_city_treasure"),
                    ResourceLocation.withDefaultNamespace("chests/stronghold_library"));

    public static final WeaponConfig DEFAULT =
            new WeaponConfig(ScoreSettings.DEFAULT.powerScale(), ScoreSettings.DEFAULT.maxShare());

    /** The score settings, with the usual gem settings. */
    public WeaponConfig(double powerScale, double maxShare) {
        this(powerScale, maxShare, 2, 2, CHESTS);
    }

    public static final Codec<WeaponConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "power_scale",
                                                    number("power_scale", 0.01, 100),
                                                    DEFAULT.powerScale())
                                            .forGetter(WeaponConfig::powerScale),
                                    Settings.setting(
                                                    "max_share",
                                                    number("max_share", 0, 0.9),
                                                    DEFAULT.maxShare())
                                            .forGetter(WeaponConfig::maxShare),
                                    Settings.setting(
                                                    "gems_per_weapon",
                                                    Codec.intRange(0, 4),
                                                    DEFAULT.gemsPerWeapon())
                                            .forGetter(WeaponConfig::gemsPerWeapon),
                                    Settings.setting(
                                                    "active_gems",
                                                    Codec.intRange(0, 16),
                                                    DEFAULT.activeGems())
                                            .forGetter(WeaponConfig::activeGems),
                                    Settings.setting(
                                                    "gem_chests",
                                                    ResourceLocation.CODEC.listOf(),
                                                    DEFAULT.gemChests())
                                            .forGetter(WeaponConfig::gemChests))
                            .apply(i, WeaponConfig::new));

    private static ConfigFile<WeaponConfig> file;

    public static ConfigFile<WeaponConfig> file() {
        return file;
    }

    static void register() {
        file = ConfigFile.register(SlopWeapons.MOD_ID, CODEC, DEFAULT);
    }

    private static Codec<Double> number(String name, double min, double max) {
        return Codec.DOUBLE.validate(value ->
                value >= min && value <= max
                        ? DataResult.success(value)
                        : DataResult.error(() ->
                                name
                                        + ": must be from "
                                        + min
                                        + " to "
                                        + max
                                        + ", but is "
                                        + value));
    }
}
