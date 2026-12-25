package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.jobs.Jobs;
import io.github.virtuouz.slop.core.api.jobs.Snapshot;
import io.github.virtuouz.slop.core.api.jobs.Wanted;
import io.github.virtuouz.slop.core.impl.jobs.ServerJobs;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** Jobs on a running server. How they queue and stop is in the unit tests. */
public final class JobsGameTest implements FabricGameTest {
    private record Number(int value) implements Snapshot {}

    private record Holding(Object held) implements Snapshot {}

    private record Outer(Holding inner) implements Snapshot {}

    @GameTest(template = EMPTY_STRUCTURE, batch = "jobs")
    public void theThreeStepsRunWhereTheyShould(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Thread main = Thread.currentThread();
        List<String> steps = new ArrayList<>();
        Jobs.job("slop_core", "steps")
                .copy(() -> {
                    steps.add("copy on server " + (Thread.currentThread() == main));
                    return new Number(6);
                })
                .calculate((number, cancel) -> {
                    // The server itself may not be captured here.
                    boolean away = Thread.currentThread() != main;
                    return number.value() * 7 + " away " + away;
                })
                .apply(result -> steps.add(result + ", applied " + server.isSameThread()))
                .submit(server);
        helper.succeedWhen(() ->
                helper.assertTrue(
                        steps.equals(List.of("copy on server true", "42 away true, applied true")),
                        "steps: " + steps));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "jobs")
    @SuppressWarnings("removal") // the only mock player that is on the player list
    public void aResultForSomethingGoneIsDropped(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Entity entity = helper.spawn(EntityType.ARMOR_STAND, BlockPos.ZERO);
        AtomicInteger applied = new AtomicInteger();
        Jobs.job("slop_core", "gone")
                .wanted(Wanted.alive(entity))
                .copy(() -> new Number(1))
                .calculate((number, cancel) -> number)
                .apply(number -> applied.addAndGet(100))
                .submit(server);
        entity.discard();
        // A chunk nothing ever loaded.
        boolean taken =
                Jobs.job("slop_core", "gone")
                        .wanted(Wanted.loaded(helper.getLevel(), new ChunkPos(9000, 9000)))
                        .copy(() -> new Number(1))
                        .calculate((number, cancel) -> number)
                        .apply(number -> applied.addAndGet(100))
                        .submit(server);
        helper.assertTrue(!taken, "taken for a chunk that isn't loaded");
        var player = helper.makeMockServerPlayerInLevel();
        Jobs.job("slop_core", "gone")
                .wanted(Wanted.online(player))
                .copy(() -> new Number(1))
                .calculate((number, cancel) -> number)
                .apply(number -> applied.addAndGet(100))
                .submit(server);
        server.getPlayerList().remove(player);
        // Submitted last, so that the others are over once this one is applied.
        Jobs.job("slop_core", "gone")
                .wanted(
                        Wanted.loaded(
                                helper.getLevel(), new ChunkPos(helper.absolutePos(BlockPos.ZERO))))
                .copy(() -> new Number(1))
                .calculate((number, cancel) -> number)
                .apply(number -> applied.addAndGet(number.value()))
                .submit(server);
        helper.succeedWhen(() -> {
            helper.assertTrue(applied.get() == 1, "applied: " + applied.get());
            helper.assertTrue(
                    ServerJobs.counts().get("slop_core/gone").dropped() == 3, "not three dropped");
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "jobs")
    public void theWorldCantBeHandedToTheCalculation(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Level level = helper.getLevel();
        refused(
                helper,
                () ->
                        Jobs.job("slop_core", "world")
                                .copy(() -> new Number(1))
                                .calculate((number, cancel) -> level.getGameTime())
                                .apply(time -> {})
                                .submit(server));
        refused(
                helper,
                () ->
                        Jobs.job("slop_core", "world")
                                .copy(() -> new Outer(new Holding(level)))
                                .calculate((outer, cancel) -> outer)
                                .apply(outer -> {})
                                .submit(server));
        helper.succeed();
    }

    private static void refused(GameTestHelper helper, Runnable submit) {
        try {
            submit.run();
        } catch (IllegalArgumentException e) {
            helper.assertTrue(e.getMessage().contains("LevelReader"), e.getMessage());
            return;
        }
        helper.fail("a level was taken");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "jobs_perf", timeoutTicks = 200)
    public void perfShowsTheJobsAndTheirTime(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Recorder.start(server);
        AtomicInteger applied = new AtomicInteger();
        AtomicInteger told = new AtomicInteger();
        Jobs.job("slop_core", "measured")
                .copy(() -> new Number(1))
                .calculate((number, cancel) -> number)
                .apply(number -> applied.incrementAndGet())
                .submit(server);
        Jobs.job("slop_core", "measured")
                .failed(told::incrementAndGet)
                .copy(() -> new Number(1))
                .calculate((number, cancel) -> {
                    throw new IllegalStateException("A test of a failing job");
                })
                .apply(number -> applied.incrementAndGet())
                .submit(server);
        helper.succeedWhen(() -> {
            helper.assertTrue(applied.get() == 1 && told.get() == 1, "not over");
            var part = Recorder.snapshot().part("slop_core", "job: measured");
            // Two copies, two calculations, one apply.
            helper.assertTrue(part.calls() == 5, "calls: " + part.calls());
            var counts = ServerJobs.counts().get("slop_core/measured");
            helper.assertTrue(counts.done() == 1 && counts.failed() == 1, counts.toString());
            server.getCommands()
                    .performPrefixedCommand(server.createCommandSourceStack(), "slop perf report");
            Recorder.stop();
        });
    }
}
