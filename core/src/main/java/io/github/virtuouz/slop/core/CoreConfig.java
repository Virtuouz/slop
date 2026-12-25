package io.github.virtuouz.slop.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Settings for the core itself, and the pattern for every mod's config record.
 *
 * @param gates whether gates close anything
 */
public record CoreConfig(boolean debugLogging, boolean gates) {
    public static final CoreConfig DEFAULT = new CoreConfig(false, true);

    public static final Codec<CoreConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "debug_logging",
                                                    Codec.BOOL,
                                                    DEFAULT.debugLogging())
                                            .forGetter(CoreConfig::debugLogging),
                                    Settings.setting("gates", Codec.BOOL, DEFAULT.gates())
                                            .forGetter(CoreConfig::gates))
                            .apply(i, CoreConfig::new));
}
