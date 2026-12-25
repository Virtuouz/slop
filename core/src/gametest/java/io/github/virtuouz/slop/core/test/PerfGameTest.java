package io.github.virtuouz.slop.core.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.core.impl.perf.PerfCommand;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import io.github.virtuouz.slop.core.impl.perf.Snapshot;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/**
 * Measuring, checked by what it counts and never by how long anything takes. It is switched on for
 * the whole server, so the tests share a batch of their own and none lasts into another tick unless
 * it says so.
 */
public final class PerfGameTest implements FabricGameTest {
    private static final Perf.Part OUTER = Perf.part("slop_core", "test outer");
    private static final Perf.Part INNER = Perf.part("slop_core", "test inner");

    @GameTest(template = EMPTY_STRUCTURE, batch = "perf")
    public void workCountsForThePartThatDoesIt(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Recorder.start(server);
        AABB box = new AABB(helper.absolutePos(net.minecraft.core.BlockPos.ZERO)).inflate(2);
        OUTER.enter();
        INNER.enter();
        helper.getLevel().getEntities((Entity) null, box, entity -> true);
        INNER.exit();
        INNER.enter();
        INNER.exit();
        OUTER.count(Perf.Work.PATHS, 7);
        OUTER.exit();
        Snapshot shot = Recorder.snapshot();
        Recorder.stop();

        Snapshot.Part outer = shot.part("slop_core", "test outer");
        Snapshot.Part inner = shot.part("slop_core", "test inner");
        helper.assertTrue(outer.calls() == 1 && inner.calls() == 2, "calls");
        helper.assertTrue(inner.work(Perf.Work.ENTITY_SEARCHES) == 1, "the inner part searched");
        helper.assertTrue(outer.work(Perf.Work.ENTITY_SEARCHES) == 0, "the outer one didn't");
        helper.assertTrue(outer.work(Perf.Work.PATHS) == 7, "counted by hand");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "perf")
    public void nothingIsMeasuredWhileOff(GameTestHelper helper) {
        Recorder.start(helper.getLevel().getServer());
        Recorder.stop();
        OUTER.enter();
        OUTER.count(Perf.Work.PATHS, 1);
        OUTER.exit();
        helper.assertTrue(Recorder.snapshot().parts().isEmpty(), "something was measured");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "perf")
    public void switchingOnOrOffInsideAPartDoesNoHarm(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        OUTER.enter();
        Recorder.start(server);
        OUTER.exit();
        helper.assertTrue(Recorder.snapshot().part("slop_core", "test outer").calls() == 0, "half");
        OUTER.enter();
        Recorder.stop();
        OUTER.exit();
        Recorder.start(server);
        INNER.enter();
        INNER.exit();
        helper.assertTrue(
                Recorder.snapshot().part("slop_core", "test inner").calls() == 1, "after");
        Recorder.stop();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "perf")
    public void modsWithoutTheCoreReachTheSameParts(GameTestHelper helper) {
        @SuppressWarnings("unchecked")
        BiConsumer<String, Boolean> parts =
                (BiConsumer<String, Boolean>)
                        FabricLoader.getInstance().getObjectShare().get("slop_core:perf");
        Recorder.start(helper.getLevel().getServer());
        parts.accept("slop_other/shared", true);
        parts.accept("slop_other/shared", false);
        helper.assertTrue(Recorder.snapshot().part("slop_other", "shared").calls() == 1, "calls");
        Recorder.stop();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "perf_command", timeoutTicks = 100)
    public void theCommandMeasuresTicksAndReports(GameTestHelper helper)
            throws CommandSyntaxException {
        run(helper, "slop perf start");
        helper.runAtTickTime(
                10,
                () -> {
                    int ticks = Recorder.snapshot().ticks();
                    helper.assertTrue(ticks >= 5, "only " + ticks + " ticks");
                    try {
                        helper.assertTrue(run(helper, "slop perf report") == 1, "no report");
                        run(helper, "slop perf stop");
                    } catch (CommandSyntaxException e) {
                        throw new AssertionError(e);
                    }
                    helper.assertTrue(!Perf.isOn(), "still on");
                    helper.assertTrue(
                            PerfCommand.folder().toFile().list().length > 0, "no file written");
                    helper.succeed();
                });
    }

    private static int run(GameTestHelper helper, String command) throws CommandSyntaxException {
        MinecraftServer server = helper.getLevel().getServer();
        return server.getCommands()
                .getDispatcher()
                .execute(command, server.createCommandSourceStack());
    }
}
