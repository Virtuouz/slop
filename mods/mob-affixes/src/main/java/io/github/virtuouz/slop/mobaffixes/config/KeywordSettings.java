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
        for (Keyword keyword : Keywords.builtIn()) {
            KeywordSettings found = file.get(keyword.id());
            if (found == null) {
                result.put(keyword.id(), defaults(keyword));
                continue;
            }
            Map<String, Double> values = new LinkedHashMap<>(keyword.values());
            values.replaceAll((name, value) -> found.values().getOrDefault(name, value));
            result.put(keyword.id(), new KeywordSettings(found.enabled(), found.weight(), values));
        }
        return result;
    }

    static KeywordSettings defaults(Keyword keyword) {
        return new KeywordSettings(true, 1, new LinkedHashMap<>(keyword.values()));
    }
}
