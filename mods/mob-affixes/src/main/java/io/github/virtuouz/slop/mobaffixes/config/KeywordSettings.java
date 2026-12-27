package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * @param weight how often it is picked compared with the others in its list
 */
public record KeywordSettings(boolean enabled, double weight, Map<String, Double> values) {
    /** Values that are a word in the file. In memory each is the place of its {@link Pick}. */
    private static final String PICKS = "_picks";

    private static final Codec<Map<String, Double>> VALUES =
            Codec.unboundedMap(Codec.STRING, Codec.either(Numbers.NOT_NEGATIVE, Codec.STRING))
                    .flatXmap(KeywordSettings::read, map -> DataResult.success(write(map)));

    private static final Codec<KeywordSettings> ONE =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("enabled", Codec.BOOL, true)
                                            .forGetter(KeywordSettings::enabled),
                                    Settings.setting("weight", Numbers.POSITIVE, 1.0)
                                            .forGetter(KeywordSettings::weight),
                                    Settings.setting("values", VALUES, Map.<String, Double>of())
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
            // Older settings used one multiplier for all four kinds of cleave.
            if (keyword == Keywords.GRAVELORD && found.values().containsKey("cleave_damage")) {
                values.replaceAll((name, value) ->
                        name.endsWith("_cleave_damage")
                                ? found.values().get("cleave_damage")
                                : value);
            }
            values.replaceAll((name, value) -> found.values().getOrDefault(name, value));
            result.put(keyword.id(), new KeywordSettings(found.enabled(), found.weight(), values));
        }
        return result;
    }

    private static DataResult<Map<String, Double>> read(Map<String, Either<Double, String>> file) {
        Map<String, Double> values = new LinkedHashMap<>();
        for (Map.Entry<String, Either<Double, String>> entry : file.entrySet()) {
            String name = entry.getKey();
            String word = entry.getValue().right().orElse(null);
            Optional<Double> value =
                    name.endsWith(PICKS)
                            ? Pick.of(String.valueOf(word)).map(pick -> (double) pick.ordinal())
                            : entry.getValue().left();
            if (value.isEmpty()) {
                String wanted = name.endsWith(PICKS) ? "one of " + Pick.words() : "a number";
                String found = word != null ? "\"" + word + "\"" : "a number";
                return DataResult.error(() -> name + " must be " + wanted + ", but is " + found);
            }
            values.put(name, value.get());
        }
        return DataResult.success(values);
    }

    private static Map<String, Either<Double, String>> write(Map<String, Double> values) {
        Map<String, Either<Double, String>> file = new LinkedHashMap<>();
        values.forEach((name, value) ->
                file.put(
                        name,
                        name.endsWith(PICKS)
                                ? Either.right(Pick.values()[value.intValue()].word())
                                : Either.left(value)));
        return file;
    }

    static KeywordSettings defaults(Keyword keyword) {
        return new KeywordSettings(true, 1, new LinkedHashMap<>(keyword.values()));
    }
}
