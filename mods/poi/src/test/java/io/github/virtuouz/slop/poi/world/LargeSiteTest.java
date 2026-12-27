package io.github.virtuouz.slop.poi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.poi.planner.PartsTest;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.site.Relief;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import io.github.virtuouz.slop.poi.world.outside.Setting;
import io.github.virtuouz.slop.poi.world.outside.Surveyor;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The test castle in the Nether that the game's generator foretells. */
class LargeSiteTest {
    private static final long SEED = 1;
    private static final LevelHeightAccessor HEIGHTS = LevelHeightAccessor.create(0, 256);
    private static final int SPOTS = 6;

    private static NoiseBasedChunkGenerator nether;
    private static RandomState random;

    @BeforeAll
    static void load() {
        PartsTest.load();
        HolderLookup.Provider game = VanillaRegistries.createLookup();
        nether =
                new NoiseBasedChunkGenerator(
                        MultiNoiseBiomeSource.createFromPreset(
                                game.lookupOrThrow(
                                                Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                                        .getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER)),
                        game.lookupOrThrow(Registries.NOISE_SETTINGS)
                                .getOrThrow(NoiseGeneratorSettings.NETHER));
        random = RandomState.create(game.asGetterLookup(), NoiseGeneratorSettings.NETHER, SEED);
    }

    private static SiteFinder.Result find(int spot, Predicate<BoundingBox> taken) {
        var request =
                new SiteFinder.Request(
                        nether,
                        HEIGHTS,
                        random,
                        new ChunkPos(300 + 40 * spot, 100),
                        SEED,
                        RegistryAccess.EMPTY,
                        null,
                        taken);
        return SiteFinder.find(request, PartsTest.recipe("castle"));
    }

    @Test
    void theSearchIsBoundedAndRepeats() {
        int found = 0;
        for (int spot = 0; spot < SPOTS; spot++) {
            SiteFinder.Result result = find(spot, box -> false);
            assertTrue(result.columns() <= 400, "columns " + result.columns());
            assertEquals(result, find(spot, box -> false));
            if (result.found().isPresent()) {
                found++;
                Site site = result.found().get().site();
                BlockPos origin = result.found().get().origin();
                ChunkPos start = new ChunkPos(300 + 40 * spot, 100);
                int rim = result.found().get().relief().orElseThrow().rim();
                int out = Relief.widest(rim, true) + Relief.SEALED;
                // The game builds 8 chunks out from the start, and the land around counts too.
                assertTrue(origin.getX() - out >= (start.x - 8) * 16);
                assertTrue(origin.getZ() - out >= (start.z - 8) * 16);
                assertTrue(origin.getX() + site.width() + out <= (start.x + 9) * 16);
                assertTrue(origin.getZ() + site.length() + out <= (start.z + 9) * 16);
            }
        }
        assertTrue(found > 0, "no castle at any of " + SPOTS + " spots");
    }

    @Test
    void whatIsTakenIsLeftAlone() {
        for (int spot = 0; spot < SPOTS; spot++) {
            SiteFinder.Result free = find(spot, box -> false);
            if (free.found().isEmpty()) {
                continue;
            }
            SiteFinder.Result all = find(spot, box -> true);
            assertTrue(all.found().isEmpty());
            assertTrue(all.refused().contains("another structure stands there"));
            // With only the first spot taken, it goes elsewhere or nowhere.
            BlockPos first = free.found().get().origin();
            Optional<SiteFinder.Found> other = find(spot, box -> box.isInside(first)).found();
            assertTrue(other.isEmpty() || !other.get().origin().equals(first));
        }
    }

    @Test
    void chunksDontDependOnEachOther() {
        Recipe recipe = PartsTest.recipe("castle");
        SiteFinder.Found found = null;
        for (int spot = 0; found == null && spot < SPOTS; spot++) {
            found = find(spot, box -> false).found().orElse(null);
        }
        Plan plan = Planner.standard().plan(recipe, found.site(), SEED).plan().orElseThrow();
        BlockPos floor = found.origin().below();
        Setting setting =
                Surveyor.survey(
                        Surveyor.of(nether, HEIGHTS, random, floor),
                        recipe,
                        found.site(),
                        plan,
                        found.relief(),
                        (x, z) -> true);
        Prepared place =
                Prepared.of(
                        new SavedPlace(
                                floor,
                                plan,
                                recipe.styles().get(plan.theme().style()),
                                recipe.histories().get(plan.theme().history()),
                                Optional.of(setting)));
        int[] whole = new int[SIDE * SIDE * HEIGHT];
        PoiWorld.BUILDER.build(place, new Drawn(-32, -32, 175, 175, whole));
        int[] pieces = new int[whole.length];
        for (int x = 160; x >= -32; x -= 16) {
            for (int z = -32; z < 176; z += 16) {
                PoiWorld.BUILDER.build(place, new Drawn(x, z, x + 15, z + 15, pieces));
            }
        }
        long drawn = Arrays.stream(whole).filter(block -> block != 0).count();
        assertTrue(drawn > 100000, "only " + drawn + " blocks");
        int different = Arrays.mismatch(whole, pieces);
        assertEquals(-1, different, () -> "first at " + Drawn.at(different));
    }

    /** Blocks from -32 to 175 in x and z, and from -{@link #DEPTH} up. */
    private static final int SIDE = 208;

    private static final int DEPTH = 80;
    private static final int HEIGHT = 280;

    /** What was done to each block, in order, as one number: as text it would fill the memory. */
    private record Drawn(int minX, int minZ, int maxX, int maxZ, int[] done) implements Canvas {
        private void note(int x, int y, int z, Object... what) {
            if (x >= minX && x <= maxX && z >= minZ && z <= maxZ) {
                int at = ((y + DEPTH) * SIDE + z + 32) * SIDE + x + 32;
                done[at] = 31 * done[at] + Arrays.hashCode(what);
            }
        }

        static BlockPos at(int index) {
            return new BlockPos(
                    index % SIDE - 32, index / SIDE / SIDE - DEPTH, index / SIDE % SIDE - 32);
        }

        @Override
        public void set(int x, int y, int z, BlockState state) {
            note(x, y, z, state);
        }

        @Override
        public void clear(int x, int y, int z) {
            note(x, y, z, "clear");
        }

        @Override
        public void carve(int x, int y, int z) {
            note(x, y, z, "carve");
        }

        @Override
        public void fill(int x, int y, int z, BlockState state) {
            note(x, y, z, "fill", state);
        }

        @Override
        public void seal(int x, int y, int z, BlockState state) {
            note(x, y, z, "seal", state);
        }

        @Override
        public void chest(int x, int y, int z, Direction facing, String lootTable) {
            note(x, y, z, facing, lootTable);
        }

        @Override
        public void mob(int x, int y, int z, Direction facing, String type) {
            note(x, y, z, facing, type);
        }
    }
}
