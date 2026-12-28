package io.github.virtuouz.slop.fortune.impl;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.Set;

/**
 * {@code config/slop_fortune.json}. The odds themselves are data files, see {@link FortuneFiles}.
 *
 * @param version of the file, which {@link #UPGRADE} goes by
 * @param loot whether finds follow the players
 * @param mobs whether mobs do
 * @param weaponPercent how much of a player's score the weapon is; the rest is armor
 * @param emptySlot what a slot without gear counts
 * @param strongEnchantment points for an enchantment of the tag {@code slop_fortune:strong} at its
 *     highest level. 0 as usual: enchanting makes a player stronger, not the world
 * @param otherEnchantment the same for any other
 * @param mostEnchantment the most points of enchantments on one piece
 * @param fallMinutes played time until a score has fallen to what the player wears now
 * @param nearbyBlocks how close players are together outside of large places
 * @param farBlocks how far the nearest player may be for a mob or a chest that nobody opened
 */
public record FortuneConfig(
        int version,
        boolean loot,
        boolean mobs,
        double weaponPercent,
        double emptySlot,
        double strongEnchantment,
        double otherEnchantment,
        double mostEnchantment,
        double fallMinutes,
        double nearbyBlocks,
        double farBlocks) {
    /** Version 2: enchantments no longer count. Points that somebody set stay. */
    public static final ConfigFile.Upgrade UPGRADE =
            new ConfigFile.Upgrade(2, Set.of(), 0, FortuneConfig::forgetOldDefaults);

    public static final FortuneConfig DEFAULT =
            new FortuneConfig(UPGRADE.version(), true, true, 40, 40, 0, 0, 30, 20, 64, 512);

    public static final Codec<FortuneConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("config_version", Codec.INT, DEFAULT.version)
                                            .forGetter(FortuneConfig::version),
                                    Settings.setting("loot", Codec.BOOL, DEFAULT.loot)
                                            .forGetter(FortuneConfig::loot),
                                    Settings.setting("mobs", Codec.BOOL, DEFAULT.mobs)
                                            .forGetter(FortuneConfig::mobs),
                                    number("weapon_percent", 0, 100, DEFAULT.weaponPercent)
                                            .forGetter(FortuneConfig::weaponPercent),
                                    number("empty_slot", 0, 1000, DEFAULT.emptySlot)
                                            .forGetter(FortuneConfig::emptySlot),
                                    number("strong_enchantment", 0, 100, DEFAULT.strongEnchantment)
                                            .forGetter(FortuneConfig::strongEnchantment),
                                    number("other_enchantment", 0, 100, DEFAULT.otherEnchantment)
                                            .forGetter(FortuneConfig::otherEnchantment),
                                    number("most_enchantment", 0, 1000, DEFAULT.mostEnchantment)
                                            .forGetter(FortuneConfig::mostEnchantment),
                                    number("fall_minutes", 0, 10_000, DEFAULT.fallMinutes)
                                            .forGetter(FortuneConfig::fallMinutes),
                                    number("nearby_blocks", 0, 10_000, DEFAULT.nearbyBlocks)
                                            .forGetter(FortuneConfig::nearbyBlocks),
                                    number("far_blocks", 0, 100_000, DEFAULT.farBlocks)
                                            .forGetter(FortuneConfig::farBlocks))
                            .apply(i, FortuneConfig::new));

    /** Drops a setting that still has its old default, so that it takes the new one. */
    private static void forgetOldDefaults(JsonObject file) {
        forget(file, "strong_enchantment", 20);
        forget(file, "other_enchantment", 2.5);
    }

    private static void forget(JsonObject file, String name, double old) {
        if (file.get(name) instanceof JsonPrimitive value
                && value.isNumber()
                && value.getAsDouble() == old) {
            file.remove(name);
        }
    }

    private static MapCodec<Double> number(String name, double least, double most, double usual) {
        return Settings.setting(name, Codec.doubleRange(least, most), usual);
    }
}
