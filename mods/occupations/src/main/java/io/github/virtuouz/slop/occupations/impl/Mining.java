package io.github.virtuouz.slop.occupations.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/** Server limits for every occupation that digs, including those from packs. */
public record Mining(boolean enabled, int blocksPerFight, int breakTicks, int pauseTicks) {
    public static final Mining DEFAULT = new Mining(true, 0, 36, 16);

    static final Codec<Mining> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(Mining::enabled),
                                    Settings.setting(
                                                    "blocks_per_fight",
                                                    Codec.intRange(0, 256),
                                                    DEFAULT.blocksPerFight)
                                            .forGetter(Mining::blocksPerFight),
                                    Settings.setting(
                                                    "break_ticks",
                                                    Codec.intRange(20, 1200),
                                                    DEFAULT.breakTicks)
                                            .forGetter(Mining::breakTicks),
                                    Settings.setting(
                                                    "pause_ticks",
                                                    Codec.intRange(5, 1200),
                                                    DEFAULT.pauseTicks)
                                            .forGetter(Mining::pauseTicks))
                            .apply(i, Mining::new));
}
