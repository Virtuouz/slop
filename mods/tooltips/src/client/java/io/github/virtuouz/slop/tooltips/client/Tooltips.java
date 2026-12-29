package io.github.virtuouz.slop.tooltips.client;

import io.github.virtuouz.slop.tooltips.api.TooltipGroup;
import io.github.virtuouz.slop.tooltips.client.mixin.ClientTextTooltipAccessor;
import io.github.virtuouz.slop.tooltips.client.style.StylePainter;
import io.github.virtuouz.slop.tooltips.client.style.Styles;
import io.github.virtuouz.slop.tooltips.impl.GroupedLine;
import io.github.virtuouz.slop.tooltips.impl.Marks;
import io.github.virtuouz.slop.tooltips.impl.Placement;
import io.github.virtuouz.slop.tooltips.impl.Scrolling;
import io.github.virtuouz.slop.tooltips.impl.Settings;
import io.github.virtuouz.slop.tooltips.impl.Wrap;
import io.github.virtuouz.slop.tooltips.impl.style.TooltipStyle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2i;
import org.joml.Vector2ic;

/**
 * Reworks every tooltip just before vanilla draws it. Only the list of parts and the position
 * change, so the drawing itself, and other mods' changes to it, stay as they are.
 */
public final class Tooltips {
    private static Settings settings = Settings.DEFAULTS;

    // Scrolling. Only a tooltip that is too tall touches these.
    private static boolean tall;
    private static String scrolled = "";
    private static int offset;
    private static double wheel;

    // The tooltip being drawn: its style, or null for vanilla's look, and where it is.
    private static TooltipStyle style;
    private static int nameHeight;
    private static int left;
    private static int top;
    private static int boxWidth;
    private static int boxHeight;

    private Tooltips() {}

    public static void use(Settings newSettings) {
        settings = newSettings;
    }

    static void newFrame() {
        // No tall tooltip in the last frame: the next one starts at the top.
        if (!tall) {
            scrolled = "";
        }
        tall = false;
    }

    /** Returns whether a tooltip used the wheel. */
    static boolean scroll(double amount) {
        if (!tall) {
            return false;
        }
        // Touchpads send parts of a notch.
        wheel += amount;
        int lines = (int) wheel;
        wheel -= lines;
        // The limit at the end is applied when drawing.
        offset = Math.max(0, offset - lines);
        return true;
    }

    public static List<ClientTooltipComponent> arrange(
            Font font, List<ClientTooltipComponent> parts, int width, int height) {
        style = null;
        nameHeight = 0;
        if (parts.isEmpty()) {
            return parts;
        }
        FormattedCharSequence first = text(parts.getFirst());
        ItemStack item = first == null || !settings.styles() ? null : Styles.item(first);
        if (item != null) {
            style = Styles.of(item);
        }
        ItemStack picture = style != null && style.picture() ? item : ItemStack.EMPTY;
        int beside = picture.isEmpty() ? 0 : HeaderTooltip.BESIDE;

        List<ClientTooltipComponent> shown = details(parts);
        if (item != null) {
            shown = new ArrayList<>(shown);
            Styles.addParts(item, shown);
        }
        boolean grouped = shown.stream().anyMatch(part -> GroupedLine.of(text(part)) != null);
        int limit = width - 2 * side();
        int max = Math.min(settings.wrapWidth(width), limit);
        if (settings.wrap()) {
            if (grouped) {
                // The body wraps later with room for the symbols.
                var wrapped = new ArrayList<>(shown);
                wrapped.set(0, wrap(font, shown.subList(0, 1), max, max - beside).getFirst());
                shown = wrapped;
            } else {
                shown = wrap(font, shown, max, max - beside);
            }
        }
        if (style != null) {
            shown = new ArrayList<>(shown);
            if (grouped && !picture.isEmpty()) {
                // Put the rarity into the space beside the item, just under its name.
                for (int i = 1; i < shown.size(); i++) {
                    var mark = GroupedLine.of(text(shown.get(i)));
                    if (mark != null
                            && mark.group() == TooltipGroup.RARITY
                            && shown.get(i).getWidth(font) <= max - beside) {
                        shown.set(0, new NameTooltip(List.of(shown.getFirst(), shown.remove(i))));
                        break;
                    }
                }
            }
            shown.set(0, new HeaderTooltip(shown.getFirst(), picture, style.minWidth()));
            // A line under the name only where something follows it.
            nameHeight = shown.size() > 1 ? shown.getFirst().getHeight() : 0;
        }
        int available = height - above() - below();
        if (grouped) {
            // Vanilla leaves two pixels after the name.
            return GroupedTooltip.arrange(font, shown, max, limit, available - 2, settings);
        }
        if (settings.scroll()) {
            shown = fit(font, shown, available);
        }
        return shown;
    }

    // How far the box and its ornaments reach beyond the content.
    private static int side() {
        return Placement.FRAME + (style == null ? 0 : style.sideReach());
    }

    private static int above() {
        return Placement.FRAME + (style == null ? 0 : style.topReach());
    }

    private static int below() {
        return Placement.FRAME + (style == null ? 0 : style.bottomReach());
    }

