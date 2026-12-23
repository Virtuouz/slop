package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * @param enabled turns new rolls on or off. Mobs that already have keywords keep them.
 * @param specificKeywordChance how often a slot uses the mob's own list, from 0 to 1
 */
public record AffixConfig(
        boolean enabled,
        double specificKeywordChance,
        List<ResourceLocation> excludedEntities,
        List<String> excludedMods,
        Tiers tiers,
        Map<String, KeywordSettings> keywords) {

    public static final AffixConfig DEFAULT =
            new AffixConfig(
                    true,
                    0.3,
                    List.of(
                            ResourceLocation.withDefaultNamespace("ender_dragon"),
                            ResourceLocation.withDefaultNamespace("wither"),
                            ResourceLocation.withDefaultNamespace("warden"),
                            ResourceLocation.withDefaultNamespace("elder_guardian")),
                    List.of(),
                    Tiers.DEFAULT,
                    KeywordSettings.DEFAULTS);

    public static final Codec<AffixConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, DEFAULT.enabled)
                                            .forGetter(AffixConfig::enabled),
                                    Settings.setting(
                                                    "specific_keyword_chance",
                                                    Numbers.FRACTION,
                                                    DEFAULT.specificKeywordChance)
                                            .forGetter(AffixConfig::specificKeywordChance),
                                    Settings.setting(
                                                    "excluded_entities",
                                                    ResourceLocation.CODEC.listOf(),
                                                    DEFAULT.excludedEntities)
                                            .forGetter(AffixConfig::excludedEntities),
                                    Settings.setting(
                                                    "excluded_mods",
                                                    Codec.STRING.listOf(),
                                                    DEFAULT.excludedMods)
                                            .forGetter(AffixConfig::excludedMods),
                                    Settings.setting("tiers", Tiers.CODEC, DEFAULT.tiers)
                                            .forGetter(AffixConfig::tiers),
                                    Settings.setting(
                                                    "keywords",
                                                    KeywordSettings.ALL,
                                                    DEFAULT.keywords)
                                            .forGetter(AffixConfig::keywords))
                            .apply(i, AffixConfig::new));

    public boolean excludes(ResourceLocation entity) {
        return excludedEntities.contains(entity) || excludedMods.contains(entity.getNamespace());
    }

    public KeywordSettings keyword(Keyword keyword) {
        return keywords.get(keyword.id());
    }

    public double value(Keyword keyword, String name) {
        Double value = keyword(keyword).values().get(name);
        if (value == null) {
            throw new IllegalArgumentException(keyword.id() + " has no value " + name);
        }
        return value;
    }
}
