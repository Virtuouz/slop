package io.github.virtuouz.slop.poi.planner.data;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** What kind of room it is. The placement rules give each one its defaults. */
public enum Category {
    ENTRANCE,
    PASSAGE,
    LIVING,
    SERVICE,
    STORAGE,
    DEFENSE,
    SACRED,
    CEREMONIAL,
    TREASURE,
    PRISON,
    SECRET;

    /**
     * The rules every room of this category has, by the name a room lifts them with. They make a
     * room without any rules of its own end up in a sensible place.
     */
    public Map<String, Rule> defaults() {
        Map<String, Rule> rules = new LinkedHashMap<>();
        if (this == ENTRANCE) {
            rules.put("entrance_only", rule("zone", "[\"entrance\"]"));
        }
        if (this == SACRED || this == CEREMONIAL || this == TREASURE || this == PRISON) {
            rules.put("not_at_entrance", rule("zone", "[\"public\", \"private\", \"core\"]"));
        }
        if (this == LIVING || this == TREASURE || this == PRISON) {
            rules.put("not_a_way_to_public", rule("way_to_public", "false"));
        }
        if (this == SECRET) {
            rules.put("hidden_only", rule("hidden", "true"));
        }
        return rules;
    }

    private static Rule rule(String name, String value) {
        return Conditions.read(name, JsonParser.parseString(value))
                .getOrThrow(IllegalStateException::new);
    }

    static final Codec<Category> CODEC =
            Codec.STRING
                    .validate(name -> Checks.oneOf(name, names(), "category"))
                    .xmap(name -> valueOf(name.toUpperCase(Locale.ROOT)), Category::text);

    private String text() {
        return name().toLowerCase(Locale.ROOT);
    }

    private static List<String> names() {
        return Arrays.stream(values()).map(Category::text).toList();
    }
}
