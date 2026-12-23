package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @param weight how often it is picked compared with the others in its list
 */
public record KeywordSettings(boolean enabled, double weight, Map<String, Double> values) {
    private static final Codec<KeywordSettings> ONE =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, true)
                                            .forGetter(KeywordSettings::enabled),
                                    Settings.setting("weight", Numbers.POSITIVE, 1.0)
                                            .forGetter(KeywordSettings::weight),
                                    Settings.setting(
                                                    "values",
                                                    Codec.unboundedMap(
                                                            Codec.STRING, Numbers.NOT_NEGATIVE),
                                                    Map.<String, Double>of())
                                            .forGetter(KeywordSettings::values))
                            .apply(i, KeywordSettings::new));

    public static final Map<String, KeywordSettings> DEFAULTS = complete(Map.of());

    /** Every keyword by ID. Anything the file leaves out gets its default. */
    public static final Codec<Map<String, KeywordSettings>> ALL =
            Codec.unboundedMap(Codec.STRING, ONE).xmap(KeywordSettings::complete, map -> map);

    private static Map<String, KeywordSettings> complete(Map<String, KeywordSettings> file) {
        Map<String, KeywordSettings> result = new LinkedHashMap<>();
        for (Keyword keyword : Keywords.all()) {
            KeywordSettings found = file.get(keyword.id());
            Map<String, Double> values = new LinkedHashMap<>(keyword.values());
            if (found != null) {
                values.replaceAll((name, value) -> found.values().getOrDefault(name, value));
            }
            result.put(
                    keyword.id(),
                    new KeywordSettings(
                            found == null || found.enabled(),
                            found == null ? 1 : found.weight(),
                            values));
        }
        return result;
    }
}
