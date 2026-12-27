package io.github.virtuouz.slop.metals.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * {@code config/slop_metals.json}. The chain itself is data, see {@link Metal}.
 *
 * @param pickaxeGates whether each pickaxe opens the next material
 */
public record MetalsConfig(boolean pickaxeGates) {
    public static final MetalsConfig DEFAULT = new MetalsConfig(true);

    public static final Codec<MetalsConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "pickaxe_gates",
                                                    Codec.BOOL,
                                                    DEFAULT.pickaxeGates)
                                            .forGetter(MetalsConfig::pickaxeGates))
                            .apply(i, MetalsConfig::new));
}
