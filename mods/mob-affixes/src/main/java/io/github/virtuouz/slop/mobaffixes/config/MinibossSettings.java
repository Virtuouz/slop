package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;

/**
 * Netherite and Nether Star. Health, damage, armor and toughness are fixed values.
 *
 * @param keywordWeights how often it gets 0, 1, 2 and so on normal keywords
 * @param otherDamage multiplies arrows, magic and blasts, which have no fixed value
 * @param staggerBar what fills its stagger bar, for one player: Slop Combat makes it larger for a
 *     group
 * @param combatHealth percent more that each health point counts for while Slop Combat is
 *     installed, which makes a player's swings stronger. It lowers the damage it takes from them,
 *     as health can't pass 1024.
 */
public record MinibossSettings(
        double chance,
        List<Double> keywordWeights,
        double health,
        double damage,
        double armor,
        double toughness,
        double otherDamage,
        double bonusXp,
        double staggerBar,
        double combatHealth) {

    private static final Codec<List<Double>> WEIGHTS =
            Numbers.NOT_NEGATIVE
                    .listOf(1, 10)
                    .validate(list ->
                            list.stream().mapToDouble(d -> d).sum() > 0
                                    ? DataResult.success(list)
                                    : DataResult.error(
                                            () -> "At least one weight must be above 0"));

    static Codec<MinibossSettings> codec(MinibossSettings defaults) {
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting("chance_percent", Numbers.PERCENT, defaults.chance)
                                        .forGetter(MinibossSettings::chance),
                                Settings.setting(
                                                "normal_keyword_count_weights",
                                                WEIGHTS,
                                                defaults.keywordWeights)
                                        .forGetter(MinibossSettings::keywordWeights),
                                Settings.setting(
                                                "health",
                                                Codec.doubleRange(1, 1024),
                                                defaults.health)
                                        .forGetter(MinibossSettings::health),
                                Settings.setting(
                                                "melee_damage",
                                                Codec.doubleRange(0, 2048),
                                                defaults.damage)
                                        .forGetter(MinibossSettings::damage),
                                Settings.setting("armor", Codec.doubleRange(0, 30), defaults.armor)
                                        .forGetter(MinibossSettings::armor),
                                Settings.setting(
                                                "toughness",
                                                Codec.doubleRange(0, 20),
                                                defaults.toughness)
                                        .forGetter(MinibossSettings::toughness),
                                Settings.setting(
                                                "other_damage_multiplier",
                                                Numbers.NOT_NEGATIVE,
                                                defaults.otherDamage)
                                        .forGetter(MinibossSettings::otherDamage),
                                Settings.setting(
                                                "xp_multiplier",
                                                Numbers.NOT_NEGATIVE,
                                                defaults.bonusXp)
                                        .forGetter(MinibossSettings::bonusXp),
                                Settings.setting(
                                                "stagger_bar",
                                                Codec.doubleRange(1, 100_000),
                                                defaults.staggerBar)
                                        .forGetter(MinibossSettings::staggerBar),
                                Settings.setting(
                                                "combat_health_percent",
                                                Numbers.NOT_NEGATIVE,
                                                defaults.combatHealth)
                                        .forGetter(MinibossSettings::combatHealth))
                        .apply(i, MinibossSettings::new));
    }
}
