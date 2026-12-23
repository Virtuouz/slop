package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/** Leather to Diamond. Chances are percentages. */
public record TierSettings(
        double chance, int keywords, double health, double damage, double bonusXp) {

    static Codec<TierSettings> codec(TierSettings defaults) {
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting("chance_percent", Numbers.PERCENT, defaults.chance)
                                        .forGetter(TierSettings::chance),
                                Settings.setting(
                                                "keywords",
                                                Codec.intRange(0, 10),
                                                defaults.keywords)
                                        .forGetter(TierSettings::keywords),
                                Settings.setting(
                                                "health_multiplier",
                                                Numbers.POSITIVE,
                                                defaults.health)
                                        .forGetter(TierSettings::health),
                                Settings.setting(
                                                "damage_multiplier",
                                                Numbers.NOT_NEGATIVE,
                                                defaults.damage)
                                        .forGetter(TierSettings::damage),
                                Settings.setting(
                                                "xp_multiplier",
                                                Numbers.NOT_NEGATIVE,
                                                defaults.bonusXp)
                                        .forGetter(TierSettings::bonusXp))
                        .apply(i, TierSettings::new));
    }
}
