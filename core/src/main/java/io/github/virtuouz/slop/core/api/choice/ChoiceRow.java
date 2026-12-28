package io.github.virtuouz.slop.core.api.choice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** What one player can choose from. The first active places count, even while resting. */
public record ChoiceRow(
        List<ChoiceEntry> entries, int active, Optional<ResourceLocation> selected) {
    public static final int MAX_ENTRIES = 16;

    /** If the old choice is gone or asleep, use the first active entry. */
    public ChoiceRow {
        entries = List.copyOf(entries);
        if (entries.size() > MAX_ENTRIES
                || entries.stream().map(ChoiceEntry::id).distinct().count() != entries.size()) {
            throw new IllegalArgumentException("Too many choices or repeated ID");
        }
        active = Math.clamp(active, 0, entries.size());
        if (active == 0) {
            selected = Optional.empty();
        } else if (selected.isEmpty()
                || entries.subList(0, active).stream()
                        .map(ChoiceEntry::id)
                        .noneMatch(selected.get()::equals)) {
            selected = Optional.of(entries.getFirst().id());
        }
    }

    public int index(ResourceLocation id) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    public boolean awake(ResourceLocation id) {
        int i = index(id);
        return i >= 0 && i < active;
    }

    public ChoiceRow choose(ResourceLocation id) {
        return awake(id) ? new ChoiceRow(entries, active, Optional.of(id)) : this;
    }

    /** One step either way, wrapping inside the active places. */
    public ChoiceRow step(int direction) {
        if (active < 2) {
            return this;
        }
        int next = Math.floorMod(index(selected.orElseThrow()) + direction, active);
        return choose(entries.get(next).id());
    }

    /** The two entries must still be in this order, beside one another. */
    public ChoiceRow swap(ResourceLocation left, ResourceLocation right) {
        int i = index(left);
        if (i < 0 || index(right) != i + 1) {
            return this;
        }
        List<ChoiceEntry> moved = new ArrayList<>(entries);
        Collections.swap(moved, i, i + 1);
        return new ChoiceRow(moved, active, selected);
    }
}
