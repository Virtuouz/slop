package io.github.virtuouz.slop.titles.client.draw;

import io.github.virtuouz.slop.titles.client.Cards;
import io.github.virtuouz.slop.titles.client.Library;
import io.github.virtuouz.slop.titles.impl.CardQueue;
import io.github.virtuouz.slop.titles.impl.Settings;
import io.github.virtuouz.slop.titles.impl.data.CardLook;
import io.github.virtuouz.slop.titles.impl.data.Ink;
import io.github.virtuouz.slop.titles.impl.data.Picture;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/** Draws the card that shows, in the upper middle and always clear of the crosshair. */
public final class CardPainter {
    // Half of the crosshair and some air.
    private static final int CROSSHAIR = 12;
    private static final int LINE = 9;
    private static final int USUAL_HEIGHT = 360;

    /**
     * A card made to fit the screen. Sizes are in pixels of its pictures.
     *
     * @param pixels how many of the screen's pixels one of them takes
     * @param bare without its pictures, on a screen too small for any
     */
    private record Layout(
            NameText name,
            List<FormattedCharSequence> line,
            int width,
            int height,
            int top,
            int down,
            int pixels,
            boolean bare) {}

    /** What a layout was made for. */
    private record For(
            CardQueue.Entry<Cards.Shown> entry,
            int width,
            int height,
            int scale,
            int barsEnd,
            int version,
            Settings settings) {}

    @Nullable private static For madeFor;
    @Nullable private static Layout layout;

    private CardPainter() {}

    public static void draw(GuiGraphics graphics) {
        CardQueue.Showing<Cards.Shown> showing = Cards.showing();
        if (showing == null) {
            madeFor = null;
            return;
        }
        Minecraft client = Minecraft.getInstance();
        int scale = Math.max(1, (int) Math.round(client.getWindow().getGuiScale()));
        For now =
                new For(
                        showing.entry(),
                        graphics.guiWidth(),
                        graphics.guiHeight(),
                        scale,
                        // A bar that comes while the card shows must not make it jump.
                        madeFor != null && madeFor.entry == showing.entry()
                                ? madeFor.barsEnd
                                : Bars.end(),
                        Library.version(),
                        Cards.settings());
        if (!now.equals(madeFor)) {
            madeFor = now;
            layout = layout(now);
        }
        double time = Cards.now() + client.getTimer().getGameTimeDeltaPartialTick(false);
        draw(graphics, showing, layout, scale, time);
    }

    private static Layout layout(For on) {
        int wanted = Math.max(1, (int) Math.round(on.scale * on.settings.size()));
        Layout plain = null;
        for (int pixels = wanted; pixels > 0; pixels--) {
            Layout fits = layout(on, pixels, false);
            // Rather smaller than in the game's letters, but only down to half the size.
            if (fits != null && (fits.name.styled() || 2 * pixels < wanted)) {
                return plain != null && !fits.name.styled() ? plain : fits;
            }
            if (plain == null) {
                plain = fits;
            }
        }
        if (plain != null) {
            return plain;
        }
        return layout(on, Math.max(1, Math.min(wanted, on.scale)), true);
    }

