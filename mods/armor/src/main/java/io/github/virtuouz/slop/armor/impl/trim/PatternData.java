package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * What a trim pattern does: {@code data/<pack>/slop_armor/trim_pattern/<name>.json}. Either a rule,
 * or an effect in the format of all effects, without price and share.
 *
 * @param strength the effect's strength at each step
 */
public record PatternData(
        ResourceLocation pattern,
        Optional<TrimRule> rule,
        Optional<EffectData> effect,
        List<Double> strength) {
    private static final Codec<PatternData> FIELDS =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .fieldOf("pattern")
                                            .forGetter(PatternData::pattern),
                                    TrimRules.codec()
                                            .optionalFieldOf("rule")
                                            .forGetter(PatternData::rule),
                                    EffectData.CODEC
                                            .optionalFieldOf("effect")
                                            .forGetter(PatternData::effect),
                                    TrimRules.steps("strength", 0, 1_000_000)
                                            .optionalFieldOf("strength", List.of())
                                            .forGetter(PatternData::strength))
                            .apply(i, PatternData::new));

    public static final Codec<PatternData> CODEC =
            DataCodecs.strict(
                    FIELDS.validate(PatternData::check), "pattern", "rule", "effect", "strength");

    private static DataResult<PatternData> check(PatternData data) {
        if (data.rule.isPresent() == data.effect.isPresent()) {
            return DataResult.error(() -> "rule or effect: exactly one of them is needed");
        }
        if (data.effect.isPresent() == data.strength.isEmpty()) {
            return DataResult.error(() -> "strength: belongs to an effect, and only to one");
        }
        if (data.effect.isPresent() && !data.effect.get().free()) {
            return DataResult.error(() -> "effect: that of a trim has no price and no share");
        }
        return DataResult.success(data);
    }
}
