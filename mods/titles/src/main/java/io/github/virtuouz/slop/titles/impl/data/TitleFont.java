package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * Capitals as a picture of five rows: the rim, then the pixels that take each of the four colors of
 * the ink. {@code assets/<namespace>/titles/font/}.
 *
 * @param width of the picture
 * @param height of a letter
 * @param above how much of a row lies above the letters, for accents and the rim
 * @param below the same below them
 * @param gap between two letters
 * @param space how wide a space is
 * @param kern how much closer or farther apart the second letter of a pair stands, such as {@code
 *     "AV": -4}
 */
public record TitleFont(
        ResourceLocation texture,
        int width,
        int height,
        int above,
        int below,
        int gap,
        int space,
        Map<String, Glyph> glyphs,
        Map<String, Integer> kern) {
    /**
     * @param u where it begins in the picture
     * @param left where that is, counted from where the letter begins
     * @param advance how wide the letter itself is
     */
    public record Glyph(int u, int width, int left, int advance) {
        static final Codec<Glyph> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.INT.fieldOf("u").forGetter(Glyph::u),
                                        Codec.INT.fieldOf("width").forGetter(Glyph::width),
                                        Codec.INT.fieldOf("left").forGetter(Glyph::left),
                                        Codec.INT.fieldOf("advance").forGetter(Glyph::advance))
                                .apply(i, Glyph::new));
    }

    /** A letter and where it stands. */
    public record Placed(Glyph glyph, int x) {}

    /** A line of letters. */
    public record Text(List<Placed> letters, int width) {}

    public static final Codec<TitleFont> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .fieldOf("texture")
                                            .forGetter(TitleFont::texture),
                                    Codec.intRange(1, 8192)
                                            .fieldOf("width")
                                            .forGetter(TitleFont::width),
                                    Codec.intRange(1, 64)
                                            .fieldOf("height")
                                            .forGetter(TitleFont::height),
                                    Codec.intRange(0, 32)
                                            .fieldOf("above")
                                            .forGetter(TitleFont::above),
                                    Codec.intRange(0, 32)
                                            .fieldOf("below")
                                            .forGetter(TitleFont::below),
                                    Codec.intRange(0, 32).fieldOf("gap").forGetter(TitleFont::gap),
                                    Codec.intRange(0, 64)
                                            .fieldOf("space")
                                            .forGetter(TitleFont::space),
                                    Codec.unboundedMap(Codec.STRING, Glyph.CODEC)
                                            .fieldOf("glyphs")
                                            .forGetter(TitleFont::glyphs),
                                    Codec.unboundedMap(Codec.STRING, Codec.intRange(-32, 32))
                                            .optionalFieldOf("kern", Map.of())
                                            .forGetter(TitleFont::kern))
                            .apply(i, TitleFont::new));

    public int rowHeight() {
        return height + above + below;
    }

    /**
     * Sets a name in these letters, or nothing if it has any that the font lacks: a name is written
     * in one kind of letters. Accents are put over the plain letters.
     */
    public Optional<Text> set(String name) {
        // Accents apart from their letters, and typographic marks as the plain ones.
        String plain =
                Normalizer.normalize(name.strip().toUpperCase(Locale.ROOT), Normalizer.Form.NFD)
                        .replace('\u2019', '\'')
                        .replace('\u2013', '-')
                        .replace('\u2014', '-')
                        .replace('\u00a0', ' ');
        List<Placed> letters = new ArrayList<>();
        int x = 0;
        int last = 0;
        int letterWidth = 0;
        boolean first = true;
        String before = "";
        for (int c : plain.codePoints().toArray()) {
            if (c == ' ') {
                x += space;
                before = "";
                continue;
            }
            String letter = Character.toString(c);
            Glyph glyph = glyphs.get(letter);
            if (glyph == null) {
                return Optional.empty();
            }
            if (Character.getType(c) == Character.NON_SPACING_MARK) {
                if (first) {
                    return Optional.empty();
                }
                letters.add(new Placed(glyph, last + (letterWidth - glyph.advance) / 2));
                continue;
            }
            x += kern.getOrDefault(before + letter, 0);
            before = letter;
            last = x;
            letterWidth = glyph.advance;
            letters.add(new Placed(glyph, x));
            x += glyph.advance + gap;
            first = false;
        }
        return letters.isEmpty()
                ? Optional.empty()
                : Optional.of(new Text(letters, Math.max(1, x - gap)));
    }
}
