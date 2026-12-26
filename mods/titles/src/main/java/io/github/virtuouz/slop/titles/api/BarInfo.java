package io.github.virtuouz.slop.titles.api;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * What a server knows about a boss bar beyond its name, color and health.
 *
 * @param bar the bar file to use, or empty to let the bar's name decide
 * @param notches the shares of health at which phases begin, or empty for the file's
 * @param weak whether the boss is weak now, or empty to let the bar's color tell
 */
public record BarInfo(Optional<ResourceLocation> bar, List<Float> notches, Optional<Boolean> weak) {
    public BarInfo {
        notches = List.copyOf(notches);
    }
}
