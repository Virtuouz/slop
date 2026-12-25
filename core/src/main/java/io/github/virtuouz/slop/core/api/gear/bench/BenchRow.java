package io.github.virtuouz.slop.core.api.gear.bench;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/**
 * One line of a tab's list.
 *
 * @param id what the player's game sends when it is chosen: a part's ID or a place, at most 256
 *     characters
 * @param about its tooltip, empty for none
 * @param fitted whether the item has this part already
 * @param refusal why it can't be chosen, whatever lies in the other slots
 */
public record BenchRow(
        String id, Component name, Component about, boolean fitted, Optional<Component> refusal) {
    /** The longest ID that can be sent. */
    public static final int LONGEST_ID = 256;

    public BenchRow {
        Objects.requireNonNull(name);
        Objects.requireNonNull(about);
        Objects.requireNonNull(refusal);
        if (id.length() > LONGEST_ID) {
            throw new IllegalArgumentException("Too long for a row's ID: " + id);
        }
    }
}
