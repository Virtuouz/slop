package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Optional;

/**
 * What a material gives and takes. For a whole family it is {@code
 * data/<namespace>/slop_weapons/material_family/<name>.json}, and a material's own {@code trade}
 * replaces single numbers of it. What nobody names changes nothing.
 *
 * @param withoutCombat what it gives instead of all about blocks and {@code armor} while Slop
 *     Combat isn't there
 * @param onlyWithSpells whether all of it waits until there are lesser spells
 */
public record TradeData(
        Optional<Double> damage,
        Optional<Double> durability,
        Optional<Double> blockLeak,
        Optional<Double> blockCost,
        Optional<Double> armor,
        Optional<WithoutCombat> withoutCombat,
        Optional<Double> spellChance,
        Optional<Boolean> onlyWithSpells) {
    public record WithoutCombat(double armor, double knockbackResistance) {
        static final Codec<WithoutCombat> CODEC =
                DataCodecs.strict(
                        RecordCodecBuilder.create(i ->
                                i.group(
                                                DataCodecs.number("armor", 0, MOST_ARMOR)
                                                        .optionalFieldOf("armor", 0.0)
                                                        .forGetter(WithoutCombat::armor),
                                                DataCodecs.number("knockback_resistance", 0, 1)
                                                        .optionalFieldOf(
                                                                "knockback_resistance", 0.0)
                                                        .forGetter(
                                                                WithoutCombat::knockbackResistance))
                                        .apply(i, WithoutCombat::new)),
                        "armor",
                        "knockback_resistance");
    }

    public static final TradeData NONE =
            new TradeData(
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty());

    /** As much as a netherite chestplate: no weapon is a second suit of armor. */
    private static final double MOST_ARMOR = 8;

    static final Codec<TradeData> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            number("damage", 0.1, 2).forGetter(TradeData::damage),
                                            number("durability", 0.1, 10)
                                                    .forGetter(TradeData::durability),
                                            number("block_leak", 0, 2)
                                                    .forGetter(TradeData::blockLeak),
                                            number("block_cost", 0, 2)
                                                    .forGetter(TradeData::blockCost),
                                            number("armor", 0, MOST_ARMOR)
                                                    .forGetter(TradeData::armor),
                                            WithoutCombat.CODEC
                                                    .optionalFieldOf("without_combat")
                                                    .forGetter(TradeData::withoutCombat),
                                            number("spell_chance", 0, 1)
                                                    .forGetter(TradeData::spellChance),
                                            Codec.BOOL
                                                    .optionalFieldOf("only_with_spells")
                                                    .forGetter(TradeData::onlyWithSpells))
                                    .apply(i, TradeData::new)),
                    "damage",
                    "durability",
                    "block_leak",
                    "block_cost",
                    "armor",
                    "without_combat",
                    "spell_chance",
                    "only_with_spells");

    private static MapCodec<Optional<Double>> number(String name, double min, double max) {
        return DataCodecs.number(name, min, max).optionalFieldOf(name);
    }

    /** These numbers, and the family's where there are none. */
    public TradeData or(TradeData family) {
        return new TradeData(
                damage.or(family::damage),
                durability.or(family::durability),
                blockLeak.or(family::blockLeak),
                blockCost.or(family::blockCost),
                armor.or(family::armor),
                withoutCombat.or(family::withoutCombat),
                spellChance.or(family::spellChance),
                onlyWithSpells.or(family::onlyWithSpells));
    }

    /**
     * What acts now.
     *
     * @param engine whether Slop Combat is there
     * @param spells whether there are lesser spells
     */
    public Trade trade(boolean engine, boolean spells) {
        if (onlyWithSpells.orElse(false) && !spells) {
            return Trade.NONE;
        }
        return new Trade(
                damage.orElse(1.0),
                durability.orElse(1.0),
                engine ? blockLeak.orElse(1.0) : 1,
                engine ? blockCost.orElse(1.0) : 1,
                engine ? armor.orElse(0.0) : withoutCombat.map(WithoutCombat::armor).orElse(0.0),
                engine ? 0 : withoutCombat.map(WithoutCombat::knockbackResistance).orElse(0.0),
                spells ? spellChance.orElse(0.0) : 0);
    }
}
