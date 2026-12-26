package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.List;

/** Parts that several kinds of files share. */
final class Fields {
    static final Codec<Integer> COLOR =
            Codec.STRING.comapFlatMap(Fields::color, color -> "#%08x".formatted(color));

    /** From the highest to the lowest pixels of a letter. */
    static final Codec<List<Integer>> INK = COLOR.listOf(4, 4);

    static final Codec<Double> SECONDS = Codec.doubleRange(0, 86_400);

    private Fields() {}

    static Codec<List<Integer>> numbers(int count) {
        return Codec.intRange(-512, 512).listOf(count, count);
    }

    private static DataResult<Integer> color(String text) {
        try {
            if (text.startsWith("#") && (text.length() == 7 || text.length() == 9)) {
                int value = Integer.parseUnsignedInt(text.substring(1), 16);
                return DataResult.success(text.length() == 7 ? value | 0xFF000000 : value);
            }
        } catch (NumberFormatException e) {
            // Reported below.
        }
        return DataResult.error(() -> "Not a color like #rrggbb or #aarrggbb: " + text);
    }
}
