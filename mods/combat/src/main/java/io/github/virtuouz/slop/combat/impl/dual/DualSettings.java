package io.github.virtuouz.slop.combat.impl.dual;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;
import java.util.Map;

/**
 * The {@code dual} part of {@code config/slop_combat.json}.
 *
 * @param damageBonus a pair's damage over time, where its weapons' own is 1
 * @param blockReduction the part of a hit that a pair's block prevents
 * @param items by item ID or {@code #tag}: what {@link Overrides} reads
 * @param pairs styles of pairs, read by {@link Overrides} too. Both are kept as written, so that
 *     one mistake is skipped alone
 */
public record DualSettings(
        double damageBonus,
        double blockReduction,
        Map<String, Dynamic<?>> items,
        List<Dynamic<?>> pairs) {
    public static final DualSettings DEFAULT = new DualSettings(1.15, 0.4, Map.of(), List.of());

    public static final Codec<DualSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "damage_bonus",
                                                    number("damage_bonus", 0.1, 4),
                                                    DEFAULT.damageBonus())
                                            .forGetter(DualSettings::damageBonus),
                                    Settings.setting(
                                                    "block_reduction",
                                                    number("block_reduction", 0, 1),
                                                    DEFAULT.blockReduction())
                                            .forGetter(DualSettings::blockReduction),
                                    Settings.setting(
                                                    "items",
                                                    Codec.unboundedMap(
                                                            Codec.STRING, Codec.PASSTHROUGH),
                                                    Map.<String, Dynamic<?>>of())
                                            .forGetter(DualSettings::items),
                                    Settings.setting(
                                                    "pairs",
                                                    Codec.PASSTHROUGH.listOf(),
                                                    List.<Dynamic<?>>of())
                                            .forGetter(DualSettings::pairs))
                            .apply(i, DualSettings::new));

    private static Codec<Double> number(String name, double min, double max) {
        return Codec.DOUBLE.validate(value ->
                value >= min && value <= max
                        ? DataResult.success(value)
                        : DataResult.error(() ->
                                "dual."
                                        + name
                                        + ": must be from "
                                        + min
                                        + " to "
                                        + max
                                        + ", but is "
                                        + value));
    }
}
