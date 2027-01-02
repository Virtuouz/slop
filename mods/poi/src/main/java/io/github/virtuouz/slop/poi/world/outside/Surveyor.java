package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.data.Around;
import io.github.virtuouz.slop.poi.planner.data.Exterior;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.site.Relief;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Measures the land around a planned place. It only asks the chunk generator, as the search for the
 * site does, and only for the columns of the path and of a way down; the site's own ground is
 * already known.
 */
public final class Surveyor {
    /** The most blocks a path goes out from the door. */
    static final int LONGEST = 24;

    /**
     * Beyond the land that is shaped around a large place. With its end it is as far as chunks are
     * asked to build.
     */
    static final int LONGEST_OF_LARGE = 27;

    private static final int SHORTEST = 6;

    private static final String UNDERGROUND = "slop_poi:underground";
    private static final String BELOW_CEILING = "slop_poi:below_ceiling";

    /** The land before anything is built, in the plan's coordinates. */
    public interface Land {
        BlockState at(int x, int y, int z);

        /** The lowest y there is, and {@code top} the first above the world. */
        int bottom();

        int top();

        int sea();
    }

    private final Land land;

    private Surveyor(Land land) {
        this.land = land;
    }

    /**
     * The land as the generator foretells it.
     *
     * @param origin where the plan's (0, 0, 0) is in the world
     */
    public static Land of(
            ChunkGenerator generator,
            LevelHeightAccessor heights,
            RandomState random,
            BlockPos origin) {
        Long2ObjectOpenHashMap<NoiseColumn> columns = new Long2ObjectOpenHashMap<>();
        return new Land() {
            @Override
            public BlockState at(int x, int y, int z) {
                int atX = origin.getX() + x;
                int atZ = origin.getZ() + z;
                long key = (long) atX << 32 | atZ & 0xffffffffL;
                NoiseColumn column = columns.get(key);
                if (column == null) {
                    column = generator.getBaseColumn(atX, atZ, heights, random);
                    columns.put(key, column);
                }
                return column.getBlock(origin.getY() + y);
            }

            @Override
            public int bottom() {
                return heights.getMinBuildHeight() - origin.getY();
            }

            @Override
            public int top() {
                return heights.getMaxBuildHeight() - origin.getY();
            }

            @Override
            public int sea() {
                return generator.getSeaLevel() - origin.getY();
            }
        };
    }

    /**
     * @param reach whether the place may reach this column of the plan
     */
    public static Setting survey(
            Land land, Recipe recipe, Site site, Plan plan, BiPredicate<Integer, Integer> reach) {
        return survey(land, recipe, site, plan, Optional.empty(), reach);
    }

    /**
     * @param relief the land around a place of parts, if it was measured
     */
    public static Setting survey(
            Land land,
            Recipe recipe,
            Site site,
            Plan plan,
            Optional<Relief> relief,
            BiPredicate<Integer, Integer> reach) {
        return new Surveyor(land).survey(recipe, site, plan, reach).withRelief(relief);
    }

    private Setting survey(
            Recipe recipe, Site site, Plan plan, BiPredicate<Integer, Integer> reach) {
        List<String> categories = new ArrayList<>();
        plan.map()
                .spots()
                .forEach(spot ->
                        categories.add(
                                spot.room()
                                        .map(id -> recipe.rooms().get(id))
                                        .map(room ->
                                                room.category().name().toLowerCase(Locale.ROOT))
                                        .orElse("")));
        // The site counts from the floor, the plan from the floor's block below it.
        List<Integer> ground = site.ground().stream().map(y -> y + 1).toList();
        List<Integer> path = new ArrayList<>();
        List<Integer> lined = new ArrayList<>();
        Optional<Integer> up = Optional.empty();
        Surroundings surroundings = Surroundings.NONE;
        Way way = Way.of(plan);
        if (way != null && !site.kind().equals(UNDERGROUND)) {
            int longest = plan.grounds().isPresent() ? LONGEST_OF_LARGE : LONGEST;
            boolean ceiling = site.kind().equals(BELOW_CEILING);
            Around around = plan.grounds().isPresent() ? null : around(recipe, plan);
            // A road in front is what the path leads to, however soon it meets the land.
            int road = around == null ? 0 : Surroundings.roadAt(plan, way, around);
            path(way, ceiling, longest, Math.min(road, longest), reach, path, lined);
            if (around != null && !ceiling) {
                surroundings =
                        Surroundings.plan(
                                around,
                                recipe.pieces(),
                                plan,
                                way,
                                path.size(),
                                (x, z) -> surface(x, z).filter(y -> !fluid(x, y - 1, z)),
                                reach);
            }
        } else if (way != null && shaft(recipe)) {
            up = up(way, reach);
            Around around = around(recipe, plan);
            if (up.isPresent() && around != null) {
                surroundings =
                        Surroundings.over(
                                around,
                                recipe.pieces(),
                                plan,
                                Ground.exit(way, up.get()),
                                Ground.head(way, up.get()),
                                (x, z) -> surface(x, z).filter(y -> !fluid(x, y - 1, z)),
                                reach);
            }
        }
        return new Setting(
                recipe.poi().purpose(),
                categories,
                site.width(),
                site.length(),
                ground,
                path,
                lined,
                up,
                Optional.empty(),
                Optional.empty(),
                surroundings,
                Ground.hatch(plan)
                        .flatMap(from ->
                                surface(from.x(), from.z())
                                        .filter(top ->
                                                top > from.y() && reach.test(from.x(), from.z()))
                                        .flatMap(top -> dry(from.x(), top, from.z()))));
    }

