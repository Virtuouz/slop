package io.github.virtuouz.slop.events;

import static io.github.virtuouz.slop.core.api.config.Settings.setting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

record DirectorSettings(
        boolean enabled,
        Director.Pace pace,
        int groupRadius,
        int bossRadius,
        int protection,
        int maxRunning,
        ResourceLocation pressureFact,
        int step,
        int ceiling) {
    static final DirectorSettings DEFAULTS =
            new DirectorSettings(
                    false,
                    Director.Pace.DEFAULTS,
                    96,
                    128,
                    120,
                    2,
                    SlopEvents.id("bosses_defeated"),
                    10,
                    50);

    private static final Codec<Integer> WAIT =
            Codec.intRange(0, 86400)
                    .validate(n ->
                            n % Director.RETRY == 0
                                    ? DataResult.success(n)
                                    : DataResult.error(
                                            () -> "Expected whole five-second intervals"));

    private static final Codec<Director.Pace> PACE =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    setting(
                                                    "big_seconds",
                                                    Codec.intRange(1, 1200000),
                                                    Director.Pace.DEFAULTS.bigSeconds())
                                            .forGetter(Director.Pace::bigSeconds),
                                    setting(
                                                    "small_seconds",
                                                    Codec.intRange(1, 1200000),
                                                    Director.Pace.DEFAULTS.smallSeconds())
                                            .forGetter(Director.Pace::smallSeconds),
                                    setting(
                                                    "spread_percent",
                                                    Codec.intRange(0, 95),
                                                    Director.Pace.DEFAULTS.spreadPercent())
                                            .forGetter(Director.Pace::spreadPercent),
                                    setting(
                                                    "group_rest_seconds",
                                                    Codec.intRange(0, 1200000),
                                                    Director.Pace.DEFAULTS.groupRest())
                                            .forGetter(Director.Pace::groupRest),
                                    setting(
                                                    "big_wait_seconds",
                                                    WAIT,
                                                    Director.Pace.DEFAULTS.bigWait())
                                            .forGetter(Director.Pace::bigWait),
                                    setting(
                                                    "small_wait_seconds",
                                                    WAIT,
                                                    Director.Pace.DEFAULTS.smallWait())
                                            .forGetter(Director.Pace::smallWait))
                            .apply(i, Director.Pace::new));

    static final Codec<DirectorSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    setting("enabled", Codec.BOOL, DEFAULTS.enabled())
                                            .forGetter(DirectorSettings::enabled),
                                    setting("pace", PACE, DEFAULTS.pace())
                                            .forGetter(DirectorSettings::pace),
                                    setting(
                                                    "group_radius",
                                                    Codec.intRange(1, 512),
                                                    DEFAULTS.groupRadius())
                                            .forGetter(DirectorSettings::groupRadius),
                                    setting(
                                                    "boss_radius",
                                                    Codec.intRange(1, 512),
                                                    DEFAULTS.bossRadius())
                                            .forGetter(DirectorSettings::bossRadius),
                                    setting(
                                                    "protection_seconds",
                                                    Codec.intRange(1, 86400),
                                                    DEFAULTS.protection())
                                            .forGetter(DirectorSettings::protection),
                                    setting(
                                                    "max_running",
                                                    Codec.intRange(1, 64),
                                                    DEFAULTS.maxRunning())
                                            .forGetter(DirectorSettings::maxRunning),
                                    setting(
                                                    "pressure_fact",
                                                    ResourceLocation.CODEC,
                                                    DEFAULTS.pressureFact())
                                            .forGetter(DirectorSettings::pressureFact),
                                    setting("step_percent", Codec.intRange(0, 100), DEFAULTS.step())
                                            .forGetter(DirectorSettings::step),
                                    setting(
                                                    "ceiling_percent",
                                                    Codec.intRange(0, 200),
                                                    DEFAULTS.ceiling())
                                            .forGetter(DirectorSettings::ceiling))
                            .apply(i, DirectorSettings::new));

    int pressure(long count) {
        return (int) Math.min(ceiling, Math.min(count, ceiling) * step);
    }
}
