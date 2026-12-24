package io.github.virtuouz.slop.bosses.reset;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** How much a reset clears. */
public enum ResetMode implements StringRepresentable {
    OFF,
    /** Only what {@code PlacedBlocks} knows players placed. */
    RECORDED,
    /** That, and everything that doesn't belong to the area. */
    EVERYTHING;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
