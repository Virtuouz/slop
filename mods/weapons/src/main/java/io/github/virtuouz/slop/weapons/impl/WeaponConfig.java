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
 * @param rerollMaterials how many items a re-roll takes
 * @param rerollLevels how many levels a re-roll takes
 * @param foundEnchantLevels found weapons are enchanted as at an enchanting table of this level; 0,
 *     the default, leaves them plain
 * @param mixedMaterials how often a found weapon's handle is of another material than its blade
 */
public record WeaponConfig(
        double powerScale,
        double maxShare,
        int gemsPerWeapon,
        int activeGems,
        List<ResourceLocation> gemChests,
        int rerollMaterials,
        int rerollLevels,
        OtherWeapons otherWeapons,
        int foundEnchantLevels,
        double mixedMaterials) {
    private static final int GEMS_PER_WEAPON = 2;
    private static final int ACTIVE_GEMS = 2;
    private static final List<ResourceLocation> CHESTS =
            List.of(
                    ResourceLocation.withDefaultNamespace("chests/ancient_city"),
                    ResourceLocation.withDefaultNamespace("chests/bastion_treasure"),
                    ResourceLocation.withDefaultNamespace("chests/end_city_treasure"),
                    ResourceLocation.withDefaultNamespace("chests/stronghold_library"));
    private static final int REROLL_MATERIALS = 8;
    private static final int REROLL_LEVELS = 10;
    private static final double MIXED = 0.1;

    public static final WeaponConfig DEFAULT =
            new WeaponConfig(ScoreSettings.DEFAULT.powerScale(), ScoreSettings.DEFAULT.maxShare());

    /** The score settings, with the usual gem settings and price for a re-roll. */
    public WeaponConfig(double powerScale, double maxShare) {
        this(
                powerScale,
                maxShare,
                GEMS_PER_WEAPON,
                ACTIVE_GEMS,
                CHESTS,
                REROLL_MATERIALS,
                REROLL_LEVELS,
                OtherWeapons.DEFAULT,
                0,
                MIXED);
    }

    /** With the usual settings for other weapons. */
    public WeaponConfig(
            double powerScale,
            double maxShare,
            int gemsPerWeapon,
            int activeGems,
            List<ResourceLocation> gemChests,
            int rerollMaterials,
            int rerollLevels) {
        this(
                powerScale,
                maxShare,
                gemsPerWeapon,
                activeGems,
                gemChests,
                rerollMaterials,
                rerollLevels,
                OtherWeapons.DEFAULT,
                0,
                MIXED);
    }

    /** With the usual gem settings. */
    public WeaponConfig(double powerScale, double maxShare, int rerollMaterials, int rerollLevels) {
        this(
                powerScale,
                maxShare,
                GEMS_PER_WEAPON,
                ACTIVE_GEMS,
                CHESTS,
                rerollMaterials,
                rerollLevels,
                OtherWeapons.DEFAULT,
                0,
                MIXED);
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
                                            .forGetter(WeaponConfig::gemChests),
                                    Settings.setting(
                                                    "reroll_materials",
                                                    Codec.intRange(1, 64),
                                                    REROLL_MATERIALS)
                                            .forGetter(WeaponConfig::rerollMaterials),
                                    // Above 38 the anvil's screen would say "Too Expensive".
                                    Settings.setting(
                                                    "reroll_levels",
                                                    Codec.intRange(0, 38),
                                                    REROLL_LEVELS)
                                            .forGetter(WeaponConfig::rerollLevels),
                                    Settings.setting(
                                                    "other_weapons",
                                                    OtherWeapons.CODEC,
                                                    OtherWeapons.DEFAULT)
                                            .forGetter(WeaponConfig::otherWeapons),
                                    Settings.setting(
                                                    "found_enchant_levels",
                                                    Codec.intRange(0, 50),
                                                    0)
                                            .forGetter(WeaponConfig::foundEnchantLevels),
                                    Settings.setting(
                                                    "mixed_materials",
                                                    number("mixed_materials", 0, 1),
                                                    MIXED)
                                            .forGetter(WeaponConfig::mixedMaterials))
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
