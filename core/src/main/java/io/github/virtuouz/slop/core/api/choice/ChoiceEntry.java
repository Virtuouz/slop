package io.github.virtuouz.slop.core.api.choice;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * @param id stable within this row, even when moved
 * @param icon a small display stack, with its name for the order screen
 * @param amount how many are left, or -1 to show no number
 * @param readyAt game time in ticks when the rest ends, or zero
 * @param restTicks full length of the rest, for its bar
 */
public record ChoiceEntry(
        ResourceLocation id, ItemStack icon, int amount, long readyAt, int restTicks) {
    public ChoiceEntry {
        Objects.requireNonNull(id);
        if (icon.isEmpty() || amount < -1 || restTicks < 0) {
            throw new IllegalArgumentException("Invalid choice " + id);
        }
        icon = icon.copyWithCount(1);
    }

    // Two copies of the same picture shouldn't cause another message.
    @Override
    public boolean equals(Object other) {
        return other instanceof ChoiceEntry entry
                && amount == entry.amount
                && readyAt == entry.readyAt
                && restTicks == entry.restTicks
                && id.equals(entry.id)
                && ItemStack.matches(icon, entry.icon);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, ItemStack.hashItemAndComponents(icon), amount, readyAt, restTicks);
    }
}
