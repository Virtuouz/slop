package io.github.virtuouz.slop.tooltips.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.tooltips.api.TooltipDetails;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

class MarksTest {
    private static boolean detail(Component line) {
        // What vanilla does with a component on the way to the tooltip.
        List<FormattedCharSequence> parts = new ArrayList<>();
        line.visit(
                (style, text) -> {
                    parts.add(FormattedCharSequence.forward(text, style));
                    return java.util.Optional.empty();
                },
                Style.EMPTY);
        return Marks.isDetail(FormattedCharSequence.composite(parts));
    }

    @Test
    void marksReachSiblingsAndLeaveTheOriginalAlone() {
        Component line = Component.empty().append(Component.literal("number"));
        assertTrue(detail(TooltipDetails.mark(line)));
        assertFalse(detail(line));
    }

    @Test
    void anEmptyLineCanBeADetail() {
        assertTrue(detail(TooltipDetails.mark(Component.empty())));
    }

    @Test
    void aSectionIsEverythingAfterItsStart() {
        List<Component> lines = new ArrayList<>(List.of(Component.literal("name")));
        lines.add(Component.literal("one"));
        lines.add(Component.literal("two"));
        TooltipDetails.markFrom(lines, 1);
        assertEquals(List.of(false, true, true), lines.stream().map(MarksTest::detail).toList());
    }
}
