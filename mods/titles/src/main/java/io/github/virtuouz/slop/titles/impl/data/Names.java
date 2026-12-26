package io.github.virtuouz.slop.titles.impl.data;

import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** What things are called. */
public final class Names {
    // The comma of Western, Arabic, Chinese and Japanese writing.
    private static final String COMMA = "\\s*[,\u060c\uff0c\u3001]\\s*";

    private Names() {}

    /** A name and its epithet, or only the name. */
    public static String[] split(String name) {
        String[] parts = name.strip().split(COMMA, 2);
        return parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()
                ? parts
                : new String[] {name.strip()};
    }

    /**
     * The translated name of a biome, structure or dimension. Without a translation it is made of
     * the ID, as for most structures.
     */
    public static Component of(String kind, ResourceLocation id) {
        return Component.translatableWithFallback(id.toLanguageKey(kind), fromId(id));
    }

    /** "minecraft:woodland_mansion" as "Woodland Mansion". */
    public static String fromId(ResourceLocation id) {
        String last = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
        return Stream.of(last.split("_"))
                .filter(word -> !word.isEmpty())
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1))
                .collect(Collectors.joining(" "));
    }
}
