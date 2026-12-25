package io.github.virtuouz.slop.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Settings for the core itself, and the pattern for every mod's config record.
 *
 * @param gates whether gates close anything
 * @param armorGems the most gems at work on everything a player wears, of all mods with gear; those
 *     on weapons have their own limit
 * @param vanillaEffectPackets the most particle packets a tick for a player whose game lacks the
 *     core; warnings of attacks are sent even beyond it
 */
public record CoreConfig(
        boolean debugLogging, boolean gates, int armorGems, int vanillaEffectPackets) {
    public static final CoreConfig DEFAULT = new CoreConfig(false, true, 2, 16);

    public CoreConfig(boolean debugLogging, boolean gates, int armorGems) {
        this(debugLogging, gates, armorGems, DEFAULT.vanillaEffectPackets);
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
                                    Settings.setting("armor_gems", Codec.intRange(0, 16), 2)
                                            .forGetter(CoreConfig::armorGems),
                                    Settings.setting(
                                                    "vanilla_effect_packets",
                                                    Codec.intRange(0, 512),
                                                    DEFAULT.vanillaEffectPackets())
                                            .forGetter(CoreConfig::vanillaEffectPackets))
                            .apply(i, CoreConfig::new));
}
