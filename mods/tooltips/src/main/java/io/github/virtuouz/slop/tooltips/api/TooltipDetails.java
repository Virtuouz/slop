package io.github.virtuouz.slop.tooltips.api;

import io.github.virtuouz.slop.tooltips.impl.Marks;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Marks tooltip lines as details. Slop Tooltips shows them only while the details key is held, and
 * adds a hint if it left any out. The marked lines are ordinary text otherwise, so item search and
 * other mods still see all of them.
 *
 * <p>To use this as an optional dependency, call it only from a class that is loaded after {@code
 * FabricLoader.getInstance().isModLoaded("slop_tooltips")} said yes. Without the mod, add the lines
 * unmarked.
 */
public final class TooltipDetails {
    private TooltipDetails() {}

    /** Returns a copy of the line that counts as a detail. An empty line can be one too. */
    public static MutableComponent mark(Component line) {
        // A line without any character can't carry a mark. This one has no width.
        MutableComponent copy =
                line.getString().isEmpty() ? Component.literal(Marks.BLANK) : line.copy();
        return copy.withStyle(style -> style.withInsertion(Marks.DETAILS));
    }

    /**
     * Marks every line from {@code first} to the end, for a section: remember {@code lines.size()},
     * add the section, then call this.
     */
    public static void markFrom(List<Component> lines, int first) {
        for (int i = first; i < lines.size(); i++) {
            lines.set(i, mark(lines.get(i)));
        }
    }
}
