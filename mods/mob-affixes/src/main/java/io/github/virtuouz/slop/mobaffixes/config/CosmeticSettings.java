package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * @param particles sparkles in the tier's color around Iron mobs and above
 * @param trophies a named item for killing a miniboss that has a title
 * @param formNames Leather to Diamond mobs that have a boss variant are called by their form
 */
public record CosmeticSettings(boolean particles, boolean trophies, boolean formNames) {
    static final CosmeticSettings DEFAULT = new CosmeticSettings(true, true, true);

    static final Codec<CosmeticSettings> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("particles", Codec.BOOL, DEFAULT.particles)
                                            .forGetter(CosmeticSettings::particles),
                                    Settings.setting("trophies", Codec.BOOL, DEFAULT.trophies)
                                            .forGetter(CosmeticSettings::trophies),
                                    Settings.setting("form_names", Codec.BOOL, DEFAULT.formNames)
                                            .forGetter(CosmeticSettings::formNames))
                            .apply(i, CosmeticSettings::new));
}
