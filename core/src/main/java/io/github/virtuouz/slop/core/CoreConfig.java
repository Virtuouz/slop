package io.github.virtuouz.slop.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Settings for the core itself, and the pattern for every mod's config record.
 *
 * @param gates whether gates close anything
 * @param vanillaEffectPackets the most particle packets a tick for a player whose game lacks the
 *     core; warnings of attacks are sent even beyond it
 */
public record CoreConfig(boolean debugLogging, boolean gates, int vanillaEffectPackets) {
    public static final CoreConfig DEFAULT = new CoreConfig(false, true, 16);

    public CoreConfig(boolean debugLogging, boolean gates) {
        this(debugLogging, gates, DEFAULT.vanillaEffectPackets);
    }

    public static final Codec<CoreConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "debug_logging",
                                                    Codec.BOOL,
                                                    DEFAULT.debugLogging())
                                            .forGetter(CoreConfig::debugLogging),
                                    Settings.setting("gates", Codec.BOOL, DEFAULT.gates())
                                            .forGetter(CoreConfig::gates),
                                    Settings.setting(
                                                    "vanilla_effect_packets",
                                                    Codec.intRange(0, 512),
                                                    DEFAULT.vanillaEffectPackets())
                                            .forGetter(CoreConfig::vanillaEffectPackets))
                            .apply(i, CoreConfig::new));
}
