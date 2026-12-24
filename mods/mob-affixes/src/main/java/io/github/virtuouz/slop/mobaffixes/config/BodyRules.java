package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * The shapes and movement of the Nether Star bosses that don't fit one standing box. All distances
 * are in blocks.
 *
 * @param enabled off, they are a single box that walks, as below this tier
 * @param hoverHeight how far the Sleeping God floats over the ground
 * @param stiltBodyHeight how high the Thousandfold Maw's body hangs, out of a sword's reach from
 *     4.7
 * @param stiltLoweredHeight how high it is while she strikes and in her weak state
 * @param stiltLegSpread how far from her middle her feet are
 * @param centipedeLength how long the Grave of Nations is from the middle of its head to its tail
 * @param groundSink how deep the Ossuary Leviathan is drawn in the ground
 */
public record BodyRules(
        boolean enabled,
        double hoverHeight,
        double stiltBodyHeight,
        double stiltLoweredHeight,
        double stiltLegSpread,
        double centipedeLength,
        double groundSink) {
    static final BodyRules DEFAULT = new BodyRules(true, 1.25, 5, 1, 4.5, 12, 1.5);

    static final Codec<BodyRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(BodyRules::enabled),
                                    Settings.setting(
                                                    "hover_height",
                                                    Codec.doubleRange(0, 4),
                                                    DEFAULT.hoverHeight)
                                            .forGetter(BodyRules::hoverHeight),
                                    Settings.setting(
                                                    "stilt_body_height",
                                                    Codec.doubleRange(0, 12),
                                                    DEFAULT.stiltBodyHeight)
                                            .forGetter(BodyRules::stiltBodyHeight),
                                    Settings.setting(
                                                    "stilt_lowered_height",
                                                    Codec.doubleRange(0, 12),
                                                    DEFAULT.stiltLoweredHeight)
                                            .forGetter(BodyRules::stiltLoweredHeight),
                                    Settings.setting(
                                                    "stilt_leg_spread",
                                                    Codec.doubleRange(1, 8),
                                                    DEFAULT.stiltLegSpread)
                                            .forGetter(BodyRules::stiltLegSpread),
                                    Settings.setting(
                                                    "centipede_length",
                                                    Codec.doubleRange(6, 24),
                                                    DEFAULT.centipedeLength)
                                            .forGetter(BodyRules::centipedeLength),
                                    Settings.setting(
                                                    "ground_sink",
                                                    Codec.doubleRange(0, 4),
                                                    DEFAULT.groundSink)
                                            .forGetter(BodyRules::groundSink))
                            .apply(i, BodyRules::new));
}
