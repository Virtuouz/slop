package io.github.virtuouz.slop.poi.locate;

import io.github.virtuouz.slop.core.impl.jobs.ServerJobs;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

/** With the Slop core installed, Slop POI's searches are its jobs. */
public final class CoreSearchesGameTest implements FabricGameTest {
    private record Asked(int number) {}

    @GameTest(template = EMPTY_STRUCTURE)
    public void searchesAreJobsOfTheCore(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Searches searches = Searches.create();
        helper.assertTrue(searches instanceof CoreSearches, "Not the core's: " + searches);
        List<Integer> answers = new ArrayList<>();
        searches.search(
                server,
                "asker",
                () -> true,
                () -> new Asked(1),
                (asked, cancel) -> asked.number(),
                answers::add,
                () -> {});
        searches.search(
                server,
                "asker",
                () -> true,
                () -> new Asked(2),
                (asked, cancel) -> cancel.unlessCancelled(asked::number),
                answers::add,
                () -> {});
        helper.succeedWhen(() -> {
            helper.assertTrue(answers.equals(List.of(2)), "Answers: " + answers);
            helper.assertTrue(
                    ServerJobs.counts().get("slop_poi/locate").dropped() == 1, "Not replaced");
        });
    }
}
