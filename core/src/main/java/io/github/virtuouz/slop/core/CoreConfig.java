package io.github.virtuouz.slop.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Settings for the core itself, and the pattern for every mod's config record.
 *
 * @param armorGems the most gems at work on everything a player wears, of all mods with gear; those
 *     on weapons have their own limit
 */
public record CoreConfig(boolean debugLogging, int armorGems) {
    public static final CoreConfig DEFAULT = new CoreConfig(false, 2);

    public static final Codec<CoreConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "debug_logging",
                                                    Codec.BOOL,
                                                    DEFAULT.debugLogging())
                                            .forGetter(CoreConfig::debugLogging),
                                    Settings.setting("armor_gems", Codec.intRange(0, 16), 2)
                                            .forGetter(CoreConfig::armorGems))
                            .apply(i, CoreConfig::new));
}
