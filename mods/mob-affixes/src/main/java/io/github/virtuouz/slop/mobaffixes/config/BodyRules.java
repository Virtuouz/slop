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
 */
public record BodyRules(boolean enabled, double hoverHeight) {
    static final BodyRules DEFAULT = new BodyRules(true, 1.25);

    static final Codec<BodyRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(BodyRules::enabled),
                                    Settings.setting(
                                                    "hover_height",
                                                    Codec.doubleRange(0, 4),
                                                    DEFAULT.hoverHeight)
                                            .forGetter(BodyRules::hoverHeight))
                            .apply(i, BodyRules::new));
}
