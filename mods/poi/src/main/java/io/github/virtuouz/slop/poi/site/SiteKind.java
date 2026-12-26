package io.github.virtuouz.slop.poi.site;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.util.List;
import java.util.Random;

/**
 * One way of finding room for a place. Other mods register their own with {@link SiteKinds}. A kind
 * is used by several threads at once, so it keeps nothing between calls, and the same terrain and
 * numbers must give the same answer.
 *
 * @param <S> what a {@code poi} file can set in {@code site.settings}
 */
public interface SiteKind<S> {
    /** Reads the settings; an empty object has to give the defaults. */
    Codec<S> settings();

    /** Whether the kind can stand somewhere in this footprint, and how. */
    Verdict judge(Footprint footprint, Terrain terrain, S settings, Random random);

    /**
     * How many positions near a spot are tried, at least 1. More make places more frequent and every spot
     * dearer. The first ones are the same whatever this says.
     */
    default int tries() {
        return 4;
    }

    /**
     * Where to look, in blocks of the world.
     *
     * @param x the lowest x
     * @param z the lowest z
     * @param minHeight the least free height that will do
     * @param maxHeight as much as the place can use
     * @param ceiling whether the dimension has a ceiling over it
     */
    record Footprint(
            int x, int z, int width, int length, int minHeight, int maxHeight, boolean ceiling) {}

    /** A spot, or why there is none. */
    sealed interface Verdict {}

    /**
     * @param floorY the first y above the floor at the entrance
     * @param height free blocks from the floor up
     * @param ground the ground's height for every column, row by row along x, counted from {@code
     *     floorY}; empty for flat ground at it
     */
    record Spot(int floorY, int height, Facing entrance, List<Integer> ground) implements Verdict {}

    record Refused(String reason) implements Verdict {}

    static Verdict refused(String reason) {
        return new Refused(reason);
    }
}
