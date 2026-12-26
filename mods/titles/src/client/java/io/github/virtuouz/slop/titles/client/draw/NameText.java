package io.github.virtuouz.slop.titles.client.draw;

import io.github.virtuouz.slop.titles.client.Library;
import io.github.virtuouz.slop.titles.impl.data.Ink;
import io.github.virtuouz.slop.titles.impl.data.TitleFont;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

/**
 * A name made to fit: in the largest of its fonts, else on two lines, else in the game's own
 * letters, which know every language.
 */
final class NameText {
    private static final int BETWEEN = 4;
    private static final int OWN_LINE = 9;

    @Nullable private final TitleFont font;
    private final List<TitleFont.Text> lines;
    private final List<FormattedCharSequence> ownLines;
    private final int ownScale;
    final int width;
    final int height;

    private NameText(
            @Nullable TitleFont font,
            List<TitleFont.Text> lines,
            List<FormattedCharSequence> ownLines,
            int ownScale) {
        this.font = font;
        this.lines = lines;
        this.ownLines = ownLines;
        this.ownScale = ownScale;
        if (font != null) {
            width = lines.stream().mapToInt(TitleFont.Text::width).max().orElse(0);
            height = lines.size() * (font.height() + BETWEEN) - BETWEEN;
        } else {
            Font own = Minecraft.getInstance().font;
            width = ownLines.stream().mapToInt(own::width).max().orElse(0) * ownScale;
            height = (ownLines.size() * OWN_LINE - 1) * ownScale;
        }
    }

    /** Whether it is in a font of its style. */
    boolean styled() {
        return font != null;
    }

    /** How high the name of a style usually is. */
    static int usualHeight(Ink ink) {
        return ink.fonts().stream()
                .map(Library::font)
                .filter(Objects::nonNull)
                .findFirst()
                .map(TitleFont::height)
                .orElse(OWN_LINE - 1);
    }

    /**
     * @param widest how wide it may get
     * @param highest how high it may get if it needs two lines
     */
    static NameText fit(Component name, Ink ink, int widest, int highest) {
        List<TitleFont> fonts =
                ink.fonts().stream().map(Library::font).filter(Objects::nonNull).toList();
        String text = name.getString();
        for (TitleFont font : fonts) {
            Optional<TitleFont.Text> line = font.set(text);
            if (line.isPresent() && line.get().width() <= widest) {
                return new NameText(font, List.of(line.get()), List.of(), 1);
            }
        }
        for (TitleFont font : fonts) {
            List<TitleFont.Text> two = halves(font, text);
            if (two.stream().allMatch(line -> line.width() <= widest)
                    && !two.isEmpty()
                    && 2 * font.height() + BETWEEN <= highest) {
                return new NameText(font, two, List.of(), 1);
            }
        }
        Font own = Minecraft.getInstance().font;
        int scale = Math.max(1, Math.round(usualHeight(ink) / (float) OWN_LINE));
        while (scale > 1 && own.width(name) * scale > widest) {
            scale--;
        }
        return new NameText(null, List.of(), own.split(name, Math.max(16, widest)), scale);
    }

    /** Broken at the space nearest to its middle, or nothing if it can't be. */
    private static List<TitleFont.Text> halves(TitleFont font, String text) {
        int middle = text.length() / 2;
        int after = text.indexOf(' ', middle);
        int before = text.lastIndexOf(' ', middle);
        int at = before > 0 && (after < 0 || middle - before <= after - middle) ? before : after;
        if (at <= 0) {
            return List.of();
        }
        List<TitleFont.Text> lines = new ArrayList<>();
        for (String half : List.of(text.substring(0, at), text.substring(at + 1))) {
            font.set(half).ifPresent(lines::add);
        }
        return lines.size() == 2 ? lines : List.of();
    }

    /**
     * @param center the middle of the name, and {@code y} its top
     * @param ink the four colors
     */
    void draw(Painter painter, int center, int y, List<Integer> ink, int rim) {
        if (painter.alpha <= 0.03F) {
            return;
        }
        if (font == null) {
            drawOwn(painter, center, y, ink.get(0), rim);
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            TitleFont.Text line = lines.get(i);
            int top = y + i * (font.height() + BETWEEN) - font.above();
            int left = center - line.width() / 2;
            // First all rims, or that of a letter would lie on its neighbor.
            for (int row = 0; row < 5; row++) {
                int color = row == 0 ? rim : ink.get(row - 1);
                for (TitleFont.Placed letter : line.letters()) {
                    TitleFont.Glyph glyph = letter.glyph();
                    painter.part(
                            font.texture(),
                            left + letter.x() + glyph.left(),
                            top,
                            glyph.width(),
                            font.rowHeight(),
                            glyph.u(),
                            row * font.rowHeight(),
                            font.width(),
                            font.rowHeight() * 5,
                            color,
                            false);
                }
            }
        }
    }

    private void drawOwn(Painter painter, int center, int y, int color, int rim) {
        painter.flush();
        for (int i = 0; i < ownLines.size(); i++) {
            line(
                    painter,
                    ownLines.get(i),
                    center,
                    y + i * OWN_LINE * ownScale,
                    ownScale,
                    color,
                    rim);
        }
    }

    /** The game's letters with a rim, centered. */
    static void line(
            Painter painter,
            FormattedCharSequence text,
            int center,
            int y,
            int scale,
            int color,
            int rim) {
        // The game takes an almost invisible color for a full one.
        int opacity = Math.round(255 * painter.alpha);
        if (opacity < 8) {
            return;
        }
        painter.flush();
        Font own = Minecraft.getInstance().font;
        var graphics = painter.graphics;
        graphics.pose().pushPose();
        graphics.pose().translate(center - own.width(text) * scale / 2, y, 0);
        graphics.pose().scale(scale, scale, 1);
        own.drawInBatch8xOutline(
                text,
                0,
                0,
                color & 0xFFFFFF | opacity << 24,
                rim & 0xFFFFFF | opacity << 24,
                graphics.pose().last().pose(),
                graphics.bufferSource(),
                0xF000F0);
        graphics.flush();
        graphics.pose().popPose();
    }

    static List<FormattedCharSequence> wrap(FormattedText text, int widest) {
        return Minecraft.getInstance().font.split(text, Math.max(16, widest));
    }
}
