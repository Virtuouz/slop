package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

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