    @Nullable
    private static Layout layout(For on, int pixels, boolean bare) {
        CardLook look = on.entry.shown().look();
        double ratio = on.scale / (double) pixels;
        int across = (int) (on.width * ratio);
        int limit = (int) ((on.height / 2.0 - CROSSHAIR) * ratio);
        Optional<CardLook.Frame> frame = bare ? Optional.empty() : look.frame();
        List<Picture> pieces = bare ? List.of() : look.pieces();
        int side = frame.map(f -> Math.max(f.reach().get(0), f.reach().get(2))).orElse(0);
        int padding = look.padding().get(0);

        int widest = across - 2 * (padding + side) - 4;
        if (look.room().maxName() > 0 && !bare) {
            widest = Math.min(widest, look.room().maxName());
        }
        if (widest < 16) {
            return null;
        }
        Ink ink = look.name();
        int usual = NameText.usualHeight(ink);
        // A frame grows with its name; other pictures leave as much room as they do.
        NameText name =
                NameText.fit(
                        on.entry.shown().card().name().orElseThrow(),
                        ink,
                        widest,
                        frame.isPresent() ? 2 * usual + 4 : usual);
        if (!bare && frame.isEmpty() && name.height > usual + 2) {
            return null;
        }
        int nameHeight = Math.max(usual, name.height);
        List<FormattedCharSequence> line =
                on.entry
                        .shown()
                        .card()
                        .line()
                        .map(text -> NameText.wrap(text, widest(look, across, padding, side)))
                        .orElse(List.of());
        int lineWidth = line.stream().mapToInt(Minecraft.getInstance().font::width).max().orElse(0);
        int width = Math.max(Math.max(name.width, lineWidth), look.room().minWidth()) + 2 * padding;
        int height =
                look.padding().get(1)
                        + nameHeight
                        + look.padding().get(2)
                        + (line.isEmpty() ? 0 : look.line().gap() + line.size() * LINE - 2);

        int up = frame.map(f -> f.reach().get(1)).orElse(1);
        int down = frame.map(f -> f.reach().get(3)).orElse(1);
        int half = width / 2 + side;
        for (Picture piece : pieces) {
            up = Math.max(up, -piece.y());
            down = Math.max(down, piece.y() + piece.height() - height);
            half = Math.max(half, Math.max(-piece.left(), piece.left() + piece.width()));
        }
        double highest = on.barsEnd * ratio + 1 + up;
        double top =
                Math.max(
                        highest,
                        look.room().top() * on.height * ratio / USUAL_HEIGHT
                                + on.settings.position() * ratio);
        top = Math.min(top, limit - down - height);
        boolean high =
                pixels > 1 && up + height + down > on.height * ratio * look.room().maxHeight();
        if (!bare && (high || top < highest || half > across / 2)) {
            return null;
        }
        return new Layout(
                name,
                line,
                width,
                height,
                (int) Math.floor(Math.max(top, highest)),
                down,
                pixels,
                bare);
    }

    private static int widest(CardLook look, int across, int padding, int side) {
        int widest = across - 2 * (padding + side) - 4;
        return look.room().maxName() > 0 ? Math.min(widest, look.room().maxName()) : widest;
    }

    private static void draw(
            GuiGraphics graphics,
            CardQueue.Showing<Cards.Shown> showing,
            Layout card,
            int scale,
            double time) {
        CardLook look = showing.entry().shown().look();
        boolean still = Cards.settings().lessMotion();
        double age = Math.max(0, time - showing.start());
        double coming = Mth.clamp(age / look.enter().ticks(), 0, 1);
        double leaving = showing.leaving(time);
        CardLook.How in = still ? CardLook.How.FADE : look.enter().how();
        CardLook.How out = still ? CardLook.How.FADE : look.leave().how();

        Painter painter = new Painter(graphics);
        double y = card.top;
        double size = 1;
        double gone = card.top + card.height + card.down;
        if (in == CardLook.How.DROP) {
            y -= gone * (1 - landing(coming));
        } else {
            painter.alpha = (float) coming;
        }
        switch (out) {
            case RISE, DROP -> y -= gone * leaving * leaving;
            case TO_BAR -> {
                double way = leaving * leaving * (3 - 2 * leaving);
                size = 1 - 0.5 * way;
                y += (8 - y) * way;
                painter.alpha *= (float) (1 - way);
            }
            case FADE -> painter.alpha *= (float) (1 - leaving);
        }
        if (painter.alpha <= 0.01F) {
            return;
        }

        float unit = card.pixels / (float) scale;
        graphics.pose().pushPose();
        // On whole pixels of the screen, or the pictures would blur and flicker.
        graphics.pose()
                .translate(
                        (float) (Math.floor(graphics.guiWidth() * scale / 2.0) / scale),
                        (float) (Math.round(y * card.pixels) / (double) scale),
                        0);
        graphics.pose().scale((float) (unit * size), (float) (unit * size), 1);
        parts(painter, look, card, age, still);
        painter.flush();
        graphics.pose().popPose();
    }

