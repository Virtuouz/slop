package io.github.virtuouz.slop.poi.locate;

import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.poi.planner.data.Floors;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * That spots without hope are turned down for little, on the land of an ordinary world. What is
 * counted is the columns the generator is asked for, never time: the land of a seed is the same on
 * every machine.
 */
public final class SearchCostGameTest implements FabricGameTest {
    private static final long SEED = 297;
    private static final Size SMALL =
            new Size(new IntRange(7, 15), new IntRange(7, 15), new IntRange(10, 30));

    /** A place for a rare biome used to be judged everywhere before its biome was asked for. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiCost1", timeoutTicks = 6000)
    public void theWrongBiomeCostsNoColumn(GameTestHelper helper) {
        RealLand land = RealLand.overworld(helper.getLevel().getServer(), SEED);
        Poi desert = poi("slop_poi:surface", List.of("minecraft:desert"), SMALL, new JsonObject());
        int free = 0;
        for (int i = 0; i < 400; i++) {
            SiteFinder.Result result = SiteFinder.find(land.at(spot(i)), "test:a", desert);
            if (result.columns() == 0) {
                free++;
                helper.assertTrue(result.reason().equals("wrong biome"), result.reason());
            }
        }
        helper.assertTrue(free > 300, "Only " + free + " of 400 spots without a column");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiCost1", timeoutTicks = 6000)
    public void aBiomeOfAnotherDimensionIsNotLookedFor(GameTestHelper helper) {
        RealLand land = RealLand.overworld(helper.getLevel().getServer(), SEED);
        Poi poi = poi("slop_poi:surface", List.of("#minecraft:is_nether"), SMALL, new JsonObject());
        SiteFinder.Result result = SiteFinder.find(land.at(spot(0)), "test:a", poi);
        helper.assertTrue(
                result.columns() == 0 && result.refused().size() == 1, "Looked: " + result);
        helper.succeed();
    }

    /** Under a sea there is no way up, which four columns tell. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiCost1", timeoutTicks = 6000)
    public void aCryptUnderTheSeaCostsFourColumnsATry(GameTestHelper helper) {
        RealLand land = RealLand.overworld(helper.getLevel().getServer(), SEED);
        JsonObject shaft = new JsonObject();
        shaft.addProperty("shaft", true);
        Size large = new Size(new IntRange(25, 35), new IntRange(25, 35), new IntRange(12, 24));
        Poi crypt = poi("slop_poi:underground", List.of("#minecraft:is_ocean"), large, shaft);
        int seen = 0;
        for (int i = 0; i < 200; i++) {
            SiteFinder.Result result = SiteFinder.find(land.at(spot(i)), "test:a", crypt);
            if (result.refused().stream().filter("the way up ends in water"::equals).count() == 4) {
                seen++;
                helper.assertTrue(result.columns() <= 16, result.columns() + " columns");
            }
        }
        helper.assertTrue(seen > 20, "Only " + seen + " spots at sea");
        helper.succeed();
    }

    /** Four tries found room at 38 spots, and in the issue at none of the four looked at. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiCost2", timeoutTicks = 6000)
    public void aKeepInTheNetherHasRoomAtEveryThirdSpot(GameTestHelper helper) {
        RealLand land = RealLand.nether(helper.getLevel().getServer(), SEED);
        Size size = new Size(new IntRange(15, 21), new IntRange(15, 21), new IntRange(12, 24));
        Poi keep = poi("slop_poi:below_ceiling", List.of(), size, new JsonObject());
        int found = 0;
        for (int i = 0; i < 200; i++) {
            SiteFinder.Result result = SiteFinder.find(land.at(spot(i)), "test:a", keep);
            found += result.found().isPresent() ? 1 : 0;
        }
        helper.assertTrue(found >= 60, "Only at " + found + " of 200 spots");
        helper.succeed();
    }

    /** The whole search on ordinary ground, with the work it may take. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiCost2", timeoutTicks = 6000)
    public void aPlaceOnOrdinaryGroundIsNear(GameTestHelper helper) {
        RealLand land = RealLand.overworld(helper.getLevel().getServer(), SEED);
        for (int i = 0; i < 10; i++) {
            AtomicInteger spots = new AtomicInteger();
            long before = land.generator.columns.sum();
            Locate.Answer answer =
                    Locate.search(
                            land.input(
                                    land.structure("slop_poi:surface"),
                                    new BlockPos(20000 + 9000 * i, 64, 20000)),
                            SiteSurvey.upTo(spots, 100));
            long columns = land.generator.columns.sum() - before;
            helper.assertTrue(
                    answer != null && answer.found() != null, "Nothing in 100 spots, search " + i);
            helper.assertTrue(columns <= 500, columns + " columns, search " + i);
        }
        helper.succeed();
    }

    /** With no time at all, the game's command ends at the first spot and names ours. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiCost3", timeoutTicks = 6000)
    public void locateGivesUpAndNamesTheOtherCommand(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommandSourceStack source =
                server.createCommandSourceStack()
                        .withLevel(server.getLevel(Level.NETHER))
                        .withPosition(new Vec3(-60000, 64, 60000));
        long limit = ServerWait.limitNanos;
        String said = "";
        try {
            ServerWait.limitNanos = 0;
            server.getCommands()
                    .getDispatcher()
                    .execute("locate structure slop_poi:below_ceiling", source);
        } catch (CommandSyntaxException e) {
            said = e.getMessage();
        } finally {
            ServerWait.limitNanos = limit;
        }
        helper.assertTrue(
                said.contains("/slop_poi locate slop_poi:below_ceiling"), "Said: " + said);
        // Outside the command nothing is limited, chunks above all.
        ServerWait.check();
        helper.succeed();
    }

    private static ChunkPos spot(int i) {
        return new ChunkPos(100 + 24 * (i % 20), 100 + 24 * (i / 20));
    }

    private static Poi poi(String kind, List<String> biomes, Size size, JsonObject settings) {
        return new Poi(
                "test:purpose",
                List.of(),
                List.of(),
                new SiteRules(
                        kind,
                        biomes,
                        List.of(),
                        Optional.empty(),
                        Optional.empty(),
                        0,
                        0,
                        settings),
                size,
                1,
                Floors.DEFAULT);
    }
}
