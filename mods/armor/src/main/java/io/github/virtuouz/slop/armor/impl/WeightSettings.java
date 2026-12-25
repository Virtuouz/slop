package io.github.virtuouz.slop.armor.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * The {@code weight} part of {@code config/slop_armor.json}. Medium has no numbers: it is what the
 * others are measured by.
 *
 * @param enabled off, all armor is medium and the tooltip says nothing about it
 * @param pieces how many more light than heavy pieces make light armor, and the other way round
 */
public record WeightSettings(boolean enabled, int pieces, ArmorWeight light, ArmorWeight heavy) {
    public static final WeightSettings DEFAULT =
            new WeightSettings(
                    true,
                    3,
                    new ArmorWeight(0.8, 0.7, 1, 1, 0.9, 0),
                    new ArmorWeight(1.3, 1, 0.75, 0.8, 1, 0.3));

    static final Codec<WeightSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(WeightSettings::enabled),
                                    Settings.setting("pieces", Codec.intRange(1, 4), DEFAULT.pieces)
                                            .forGetter(WeightSettings::pieces),
                                    Settings.setting("light", weight(DEFAULT.light), DEFAULT.light)
                                            .forGetter(WeightSettings::light),
                                    Settings.setting("heavy", weight(DEFAULT.heavy), DEFAULT.heavy)
                                            .forGetter(WeightSettings::heavy))
                            .apply(i, WeightSettings::new));

    private static Codec<ArmorWeight> weight(ArmorWeight otherwise) {
        Codec<Double> factor = Codec.doubleRange(0, 10);
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting("roll_cost", factor, otherwise.rollCost())
                                        .forGetter(ArmorWeight::rollCost),
                                Settings.setting("stamina_delay", factor, otherwise.staminaDelay())
                                        .forGetter(ArmorWeight::staminaDelay),
                                Settings.setting("block_leak", factor, otherwise.blockLeak())
                                        .forGetter(ArmorWeight::blockLeak),
                                Settings.setting("block_cost", factor, otherwise.blockCost())
                                        .forGetter(ArmorWeight::blockCost),
                                Settings.setting("armor", factor, otherwise.armor())
                                        .forGetter(ArmorWeight::armor),
                                Settings.setting(
                                                "knockback_resistance",
                                                Codec.doubleRange(-1, 1),
                                                otherwise.knockbackResistance())
                                        .forGetter(ArmorWeight::knockbackResistance))
                        .apply(i, ArmorWeight::new));
    }
}