    public static ClientTooltipPositioner place(ClientTooltipPositioner positioner) {
        return (screenWidth, screenHeight, x, y, width, height) -> {
            Vector2ic at =
                    positioner.positionTooltip(screenWidth, screenHeight, x, y, width, height);
            if (settings.keepOnScreen()) {
                at =
                        new Vector2i(
                                Placement.clamp(at.x(), width, screenWidth, side(), side()),
                                Placement.clamp(at.y(), height, screenHeight, above(), below()));
            }
            left = at.x();
            top = at.y();
            boxWidth = width;
            boxHeight = height;
            return at;
        };
    }

    /** Draws the styled background, or null to leave the background to vanilla. */
    public static Runnable background(GuiGraphics graphics) {
        if (style == null) {
            return null;
        }
        return () ->
                StylePainter.paint(
                        graphics,
                        style,
                        left,
                        top,
                        boxWidth,
                        boxHeight,
                        nameHeight,
                        settings.animate());
    }

    /** The text of a plain line, or null for anything that draws its own content. */
    static FormattedCharSequence text(ClientTooltipComponent part) {
        // A subclass may draw more than the text, so it is left whole.
        return part.getClass() == ClientTextTooltip.class
                ? ((ClientTextTooltipAccessor) part).slop_tooltips$text()
                : null;
    }

    private static List<ClientTooltipComponent> details(List<ClientTooltipComponent> parts) {
        if (!settings.details() || DetailsKey.INSTANCE.isUnbound() || DetailsKey.INSTANCE.held()) {
            return parts;
        }
        List<ClientTooltipComponent> kept = new ArrayList<>(parts.size());
        for (ClientTooltipComponent part : parts) {
            FormattedCharSequence text = text(part);
            if (text == null || !Marks.isDetail(text)) {
                kept.add(part);
            }
        }
        if (kept.size() < parts.size()) {
            kept.add(
                    line(
                            Component.translatable(
                                            "tooltip.slop_tooltips.hint",
                                            DetailsKey.INSTANCE.label())
                                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));
        }
        return kept;
    }

    private static ClientTooltipComponent line(Component text) {
        return ClientTooltipComponent.create(text.getVisualOrderText());
    }

    private static List<ClientTooltipComponent> wrap(
            Font font, List<ClientTooltipComponent> parts, int max, int nameMax) {
        Wrap.Widths widths =
                (codePoint, style) ->
                        font.getSplitter()
                                .stringWidth(FormattedCharSequence.codepoint(codePoint, style));
        boolean rightToLeft = Language.getInstance().isDefaultRightToLeft();
        List<ClientTooltipComponent> wrapped = new ArrayList<>(parts.size());
        for (int i = 0; i < parts.size(); i++) {
            FormattedCharSequence text = text(parts.get(i));
            List<FormattedCharSequence> lines =
                    text == null
                            ? List.of()
                            : Wrap.wrap(text, i == 0 ? nameMax : max, widths, rightToLeft);
            if (lines.size() < 2) {
                wrapped.add(parts.get(i));
            } else if (i == 0) {
                // One part, so vanilla's gap stays below the whole name.
                wrapped.add(
                        new NameTooltip(
                                lines.stream().map(ClientTooltipComponent::create).toList()));
            } else {
                lines.forEach(line -> wrapped.add(ClientTooltipComponent.create(line)));
            }
        }
        return wrapped;
    }

    static List<ClientTooltipComponent> fit(
            Font font, List<ClientTooltipComponent> parts, int available) {
        List<Integer> heights = parts.stream().map(ClientTooltipComponent::getHeight).toList();
        if (parts.size() < 2 || heights.stream().mapToInt(h -> h).sum() <= available) {
            return parts;
        }
        String identity = identity(parts);
        if (!identity.equals(scrolled)) {
            scrolled = identity;
            offset = 0;
            wheel = 0;
        }
        tall = true;
        // One line's height goes to the footer.
        Scrolling.View view = Scrolling.view(heights, available - 10, offset);
        offset = view.offset();

        List<ClientTooltipComponent> shown = new ArrayList<>();
        shown.add(parts.getFirst());
        shown.addAll(parts.subList(view.first(), view.end()));
        ClientTooltipComponent footer =
                line(
                        Component.translatable(
                                        "tooltip.slop_tooltips.scroll",
                                        view.first(),
                                        view.end() - 1,
                                        parts.size() - 1)
                                .withStyle(ChatFormatting.DARK_GRAY));
        // As wide as the whole tooltip, so the width doesn't change while scrolling.
        int width = parts.stream().mapToInt(part -> part.getWidth(font)).max().orElse(0);
        shown.add(new FooterTooltip(footer, width));
        return shown;
    }

    /** Tells apart the tooltips that are scrolled, so a new one starts at the top. */
    private static String identity(List<ClientTooltipComponent> parts) {
        StringBuilder identity = new StringBuilder().append(parts.size()).append(' ');
        ClientTooltipComponent name = parts.getFirst();
        if (name instanceof HeaderTooltip header) {
            name = header.name();
        }
        List<ClientTooltipComponent> lines =
                name instanceof NameTooltip wrapped ? wrapped.lines() : List.of(name);
        for (ClientTooltipComponent line : lines) {
            FormattedCharSequence text = text(line);
            if (text != null) {
                text.accept((index, style, codePoint) -> {
                    identity.appendCodePoint(codePoint);
                    return true;
                });
            }
        }
        return identity.toString();
    }
}
