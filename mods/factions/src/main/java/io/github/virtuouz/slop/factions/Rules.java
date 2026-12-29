package io.github.virtuouz.slop.factions;

import static io.github.virtuouz.slop.core.api.config.Settings.setting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Server settings. Search and player distances are in blocks. */
public record Rules(
        boolean enabled,
        int searchTicks,
        int range,
        int playerRange,
        int fleePercent,
        boolean allowInVillages,
        int damageSeconds,
        int playerDamagePercent) {
    public static final Rules DEFAULT = new Rules(false, 20, 16, 48, 25, false, 10, 25);

    public static final Codec<Rules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(Rules::enabled),
                                    setting(
                                                    "search_ticks",
                                                    Codec.intRange(5, 100),
                                                    DEFAULT.searchTicks)
                                            .forGetter(Rules::searchTicks),
                                    setting("range", Codec.intRange(2, 32), DEFAULT.range)
                                            .forGetter(Rules::range),
                                    setting(
                                                    "player_range",
                                                    Codec.intRange(8, 96),
                                                    DEFAULT.playerRange)
                                            .forGetter(Rules::playerRange),
                                    setting(
                                                    "flee_percent",
                                                    Codec.intRange(0, 100),
                                                    DEFAULT.fleePercent)
                                            .forGetter(Rules::fleePercent),
                                    setting(
                                                    "allow_in_villages",
                                                    Codec.BOOL,
                                                    DEFAULT.allowInVillages)
                                            .forGetter(Rules::allowInVillages),
                                    setting(
                                                    "damage_seconds",
                                                    Codec.intRange(1, 60),
                                                    DEFAULT.damageSeconds)
                                            .forGetter(Rules::damageSeconds),
                                    setting(
                                                    "player_damage_percent",
                                                    Codec.intRange(1, 100),
                                                    DEFAULT.playerDamagePercent)
                                            .forGetter(Rules::playerDamagePercent))
                            .apply(i, Rules::new));
}
