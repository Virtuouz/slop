package io.github.virtuouz.slop.tooltips.impl;

import com.google.common.collect.MapMaker;
import io.github.virtuouz.slop.tooltips.api.TooltipDetails;
import io.github.virtuouz.slop.tooltips.api.TooltipGroup;
import java.util.Comparator;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Like the item name, the visual text is cached by the component until the language changes. */
public record GroupedLine(TooltipGroup group, int position, boolean detail) {
    private static final Map<FormattedCharSequence, GroupedLine> LINES =
            new MapMaker().weakKeys().makeMap();
    public static final Comparator<GroupedLine> ORDER =
            Comparator.comparingInt((GroupedLine line) -> line.group.order())
                    .thenComparing(line -> line.group.id())
                    .thenComparingInt(GroupedLine::position);

    public static Component mark(Component text, GroupedLine line) {
        var copy = line.detail ? TooltipDetails.mark(text) : text.copy();
        // Keep small print and the story distinct from the dim key hint.
        var color = copy.getStyle().getColor();
        if (color != null && color.getValue() == 0x555555) {
            if (line.group == TooltipGroup.FLAVOR) {
                copy.withColor(0xb6a892);
            } else if (line.detail) {
                copy.withColor(0x929099);
            }
        }
        LINES.put(copy.getVisualOrderText(), line);
        return copy;
    }

    public static GroupedLine of(FormattedCharSequence text) {
        return text == null ? null : LINES.get(text);
    }
}
