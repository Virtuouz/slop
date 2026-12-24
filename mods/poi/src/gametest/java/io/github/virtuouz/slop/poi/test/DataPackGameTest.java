package io.github.virtuouz.slop.poi.test;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.impl.PoiRegistries;
import io.github.virtuouz.slop.poi.planner.Catalog;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryDataLoader;

/** The example files, and the broken ones next to them, as a real server reads them. */
public final class DataPackGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void exampleFilesMakeAPlan(GameTestHelper helper) {
        Recipe recipe = SlopPoi.catalog().recipe("slop_poi_test:watchtower").orElse(null);
        helper.assertTrue(recipe != null, "The example place is missing");
        helper.assertTrue(
                recipe.rooms()
                        .keySet()
                        .equals(
                                Set.of(
                                        "slop_poi_test:kennel",
                                        "slop_poi_test:lookout",
                                        "slop_poi_test:storeroom")),
                "Wrong rooms: " + recipe.rooms().keySet());
        helper.assertTrue(
                recipe.roomTags()
                        .getOrDefault("slop_poi_test:high", Set.of())
                        .contains("slop_poi_test:lookout"),
                "The room tag is missing: " + recipe.roomTags());
        Planner.Result result =
                Planner.standard()
                        .plan(
                                recipe,
                                new Site("slop_poi:surface", 20, 20, 40, Facing.SOUTH, List.of()),
                                1);
        helper.assertTrue(result.plan().isPresent(), result.reason());
        helper.assertTrue(
                result.plan().get().map().spots().stream()
                        .allMatch(spot -> spot.room().isPresent()),
                "A spot has no room");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void brokenFilesAreNamedAndLeftOut(GameTestHelper helper) {
        List<String> problems =
                PoiRegistries.read(helper.getLevel().getServer()).problems().stream()
                        .map(Catalog.Problem::describe)
                        .toList();
        expect(helper, problems, "room/broken_field.json is left out: unknown field: cuont");
        expect(helper, problems, "room/broken_syntax.json is left out: not valid JSON");
        expect(
                helper,
                problems,
                "style/broken_block.json is left out: blocks.wall: there is no block"
                        + " minecraft:no_such_block");
        helper.assertTrue(problems.size() == 3, "More is wrong than meant: " + problems);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void playersGetNoneOfTheFiles(GameTestHelper helper) {
        List<RegistryDataLoader.RegistryData<?>> synced =
                RegistryDataLoader.SYNCHRONIZED_REGISTRIES;
        helper.assertTrue(
                synced.stream()
                        .noneMatch(data ->
                                data.key().location().getNamespace().equals(SlopPoi.MOD_ID)),
                "A registry is synced");
        helper.assertTrue(
                RegistrySynchronization.networkedRegistries(
                                helper.getLevel().getServer().registries())
                        .noneMatch(entry ->
                                entry.key().location().getNamespace().equals(SlopPoi.MOD_ID)),
                "A registry is sent");
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, List<String> problems, String part) {
        helper.assertTrue(
                problems.stream()
                        .anyMatch(line -> line.startsWith("data/slop_poi_test/slop_poi/" + part)),
                "Not reported: " + part + " in " + problems);
    }
}
