package io.github.virtuouz.slop.poi.review;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.impl.PoiRegistries;
import io.github.virtuouz.slop.poi.planner.Checker;
import io.github.virtuouz.slop.poi.planner.Explain;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Review;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.world.PlanPiece;
import io.github.virtuouz.slop.poi.world.PoiStructure;
import io.github.virtuouz.slop.poi.world.PoiWorld;
import io.github.virtuouz.slop.poi.world.SavedPlace;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jetbrains.annotations.Nullable;

/**
 * What {@code explain} and {@code check} say. Planning for them happens on a thread of their own,
 * and the answer comes back to the server thread.
 */
final class Answers {
    /** More lines than this go to the log only; the chat keeps no more. */
    private static final int MOST_LINES = 90;

    /** For {@code check}, which takes long: behind everything the game has to do. */
    private static final ExecutorService THREAD =
            Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "Slop POI review");
                thread.setDaemon(true);
                thread.setPriority(Thread.MIN_PRIORITY);
                return thread;
            });

    /** Raised when a server stops, so that work for it is dropped. */
    private static volatile int generation;

    private static volatile boolean checking;

    /** Answers still being worked out. */
    private static final AtomicInteger PENDING = new AtomicInteger();

    private Answers() {}

    /** Whether an answer isn't on its way back to the server thread yet. */
    static boolean pending() {
        return PENDING.get() > 0;
    }

    static void register() {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> generation++);
    }

    /** Which room the sender is in and why. */
    static int here(CommandSourceStack source) {
        BlockPos pos = BlockPos.containing(source.getPosition());
        for (SavedPlace place : places(source, pos)) {
            BlockPos in = pos.subtract(place.origin());
            var here = Explain.at(place.plan(), new Pos(in.getX(), in.getY(), in.getZ()));
            if (here.isEmpty()) {
                continue;
            }
            Plan plan = place.plan();
            List<String> lines = new ArrayList<>();
            lines.add(
                    "A place of "
                            + plan.poi()
                            + " with seed "
                            + plan.seed()
                            + " ("
                            + plan.theme().style()
                            + ", "
                            + plan.theme().history()
                            + ").");
            if (here.get().spot().isPresent()) {
                Recipe recipe = SlopPoi.catalog().recipe(plan.poi()).orElse(null);
                lines.addAll(Explain.room(recipe, plan, here.get().spot().get()));
            } else {
                lines.add(here.get().words());
            }
            send(source, lines);
            return 1;
        }
        source.sendFailure(
                Component.literal(
                        "You are in no place. /slop_poi explain <poi> <seed> explains one without"
                                + " building it."));
        return 0;
    }

    /** Those put there by commands, the newest first, and those the world generated. */
    private static List<SavedPlace> places(CommandSourceStack source, BlockPos pos) {
        List<SavedPlace> places = new ArrayList<>(Placed.of(source.getLevel()).places()).reversed();
        for (StructureStart start :
                source.getLevel()
                        .structureManager()
                        .startsForStructure(
                                new ChunkPos(pos), found -> found instanceof PoiStructure)) {
            if (start.getPieces().get(0) instanceof PlanPiece piece && piece.saved() != null) {
                places.add(piece.saved());
            }
        }
        return places;
    }

    /** Why a seed gives the plan it does, or none. */
    static int seed(CommandSourceStack source, Recipe recipe, long seed, int mostHeight) {
        Planner planner = PoiWorld.planner();
        // Not behind a running check: one place is quick.
        later(
                source,
                Util.backgroundExecutor(),
                () -> {
                    List<String> reasons = new ArrayList<>();
                    RoomMap[] map = {RoomMap.EMPTY};
                    Planner.Result result =
                            planner.plan(
                                    recipe,
                                    Review.site(recipe, seed, mostHeight),
                                    seed,
                                    (why, reached) -> {
                                        reasons.add(why);
                                        map[0] = reached;
                                    });
                    List<String> lines = new ArrayList<>();
                    if (result.plan().isPresent()) {
                        lines.add(recipe.id() + " with seed " + seed + " has a plan.");
                        if (!reasons.isEmpty()) {
                            lines.add(
                                    "  Before it, "
                                            + reasons.size()
                                            + " attempts failed, the last with: "
                                            + reasons.get(reasons.size() - 1));
                        }
                        lines.addAll(Explain.plan(recipe, result.plan().get()));
                    } else {
                        lines.add(recipe.id() + " with seed " + seed + " has no plan.");
                        lines.addAll(Explain.failure(recipe, reasons, map[0]));
                    }
                    return lines;
                });
        return 1;
    }

    /** Reads the files' mistakes anew and tries every recipe with many seeds. */
    static int check(CommandSourceStack source, int plans) {
        if (checking) {
            source.sendFailure(Component.literal("A check is still running."));
            return 0;
        }
        checking = true;
        int started = generation;
        Planner planner = PoiWorld.planner();
        PoiRegistries.Read read = PoiRegistries.read(source.getServer());
        source.sendSuccess(
                () ->
                        Component.literal(
                                "Checking "
                                        + read.catalog().recipes().size()
                                        + " places with "
                                        + plans
                                        + " plans each."),
                true);
        later(
                source,
                THREAD,
                () -> {
                    try {
                        return Checker.check(
                                planner,
                                read.catalog(),
                                read.problems(),
                                plans,
                                () -> generation != started);
                    } finally {
                        checking = false;
                    }
                });
        return 1;
    }

    private static void later(
            CommandSourceStack source, Executor executor, Supplier<List<String>> work) {
        int started = generation;
        MinecraftServer server = source.getServer();
        PENDING.incrementAndGet();
        CompletableFuture.supplyAsync(work, executor)
                .whenComplete((lines, error) -> {
                    server.execute(() -> answer(source, started, lines, error));
                    PENDING.decrementAndGet();
                });
    }

    private static void answer(
            CommandSourceStack source,
            int started,
            @Nullable List<String> lines,
            @Nullable Throwable error) {
        if (generation != started) {
            return;
        }
        if (error != null) {
            SlopPoi.LOGGER.error("A review command failed", error);
            source.sendFailure(Component.literal("That failed, see the log."));
            return;
        }
        send(source, lines);
    }

    private static void send(CommandSourceStack source, List<String> lines) {
        if (lines.size() > MOST_LINES) {
            SlopPoi.LOGGER.info("The whole answer:\n{}", String.join("\n", lines));
        }
        lines.stream()
                .limit(MOST_LINES)
                .forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        if (lines.size() > MOST_LINES) {
            source.sendSuccess(
                    () ->
                            Component.literal(
                                    (lines.size() - MOST_LINES)
                                            + " more lines are in the server's log."),
                    false);
        }
    }
}
