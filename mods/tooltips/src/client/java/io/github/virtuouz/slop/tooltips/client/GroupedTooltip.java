package io.github.virtuouz.slop.tooltips.client;

import io.github.virtuouz.slop.tooltips.api.TooltipGroup;
import io.github.virtuouz.slop.tooltips.impl.GroupedLine;
import io.github.virtuouz.slop.tooltips.impl.Settings;
import io.github.virtuouz.slop.tooltips.impl.Wrap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

/** A short list usually fits in one column. On small screens split between groups first. */
final class GroupedTooltip {
    private GroupedTooltip() {}

    record Entry(ClientTooltipComponent part, GroupedLine mark) {}

    static List<ClientTooltipComponent> arrange(
            Font font,
            List<ClientTooltipComponent> parts,
            int width,
            int maxWidth,
            int height,
            Settings settings) {
        List<Entry> body = new ArrayList<>();
        for (int i = 1; i < parts.size(); i++) {
            var part = parts.get(i);
            body.add(new Entry(part, GroupedLine.of(Tooltips.text(part))));
        }
        body.sort(Comparator.comparing(Entry::mark, Comparator.nullsLast(GroupedLine.ORDER)));
        List<ClientTooltipComponent> rows = new ArrayList<>();
        List<ClientTooltipComponent> foot = new ArrayList<>();
        TooltipGroup previous = null;
        List<Integer> breaks = new ArrayList<>();
        for (Entry entry : body) {
            var mark = entry.mark;
            TooltipGroup group = mark == null ? null : mark.group();
            boolean changed = !java.util.Objects.equals(group, previous);
            if (changed && !rows.isEmpty()) breaks.add(rows.size());
            previous = group;
            var target = group == TooltipGroup.FLAVOR ? foot : rows;
            int gap = changed && (group != TooltipGroup.STATS || rows.isEmpty()) ? 4 : 0;
            var text = Tooltips.text(entry.part);
            if (text == null) {
                target.add(entry.part);
                continue;
            }
            int indent = group != null && group.symbol().isPresent() ? 12 : 0;
            ResourceLocation icon =
                    group == null || mark.detail() ? null : group.symbol().orElse(null);
            List<FormattedCharSequence> lines =
                    settings.wrap()
                            ? Wrap.wrap(
                                    text,
                                    (group == TooltipGroup.FLAVOR ? Math.min(width, 232) : width)
                                            - indent,
                                    (point, style) ->
                                            font.getSplitter()
                                                    .stringWidth(
                                                            FormattedCharSequence.codepoint(
                                                                    point, style)),
                                    Language.getInstance().isDefaultRightToLeft())
                            : List.of(text);
            for (var line : lines) {
                target.add(new Row(ClientTooltipComponent.create(line), icon, indent, gap));
                gap = 0;
                icon = null;
            }
        }
        List<ClientTooltipComponent> shown = new ArrayList<>();
        shown.add(parts.getFirst());
        int available = height - parts.getFirst().getHeight() - height(foot);
        if (height(rows) > available) {
            // Keep normal spacing whenever it fits. A dense set can need the font's
            // nine-pixel line spacing even in two columns.
            for (boolean compact : new boolean[] {false, true}) {
                Columns best = null;
                var layout =
                        compact
                                ? rows.stream()
                                        .map(part ->
                                                part instanceof Row row
                                                        ? new Row(
                                                                row.text,
                                                                row.icon,
                                                                row.indent,
                                                                Math.min(2, row.gap))
                                                        : part)
                                        .toList()
                                : rows;
                for (int i : breaks) {
                    if (i == rows.size()) continue;
                    Columns candidate =
                            new Columns(
                                    layout.subList(0, i),
                                    layout.subList(i, layout.size()),
                                    compact);
                    if (candidate.getWidth(font) > maxWidth || candidate.getHeight() > available)
                        continue;
                    if (best == null || candidate.getHeight() < best.getHeight()) best = candidate;
                }
                if (best != null) {
                    shown.add(best);
                    break;
                }
            }
        }
        if (shown.size() == 1) shown.addAll(rows);
        if (settings.scroll() && height(shown) + height(foot) > height) {
            // Leave the story in place unless it alone would crowd out the scrolling window.
            if (available < 24) {
                shown.addAll(foot);
                return Tooltips.fit(font, shown, height);
            }
            shown = new ArrayList<>(Tooltips.fit(font, shown, height - height(foot)));
        }
        shown.addAll(foot);
        return shown;
    }

    private static int height(List<ClientTooltipComponent> rows) {
        return rows.stream().mapToInt(ClientTooltipComponent::getHeight).sum();
    }

    private record Row(ClientTooltipComponent text, ResourceLocation icon, int indent, int gap)
            implements ClientTooltipComponent {
        @Override
        public int getHeight() {
            return gap + text.getHeight();
        }

        @Override
        public int getWidth(Font font) {
            return indent + text.getWidth(font);
        }

        @Override
        public void renderText(
                Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffers) {
            text.renderText(font, x + indent, y + gap, matrix, buffers);
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
            if (icon != null) graphics.blit(icon, x, y + gap - 1, 0, 0, 9, 9, 9, 9);
        }
    }

    private record Columns(
            List<ClientTooltipComponent> left, List<ClientTooltipComponent> right, boolean compact)
            implements ClientTooltipComponent {
        private int advance(ClientTooltipComponent part) {
            return compact && part instanceof Row row
                    ? Math.max(9, row.text.getHeight() - 1) + row.gap
                    : part.getHeight();
        }

        private int columnHeight(List<ClientTooltipComponent> rows) {
            var last = rows.getLast();
            return rows.stream().mapToInt(this::advance).sum() + last.getHeight() - advance(last);
        }

        private static int width(Font font, List<ClientTooltipComponent> rows) {
            return rows.stream().mapToInt(row -> row.getWidth(font)).max().orElse(0);
        }

        @Override
        public int getHeight() {
            return Math.max(columnHeight(left), columnHeight(right));
        }

        @Override
        public int getWidth(Font font) {
            return width(font, left) + 12 + width(font, right);
        }

        @Override
        public void renderText(
                Font font, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffers) {
            for (var column : List.of(left, right)) {
                int top = y;
                for (var row : column) {
                    row.renderText(font, x, top, matrix, buffers);
                    top += advance(row);
                }
                x += width(font, column) + 12;
            }
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
            for (var column : List.of(left, right)) {
                int top = y;
                for (var row : column) {
                    row.renderImage(font, x, top, graphics);
                    top += advance(row);
                }
                x += width(font, column) + 12;
            }
        }
    }
}
