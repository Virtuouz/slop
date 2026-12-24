package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Where minibosses may spawn, and who hears about it. Distances are in blocks.
 *
 * @param spacing no other miniboss may be this close
 * @param areaCooldown minutes before another may spawn within that distance of the last one
 */
public record MinibossRules(
        double worldSpawnDistance,
        double spacing,
        double areaCooldown,
        boolean announce,
        double announceRange,
        double bossBarRange,
        GroupRules group) {

    static final MinibossRules DEFAULT =
            new MinibossRules(200, 128, 10, true, 48, 32, GroupRules.DEFAULT);

    static final Codec<MinibossRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "world_spawn_distance",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.worldSpawnDistance)
                                            .forGetter(MinibossRules::worldSpawnDistance),
                                    Settings.setting(
                                                    "spacing",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.spacing)
                                            .forGetter(MinibossRules::spacing),
                                    Settings.setting(
                                                    "area_cooldown_minutes",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.areaCooldown)
                                            .forGetter(MinibossRules::areaCooldown),
                                    Settings.setting("announce", Codec.BOOL, DEFAULT.announce)
                                            .forGetter(MinibossRules::announce),
                                    Settings.setting(
                                                    "announce_range",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.announceRange)
                                            .forGetter(MinibossRules::announceRange),
                                    Settings.setting(
                                                    "boss_bar_range",
                                                    Numbers.NOT_NEGATIVE,
                                                    DEFAULT.bossBarRange)
                                            .forGetter(MinibossRules::bossBarRange),
                                    Settings.setting("group", GroupRules.CODEC, DEFAULT.group)
                                            .forGetter(MinibossRules::group))
                            .apply(i, MinibossRules::new));
}
