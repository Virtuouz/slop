package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.util.List;
import java.util.Random;

/**
 * What the review tools plan with when no land has been looked at: a flat site of the place's own
 * kind. The seed decides all of it, the side of the way in too, so a seed is enough to get a place
 * again.
 */
public final class Review {
    /** As much as a {@code poi} file can use. */
    private static final int WIDEST = 48;

    private Review() {}

    /** The side the way in faces for this seed. */
    public static Facing facing(long seed) {
        return Facing.values()[(int) Math.floorMod(seed, (long) Facing.values().length)];
    }

    /** The first seed from this one on whose way in faces that side. */
    public static long facing(long from, Facing side) {
        long seed = from;
        while (facing(seed) != side) {
            seed++;
        }
        return seed;
    }

    /**
     * @param mostHeight the free height there is, which may be less than the place wants
     */
    public static Site site(Recipe recipe, long seed, int mostHeight) {
        Size size = recipe.poi().size();
        // Scrambled, because the first numbers of seeds next to each other are much alike.
        Random random = new Random(seed * 0x9E3779B97F4A7C15L ^ 0x5851F42D4C957F2DL);
        return new Site(
                recipe.poi().site().kind(),
                between(random, size.width()),
                between(random, size.length()),
                Math.min(size.height().max(), mostHeight),
                facing(seed),
                List.of());
    }

    private static int between(Random random, IntRange range) {
        int min = Math.min(range.min(), WIDEST);
        int max = Math.min(range.max(), WIDEST);
        return min + random.nextInt(max - min + 1);
    }

    /**
     * The recipe with only this style and history to choose from, so that whatever step chooses the
     * theme has to take them. Null keeps all. Both must be among the recipe's.
     */
    public static Recipe only(Recipe recipe, String style, String history) {
        Poi poi = recipe.poi();
        Poi changed =
                new Poi(
                        poi.purpose(),
                        only(poi.styles(), style),
                        only(poi.histories(), history),
                        poi.site(),
                        poi.size(),
                        poi.rarity(),
                        poi.floors(),
                        poi.maxMobs());
        return new Recipe(
                recipe.id(),
                changed,
                recipe.purpose(),
                recipe.shape(),
                recipe.rooms(),
                recipe.roomTags(),
                recipe.styles(),
                recipe.histories(),
                recipe.pieces());
    }

    private static List<Weighted> only(List<Weighted> choices, String id) {
        if (id == null) {
            return choices;
        }
        List<Weighted> found = choices.stream().filter(c -> c.id().equals(id)).toList();
        if (found.isEmpty()) {
            throw new IllegalArgumentException(id + " is not among the recipe's choices");
        }
        return found;
    }
}
