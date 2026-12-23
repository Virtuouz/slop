package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * @param particles sparkles in the tier's color around Iron mobs and above
 * @param trophies a named item for killing a miniboss that has a title
 */
public record CosmeticSettings(boolean particles, boolean trophies) {
    static final CosmeticSettings DEFAULT = new CosmeticSettings(true, true);

    static final Codec<CosmeticSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("particles", Codec.BOOL, DEFAULT.particles)
                                            .forGetter(CosmeticSettings::particles),
                                    Settings.setting("trophies", Codec.BOOL, DEFAULT.trophies)
                                            .forGetter(CosmeticSettings::trophies))
                            .apply(i, CosmeticSettings::new));
}
