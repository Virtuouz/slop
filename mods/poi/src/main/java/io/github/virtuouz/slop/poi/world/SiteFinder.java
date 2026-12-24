package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Finds where a place can stand, before any of the ground exists. Used on world generation threads,
 * and by {@code /locate}, so it has to be quick.
 */
public interface SiteFinder {
    /**
     * @param site what the planner is told
     * @param origin where the site's (0, 0, 0) is in the world
     */
    record Found(Site site, BlockPos origin) {}

    /** A site in or around the context's chunk, or nothing if this place can't stand there. */
    Optional<Found> find(Structure.GenerationContext context, Poi poi);
}
