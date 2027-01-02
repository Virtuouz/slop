package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * In how many of some spots of each biome that a family wants it finds land, and why not in the
 * others. Only looks at the land and makes no chunk. It checks nothing and only runs when asked:
 *
 * <pre>./gradlew :mods:places:runGameTest -PplaceShare=40 -PplaceShareOf=deep_mine,tollhouse</pre>
 */
public final class SiteShareTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_places_test");
    private static final int SPOTS =
            Integer.parseInt("0" + System.getProperty("slop.places.share"));
    private static final List<String> OF =
            List.of(System.getProperty("slop.places.shareOf", "").split(","));

    /** How many chunks between two spots that are looked at, and how many of them along a side. */
    private static final int APART = 9;

    private static final int SIDE = 260;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 24000, batch = "slopPlacesShare")
    public void shareOfSpots(GameTestHelper helper) {
        if (SPOTS > 0) {
            ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
            SlopPoi.catalog().recipes().values().stream()
                    .filter(recipe -> recipe.id().startsWith("slop_places:"))
                    .filter(recipe -> OF.stream().anyMatch(recipe.id()::contains))
                    .forEach(recipe -> look(level, recipe));
        }
        helper.succeed();
    }

    private static void look(ServerLevel level, Recipe recipe) {
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        List<Holder<Biome>> wanted = new ArrayList<>();
        for (String id : recipe.poi().site().biomes()) {
            if (id.startsWith("#")) {
                biomes.getTag(
                                TagKey.create(
                                        Registries.BIOME, ResourceLocation.parse(id.substring(1))))
                        .ifPresent(tag -> tag.forEach(wanted::add));
            } else {
                biomes.getHolder(ResourceLocation.parse(id)).ifPresent(wanted::add);
            }
        }
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        var random = source.randomState();
        Map<String, List<ChunkPos>> spots = new TreeMap<>();
        for (int i = 0; i < SIDE * SIDE; i++) {
            ChunkPos at = new ChunkPos(APART * (i % SIDE) - 700, APART * (i / SIDE) - 700);
            Holder<Biome> here =
                    generator
                            .getBiomeSource()
                            .getNoiseBiome(
                                    QuartPos.fromBlock(at.getMiddleBlockX()),
                                    QuartPos.fromBlock(90),
                                    QuartPos.fromBlock(at.getMiddleBlockZ()),
                                    random.sampler());
            if (wanted.contains(here)) {
                List<ChunkPos> some =
                        spots.computeIfAbsent(here.getRegisteredName(), key -> new ArrayList<>());
                if (some.size() < SPOTS) {
                    some.add(at);
                }
            }
        }
        int all = 0;
        int good = 0;
        for (var biome : spots.entrySet()) {
            int found = 0;
            Map<String, Integer> refused = new TreeMap<>();
            for (ChunkPos at : biome.getValue()) {
                SiteFinder.Result result =
                        SiteFinder.find(
                                new SiteFinder.Request(
                                        generator,
                                        level,
                                        random,
                                        at,
                                        level.getSeed(),
                                        level.registryAccess(),
                                        null),
                                recipe);
                if (result.found().isPresent()) {
                    found++;
                } else {
                    refused.merge(result.reason().replaceAll("-?\\d+", "#"), 1, Integer::sum);
                }
            }
            all += biome.getValue().size();
            good += found;
            LOGGER.info(
                    "SHARE {} in {}: {} of {} spots, others {}",
                    recipe.id(),
                    biome.getKey(),
                    found,
                    biome.getValue().size(),
                    refused);
        }
        LOGGER.info("SHARE {} in all its biomes: {} of {} spots", recipe.id(), good, all);
    }
}
