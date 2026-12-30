package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.poi.BossSlots;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Review;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;

/** The optional Factions pack with both engines installed. */
public final class FrontierGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void campAndClashLoad(GameTestHelper h) {
        var event =
                EventBook.of(h.getLevel().getServer())
                        .definitions
                        .get(ResourceLocation.parse("slop_factions:clash"));
        h.assertTrue(event != null && event.quiet(), "No quiet clash");
        var id = ResourceLocation.parse("slop_factions:camp");
        var recipe = SlopPoi.catalog().recipe(id.toString()).orElseThrow();
        h.assertTrue(BossSlots.provided(id), "Missing squad provider");
        for (long seed = 0; seed < 10; seed++) {
            var result = Planner.standard().plan(recipe, Review.site(recipe, seed, 128), seed);
            h.assertTrue(
                    result.plan().isPresent(), "Camp seed " + seed + " failed " + result.reason());
            h.assertTrue(
                    result.plan().orElseThrow().markers().stream()
                            .anyMatch(m ->
                                    m.kind() == Marker.Kind.BOSS && m.id().equals(id.toString())),
                    "Missing post in camp " + seed);
        }
        h.succeed();
    }
}
