package io.github.virtuouz.slop.core.api.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * How often an item rolls, by where it comes from, for a mod's config.
 *
 * @param craftedMaxRarity the best a crafted one rolls, {@code uncommon} or {@code rare}
 */
public record GearChances(
        double chest,
        double fishing,
        double trade,
        double mob,
        double boss,
        double crafted,
        String craftedMaxRarity) {
    public static final GearChances DEFAULT =
            new GearChances(0.25, 0.25, 0.25, 0.1, 1, 0.25, "rare");

    /** The fields next to a config's others. */
    public static final MapCodec<GearChances> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    chance("chest_chance", DEFAULT.chest)
                                            .forGetter(GearChances::chest),
                                    chance("fishing_chance", DEFAULT.fishing)
                                            .forGetter(GearChances::fishing),
                                    chance("trade_chance", DEFAULT.trade)
                                            .forGetter(GearChances::trade),
                                    chance("mob_chance", DEFAULT.mob).forGetter(GearChances::mob),
                                    chance("boss_chance", DEFAULT.boss)
                                            .forGetter(GearChances::boss),
                                    chance("crafted_chance", DEFAULT.crafted)
                                            .forGetter(GearChances::crafted),
                                    Settings.setting(
                                                    "crafted_max_rarity",
                                                    Codec.STRING.validate(GearChances::limit),
                                                    DEFAULT.craftedMaxRarity)
                                            .forGetter(GearChances::craftedMaxRarity))
                            .apply(i, GearChances::new));

    public double of(GearSource source) {
        return switch (source) {
            case CHEST -> chest;
            case FISHING -> fishing;
            case TRADE -> trade;
            case MOB, STRONG_MOB -> mob;
            case BOSS -> boss;
            case CRAFTED -> crafted;
        };
    }

    private static MapCodec<Double> chance(String name, double usual) {
        return Settings.setting(name, Codec.doubleRange(0, 1), usual);
    }

    private static DataResult<String> limit(String text) {
        return text.equals("uncommon") || text.equals("rare")
                ? DataResult.success(text)
                : DataResult.error(
                        () -> "crafted_max_rarity: must be uncommon or rare, but is " + text);
    }
}
