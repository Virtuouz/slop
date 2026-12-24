package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * Leather to Diamond. Chances are percentages.
 *
 * @param abilitySlots how many abilities it has on top of its keywords
 * @param otherDamage multiplies arrows, magic and blasts, while {@code damage} is for melee hits
 */
public record TierSettings(
        double chance,
        int keywords,
        int abilitySlots,
        double health,
        double damage,
        double otherDamage,
        double bonusXp) {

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
                                                "ability_slots",
                                                Codec.intRange(0, 10),
                                                defaults.abilitySlots)
                                        .forGetter(TierSettings::abilitySlots),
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
                                                "other_damage_multiplier",
                                                Numbers.NOT_NEGATIVE,
                                                defaults.otherDamage)
                                        .forGetter(TierSettings::otherDamage),
                                Settings.setting(
                                                "xp_multiplier",
                                                Numbers.NOT_NEGATIVE,
                                                defaults.bonusXp)
                                        .forGetter(TierSettings::bonusXp))
                        .apply(i, TierSettings::new));
    }
}
