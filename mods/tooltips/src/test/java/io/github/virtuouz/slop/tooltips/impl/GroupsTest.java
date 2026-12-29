package io.github.virtuouz.slop.tooltips.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.tooltips.api.TooltipGroup;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class GroupsTest {
    @Test
    void equalTextCanBelongToDifferentGroups() {
        var original = Component.literal("Thrust");
        var title = TooltipGroup.ABILITY.line(original, 3, false);
        var detail = TooltipGroup.EFFECT.line(original, 4, true);
        assertNull(GroupedLine.of(original.getVisualOrderText()));
        assertEquals(TooltipGroup.ABILITY, GroupedLine.of(title.getVisualOrderText()).group());
        assertEquals(TooltipGroup.EFFECT, GroupedLine.of(detail.getVisualOrderText()).group());
        assertTrue(Marks.isDetail(detail.getVisualOrderText()));
        assertFalse(Marks.isDetail(title.getVisualOrderText()));
        assertEquals(original.getString(), title.getString());
    }

    @Test
    void ordersCustomGroupsWithoutSeparatingDescriptions() {
        var other =
                new TooltipGroup(
                        ResourceLocation.parse("sample:rune"),
                        45,
                        Optional.of(ResourceLocation.parse("sample:textures/rune.png")));
        var title = new GroupedLine(other, 1, false);
        var detail = new GroupedLine(other, 1, true);
        var second = new GroupedLine(other, 2, false);
        var gem = new GroupedLine(TooltipGroup.GEM, 3, false);
        var enchantment = new GroupedLine(TooltipGroup.ENCHANTMENT, 0, false);
        var lore = new GroupedLine(TooltipGroup.FLAVOR, 0, false);
        assertEquals(
                List.of(gem, title, detail, second, enchantment, lore),
                List.of(lore, second, enchantment, title, detail, gem).stream()
                        .sorted(GroupedLine.ORDER)
                        .toList());
    }

    @Test
    void differentKindsHaveDifferentPictures() {
        var groups =
                List.of(
                        TooltipGroup.EFFECT,
                        TooltipGroup.GEM,
                        TooltipGroup.ENCHANTMENT,
                        TooltipGroup.ABILITY,
                        TooltipGroup.SET,
                        TooltipGroup.TRIM);
        assertEquals(
                groups.size(),
                groups.stream().map(group -> group.symbol().orElseThrow()).distinct().count());
    }
}