    /** In a lake the way out ends one block over the water, in lava nowhere. */
    private Optional<Integer> dry(int x, int top, int z) {
        var fluid = land.at(x, top - 1, z).getFluidState();
        if (fluid.isEmpty()) {
            return Optional.of(top);
        }
        return fluid.is(FluidTags.WATER) ? Optional.of(top + 1) : Optional.empty();
    }

    private static Around around(Recipe recipe, Plan plan) {
        return recipe.styles()
                .get(plan.theme().style())
                .outside()
                .flatMap(Exterior::around)
                .orElse(null);
    }

    private static boolean shaft(Recipe recipe) {
        var settings = recipe.poi().site().settings();
        return settings.has("shaft") && settings.get("shaft").getAsBoolean();
    }

    /** Down or up by a block at most each step, until it is where the land is. */
    private void path(
            Way way,
            boolean ceiling,
            int longest,
            int least,
            BiPredicate<Integer, Integer> reach,
            List<Integer> path,
            List<Integer> lined) {
        int feet = way.y();
        int met = 0;
        int sea = land.sea();
        // The land that is shaped around a large place is left behind first.
        int enough = longest > LONGEST ? 5 : 2;
        for (int away = 1; away <= longest && met < enough; away++) {
            int x = way.x(away, 0);
            int z = way.z(away, 0);
            // The end goes on for some blocks more.
            int beyond = away + Ground.TAIL;
            if (!reach.test(way.x(beyond, 0), way.z(beyond, 0))) {
                return;
            }
            Optional<Integer> ground = ceiling ? floor(x, z, feet) : surface(x, z);
            if (ground.isEmpty()) {
                // The void: the path stops before it.
                return;
            }
            // Level under the hood of the door, or there is no headroom to step up.
            if (away > 2) {
                feet += Integer.signum(ground.get() - feet);
            }
            path.add(feet);
            boolean wet = wet(x, z, feet);
            // Water and lava lie beside a path, not only on it, where the land is low.
            if (!wet && (ceiling || feet <= sea + 2)) {
                wet =
                        wet(way.x(away, -2), way.z(away, -2), feet)
                                || wet(way.x(away, 2), way.z(away, 2), feet);
            }
            if (wet) {
                lined.add(away - 1);
            }
            met = away >= SHORTEST && ground.get() == feet ? met + 1 : 0;
            if (away < least) {
                met = 0;
            }
        }
    }

    private Optional<Integer> up(Way way, BiPredicate<Integer, Integer> reach) {
        int x = way.x(Ground.SHAFT_AT, 0);
        int z = way.z(Ground.SHAFT_AT, 0);
        if (!reach.test(x, z)) {
            return Optional.empty();
        }
        // Dry land well above the door.
        return surface(x, z).filter(top -> top - way.y() >= 4 && !fluid(x, top - 1, z));
    }

    private boolean fluid(int x, int y, int z) {
        return !land.at(x, y, z).getFluidState().isEmpty();
    }

    private boolean wet(int x, int z, int feet) {
        for (int y = feet; y <= feet + 3; y++) {
            if (fluid(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /** The first y above everything in the column, water too; empty over the void. */
    private Optional<Integer> surface(int x, int z) {
        for (int y = land.top() - 1; y >= land.bottom(); y--) {
            if (!land.at(x, y, z).isAir()) {
                return Optional.of(y + 1);
            }
        }
        return Optional.empty();
    }

    /** Under a ceiling: the free spot above solid ground nearest to y, or else y, to tunnel. */
    private Optional<Integer> floor(int x, int z, int near) {
        for (int step = 0; step <= 8; step++) {
            for (int y : new int[] {near - step, near + step}) {
                BlockState below = land.at(x, y - 1, z);
                if (land.at(x, y, z).isAir()
                        && land.at(x, y + 1, z).isAir()
                        && !below.isAir()
                        && below.getFluidState().isEmpty()) {
                    return Optional.of(y);
                }
            }
        }
        return Optional.of(near);
    }
}