    /** Falls, and swings back a little once. */
    private static double landing(double way) {
        double fall = 1 - Math.pow(1 - way, 3);
        return fall + 0.06 * Math.sin(way * Math.PI) * way;
    }

    private static void parts(
            Painter painter, CardLook look, Layout card, double age, boolean still) {
        int left = -card.width / 2;
        float whole = painter.alpha;
        if (!card.bare) {
            look.hang().ifPresent(hang -> chains(painter, hang, card));
            look.fill()
                    .ifPresent(fill ->
                            painter.box(
                                    left + 2,
                                    2,
                                    card.width - 4,
                                    card.height - 4,
                                    fill.get(0),
                                    fill.get(1)));
            look.frame()
                    .ifPresent(frame ->
                            painter.frame(
                                    frame,
                                    left,
                                    0,
                                    card.width,
                                    card.height,
                                    // Its thorns grow once it hangs.
                                    age - look.enter().ticks() * 0.7,
                                    still));
            for (Picture piece : look.pieces()) {
                painter.picture(piece, piece.left(), piece.y(), age, still);
            }
        }

        Ink ink = look.name();
        double lit = still ? 1 : share(age, look.light());
        double seen = still ? 1 : share(age, look.appear());
        List<Integer> colors =
                ink.cold().isEmpty() ? ink.colors() : mix(ink.cold().get(), ink.colors(), lit);
        int slot = Math.max(NameText.usualHeight(ink), card.name.height);
        int nameTop = look.padding().get(1) + (slot - card.name.height) / 2;
        painter.alpha = whole * (float) seen;
        card.name.draw(painter, 0, nameTop, colors, ink.rim());

        if (!card.line.isEmpty()) {
            CardLook.Line line = look.line();
            int y = look.padding().get(1) + slot + line.gap();
            painter.alpha = whole * (float) (still ? 1 : Math.clamp(lit * 2 - 1, 0, 1));
            if (line.divider().isPresent() && !card.bare) {
                int half = Math.round(card.width * 0.3F);
                int at = y - line.gap() / 2;
                int mark = line.mark().orElse(line.divider().get());
                painter.box(-half, at, 2 * half, 1, line.divider().get(), line.divider().get());
                painter.box(-half - 1, at, 1, 1, mark, mark);
                painter.box(half, at, 1, 1, mark, mark);
                painter.box(-1, at - 1, 3, 3, line.divider().get(), line.divider().get());
                painter.box(0, at, 1, 1, mark, mark);
            }
            for (FormattedCharSequence text : card.line) {
                NameText.line(painter, text, 0, y, 1, line.color(), line.rim());
                y += LINE;
            }
        }
        painter.alpha = whole;
    }

    private static void chains(Painter painter, CardLook.Hang hang, Layout card) {
        Picture chain = hang.picture();
        int out = (int) Math.round(card.width * hang.spread());
        // Up past the edge of the screen, wherever the card hangs just now.
        for (int y = -chain.height(); y > -card.top - 2 * chain.height(); y -= chain.height()) {
            painter.picture(chain, -out - chain.width() / 2, y, 0, true);
            painter.picture(chain, out - chain.width() / 2, y, 0, true);
        }
    }

    private static double share(double age, List<Integer> when) {
        return when.get(1) == 0
                ? age >= when.get(0) ? 1 : 0
                : Math.clamp((age - when.get(0)) / when.get(1), 0, 1);
    }

    static List<Integer> mix(List<Integer> from, List<Integer> to, double share) {
        if (share >= 1) {
            return to;
        }
        return List.of(
                mix(from.get(0), to.get(0), share),
                mix(from.get(1), to.get(1), share),
                mix(from.get(2), to.get(2), share),
                mix(from.get(3), to.get(3), share));
    }

    private static int mix(int from, int to, double share) {
        int mixed = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 0xFF;
            int b = to >>> shift & 0xFF;
            mixed |= (int) Math.round(a + (b - a) * share) << shift;
        }
        return mixed;
    }
}
