package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.api.gear.GearChances;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * The settings for vanilla's and other mods' melee weapons, under {@code other_weapons}.
 *
 * @param enabled off, nothing new is rolled; what has a roll keeps it
 * @param craftedMaxRarity the best a crafted weapon rolls, {@code uncommon} or {@code rare}
 * @param effectPower how much of their strength effects have on these weapons
 * @param excluded item IDs and mod IDs that never roll
 * @param kinds the weapon type of an item ID or mod ID, where the guess is wrong
 */
public record OtherWeapons(
        boolean enabled,
        double chestChance,
        double fishingChance,
        double tradeChance,
        double mobChance,
        double bossChance,
        double craftedChance,
        String craftedMaxRarity,
        double effectPower,
        List<String> excluded,
        Map<String, ResourceLocation> kinds) {
    private static final double CHANCE = 0.25;
    private static final double MOB_CHANCE = 0.1;
    private static final double EFFECT_POWER = 0.5;

    public static final OtherWeapons DEFAULT =
            new OtherWeapons(
                    true,
                    CHANCE,
                    CHANCE,
                    CHANCE,
                    MOB_CHANCE,
                    1,
                    CHANCE,
                    "rare",
                    EFFECT_POWER,
                    List.of(),
                    Map.of());

    static final Codec<OtherWeapons> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, true)
                                            .forGetter(OtherWeapons::enabled),
                                    chance("chest_chance", CHANCE)
                                            .forGetter(OtherWeapons::chestChance),
                                    chance("fishing_chance", CHANCE)
                                            .forGetter(OtherWeapons::fishingChance),
                                    chance("trade_chance", CHANCE)
                                            .forGetter(OtherWeapons::tradeChance),
                                    chance("mob_chance", MOB_CHANCE)
                                            .forGetter(OtherWeapons::mobChance),
                                    chance("boss_chance", 1).forGetter(OtherWeapons::bossChance),
                                    chance("crafted_chance", CHANCE)
                                            .forGetter(OtherWeapons::craftedChance),
                                    Settings.setting(
                                                    "crafted_max_rarity",
                                                    Codec.STRING.validate(text ->
                                                            text.equals("uncommon")
                                                                            || text.equals("rare")
                                                                    ? DataResult.success(text)
                                                                    : DataResult.error(() ->
                                                                            "crafted_max_rarity:"
                                                                                    + " must be"
                                                                                    + " uncommon"
                                                                                    + " or rare,"
                                                                                    + " but is "
                                                                                    + text)),
                                                    "rare")
                                            .forGetter(OtherWeapons::craftedMaxRarity),
                                    Settings.setting(
                                                    "effect_power",
                                                    Codec.doubleRange(0, 4),
                                                    EFFECT_POWER)
                                            .forGetter(OtherWeapons::effectPower),
                                    Settings.setting(
                                                    "excluded",
                                                    Codec.STRING.listOf(),
                                                    List.<String>of())
                                            .forGetter(OtherWeapons::excluded),
                                    Settings.setting(
                                                    "kinds",
                                                    Codec.unboundedMap(
                                                            Codec.STRING, ResourceLocation.CODEC),
                                                    Map.<String, ResourceLocation>of())
                                            .forGetter(OtherWeapons::kinds))
                            .apply(i, OtherWeapons::new));

    private static MapCodec<Double> chance(String name, double usual) {
        return Settings.setting(name, Codec.doubleRange(0, 1), usual);
    }

    GearChances chances() {
        return new GearChances(
                chestChance,
                fishingChance,
                tradeChance,
                mobChance,
                bossChance,
                craftedChance,
                craftedMaxRarity);
    }
}
