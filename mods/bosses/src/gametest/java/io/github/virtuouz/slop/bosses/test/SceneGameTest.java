package io.github.virtuouz.slop.bosses.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.memory.Signals;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneRun;
import io.github.virtuouz.slop.core.api.scene.SceneTimeline;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.api.scene.net.SceneClockMessage;
import io.github.virtuouz.slop.core.api.scene.net.SceneMessages;
import io.github.virtuouz.slop.core.api.scene.net.SceneStartMessage;
import io.github.virtuouz.slop.core.api.scene.net.SceneStopMessage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.phys.AABB;

/** Scenes, from the test data's files, with the players' own clocks run beside the server's. */
public final class SceneGameTest implements FabricGameTest {
    private static final ResourceLocation TRIAL = test("trial");
    private static final Map<ServerPlayer, Watcher> WATCHERS = new ConcurrentHashMap<>();

    static {
        SceneMessages.listen((player, message) -> {
            Watcher watcher = WATCHERS.get(player);
            if (watcher == null) {
                return;
            }
            if (message instanceof SceneStartMessage start) {
                var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                watcher.timeline =
                        new SceneTimeline(
                                SceneDefinition.CODEC.parse(ops, start.definition()).getOrThrow(),
                                start.clock(),
                                start.next(),
                                start.running());
                watcher.starts++;
            } else if (message instanceof SceneClockMessage clock) {
                watcher.timeline.sync(clock.clock(), clock.next(), clock.running());
            } else if (message instanceof SceneStopMessage stop) {
                watcher.stopped = true;
                watcher.completed = stop.completed();
            }
        });
    }

    /** What a player's game would do with the messages. */
    private static final class Watcher {
        SceneTimeline timeline;
        final List<String> seen = new ArrayList<>();
        final List<Integer> late = new ArrayList<>();
        int starts;
        boolean stopped;
        boolean completed;

        void tick() {
            if (timeline == null || stopped) {
                return;
            }
            for (SceneTimeline.Due due : timeline.due()) {
                seen.add(due.step().type().getPath());
                late.add(due.late());
            }
            timeline.tick();
        }
    }

    private static final List<String> TRIAL_STEPS =
            List.of("title", "shake", "sound", "place_entity", "animation", "wait", "title");

    private static ResourceLocation test(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_bosses_test", path);
    }

    private static ServerPlayer watcher(Scene scene, double x, double z) {
        ServerPlayer player = scene.player(x, z);
        // Out of reach of the boss the scene places.
        player.setGameMode(GameType.CREATIVE);
        WATCHERS.put(player, new Watcher());
        return player;
    }

    private static SceneRun play(Scene scene, ResourceLocation id) {
        return Scenes.play(scene.level, id, scene.spot(0, 0)).orElseThrow();
    }

    private static List<Boss> placed(Scene scene) {
        return scene.level.getEntitiesOfClass(Boss.class, new AABB(scene.floor).inflate(16));
    }

    private static void end(Scene scene) {
        Scenes.running(scene.level).stream()
                .filter(run -> run.origin().equals(scene.spot(0, 0)))
                .forEach(run -> Scenes.stop(scene.level, run));
        placed(scene).forEach(Boss::discard);
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void twoPlayersSeeTheSameOneJoiningLate(GameTestHelper helper) {
        Scene scene = new Scene(helper, 120);
        ServerPlayer first = watcher(scene, -2, 0);
        ServerPlayer[] second = new ServerPlayer[1];
        SceneRun run = play(scene, TRIAL);
        helper.onEachTick(() ->
                WATCHERS.forEach((player, watcher) -> {
                    if (player == first || player == second[0]) {
                        watcher.tick();
                    }
                }));
        scene.after(
                14,
                () -> {
                    scene.check(placed(scene).isEmpty(), "Nothing placed before its time");
                    scene.check(
                            WATCHERS.get(first).seen.equals(List.of("title", "shake")),
                            "Seen by now: " + WATCHERS.get(first).seen);
                });
        scene.after(
                30,
                () -> {
                    scene.check(placed(scene).size() == 1, "Placed: " + placed(scene));
                    second[0] = watcher(scene, 2, 4);
                });
        scene.after(
                47,
                () -> {
                    Watcher a = WATCHERS.get(first);
                    Watcher b = WATCHERS.get(second[0]);
                    scene.check(placed(scene).getFirst().animation().equals("weak"), "Animation");
                    scene.check(a.seen.equals(b.seen), "Same: " + a.seen + " and " + b.seen);
                    scene.check(
                            Math.abs(a.timeline.clock() - b.timeline.clock()) <= 1, "Same clock");
                    scene.near(b.timeline.clock(), run.clock(), 2, "The server's clock");
                    scene.check(a.late.getFirst() <= 1, "On time: " + a.late);
                    scene.near(b.late.getFirst(), 30, 3, "Late for the title");
                });
        // The first player stands within 4 blocks, so nothing is waited for.
        scene.after(
                110,
                () -> {
                    for (ServerPlayer player : List.of(first, second[0])) {
                        Watcher watcher = WATCHERS.get(player);
                        scene.check(
                                watcher.seen.equals(TRIAL_STEPS), "All, in order: " + watcher.seen);
                        scene.check(watcher.stopped && watcher.completed, "Told that it ended");
                    }
                    scene.check(run.isOver(), "Over");
                    scene.check(placed(scene).size() == 1, "A finished scene leaves its boss");
                    end(scene);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aWaitHoldsTheClockForEveryone(GameTestHelper helper) {
        Scene scene = new Scene(helper, 121);
        ServerPlayer player = watcher(scene, 12, 0);
        SceneRun run = play(scene, TRIAL);
        helper.onEachTick(() -> WATCHERS.get(player).tick());
        scene.after(
                90,
                () -> {
                    scene.check(
                            run.isHolding() && run.clock() == 60, "Held at 3 s: " + run.clock());
                    scene.check(WATCHERS.get(player).timeline.clock() == 60, "The player's too");
                    scene.check(WATCHERS.get(player).seen.size() == 6, "No further");
                    scene.move(player, scene.spot(1, 0));
                });
        scene.after(
                95,
                () -> {
                    scene.check(!run.isHolding() && run.clock() > 60, "Goes on: " + run.clock());
                    scene.move(player, scene.spot(12, 0));
                });
        // And a second time, with nobody coming: after its limit of 3 s it goes on by itself.
        SceneRun[] again = new SceneRun[1];
        scene.after(
                145,
                () -> {
                    scene.check(run.isOver(), "First run over");
                    placed(scene).forEach(Boss::discard);
                    again[0] = play(scene, TRIAL);
                });
        scene.after(230, () -> scene.check(again[0].isHolding(), "Still waiting"));
        scene.after(
                320,
                () -> {
                    scene.check(again[0].isOver(), "Over after the limit: " + again[0].clock());
                    end(scene);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aRestartGoesBackToTheSafeStepAndPlacesNothingTwice(GameTestHelper helper) {
        Scene scene = new Scene(helper, 122);
        ServerPlayer player = watcher(scene, 2, 2);
        SceneRun run = play(scene, TRIAL);
        SceneRun[] back = new SceneRun[1];
        helper.onEachTick(() -> WATCHERS.get(player).tick());
        scene.after(
                50,
                () -> {
                    back[0] = Scenes.reload(scene.level, run).orElseThrow();
                    scene.check(back[0].clock() == 20, "At the safe step: " + back[0].clock());
                    scene.check(
                            back[0].placed("star").equals(run.placed("star")), "Knows its boss");
                });
        scene.after(
                55,
                () -> {
                    scene.check(placed(scene).size() == 1, "Placed once: " + placed(scene));
                    scene.check(WATCHERS.get(player).starts == 2, "Told anew");
                });
        scene.after(
                130,
                () -> {
                    scene.check(back[0].isOver(), "Ran to its end");
                    scene.check(placed(scene).size() == 1, "Still once");
                    end(scene);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void aSceneThatEndsAtARestartCleansUp(GameTestHelper helper) {
        Scene scene = new Scene(helper, 123);
        watcher(scene, 2, 2);
        SceneDefinition ending =
                parse(
                        scene,
                        """
                        {"restart": "end", "steps": [
                          {"at": 0, "type": "slop_bosses:place_entity",
                           "entity": "slop_bosses:placeholder", "name": "star", "keep": "finished"},
                          {"at": 30, "type": "slop_bosses:title", "title": "Never"}]}
                        """);
        SceneRun run =
                Scenes.play(scene.level, test("ending"), ending, scene.spot(0, 0)).orElseThrow();
        scene.after(
                10,
                () -> {
                    scene.check(placed(scene).size() == 1, "Placed");
                    Scenes.reload(scene.level, run).orElseThrow();
                });
        scene.after(
                20,
                () -> {
                    scene.check(
                            Scenes.running(scene.level).stream()
                                    .noneMatch(other -> other.uuid().equals(run.uuid())),
                            "Ended");
                    scene.check(placed(scene).isEmpty(), "Its boss is removed");
                    end(scene);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void stoppedRefusedReplacedAndRemoved(GameTestHelper helper) {
        Scene scene = new Scene(helper, 124);
        ServerPlayer player = watcher(scene, 2, 2);
        SceneRun[] runs = {play(scene, TRIAL), null, null};
        scene.check(Scenes.play(scene.level, TRIAL, scene.spot(10, 0)).isEmpty(), "Place taken");
        scene.after(
                30,
                () -> {
                    scene.check(placed(scene).size() == 1, "Placed");
                    Scenes.stop(scene.level, runs[0]);
                });
        scene.after(
                32,
                () -> {
                    scene.check(placed(scene).isEmpty(), "Stopped: the boss goes");
                    scene.check(
                            WATCHERS.get(player).stopped && !WATCHERS.get(player).completed,
                            "Told");
                    runs[1] = play(scene, TRIAL);
                });
        scene.after(
                60,
                () -> {
                    placed(scene).forEach(Boss::discard);
                });
        scene.after(
                62,
                () -> {
                    scene.check(runs[1].isOver(), "The scene ends with its boss");
                    runs[1] = play(scene, TRIAL);
                    SceneDefinition pushy =
                            parse(
                                    scene,
                                    """
                                    {"if_busy": "replace",
                                     "steps": [{"at": 5, "type": "slop_bosses:title", "title": "Now me"}]}
                                    """);
                    runs[2] =
                            Scenes.play(scene.level, test("pushy"), pushy, scene.spot(0, 0))
                                    .orElseThrow();
                    scene.check(runs[1].isOver() && !runs[2].isOver(), "Replaced");
                    end(scene);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void withNobodyThereItPausesOrEndsAsTheFileSays(GameTestHelper helper) {
        Scene scene = new Scene(helper, 125);
        ServerPlayer player = watcher(scene, 2, 2);
        SceneRun run = play(scene, TRIAL);
        int[] at = new int[1];
        scene.after(10, () -> scene.leave(player));
        scene.after(15, () -> at[0] = run.clock());
        scene.after(
                40,
                () -> {
                    scene.check(run.isPaused() && run.clock() == at[0], "Paused: " + run.clock());
                    Scenes.stop(scene.level, run);
                    SceneDefinition brief =
                            parse(
                                    scene,
                                    """
                                    {"when_empty": "end",
                                     "steps": [{"at": 30, "type": "slop_bosses:title", "title": "Unseen"}]}
                                    """);
                    SceneRun other =
                            Scenes.play(scene.level, test("brief"), brief, scene.spot(0, 0))
                                    .orElseThrow();
                    scene.after(
                            45,
                            () -> {
                                scene.check(other.isOver(), "Ended");
                                end(scene);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void jumpingDoesWhatWasPassedOnce(GameTestHelper helper) {
        Scene scene = new Scene(helper, 126);
        ServerPlayer player = watcher(scene, 12, 0);
        SceneRun run = play(scene, TRIAL);
        helper.onEachTick(() -> WATCHERS.get(player).tick());
        scene.after(3, () -> Scenes.jump(run, 70));
        scene.after(
                6,
                () -> {
                    scene.check(placed(scene).size() == 1, "Placed by the jump");
                    scene.check(!run.isHolding() && run.clock() >= 70, "Nothing waited for");
                    scene.near(
                            WATCHERS.get(player).timeline.clock(),
                            run.clock(),
                            2,
                            "Player's clock");
                    Scenes.jump(run, 0);
                });
        scene.after(
                30,
                () -> {
                    scene.check(placed(scene).size() == 1, "Once, after jumping back too");
                    Scenes.jump(run, 500);
                });
        scene.after(
                33,
                () -> {
                    scene.check(run.isOver(), "Past its end");
                    scene.check(WATCHERS.get(player).completed, "And the player is told");
                    end(scene);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void aRestartWaitsForPlayersBeforeItEndsForWantOfThem(GameTestHelper helper) {
        Scene scene = new Scene(helper, 128);
        ServerPlayer player = watcher(scene, 2, 2);
        SceneDefinition brief =
                parse(
                        scene,
                        """
                        {"when_empty": "end",
                         "steps": [{"at": 30, "type": "slop_bosses:title", "title": "Later"}]}
                        """);
        SceneRun run =
                Scenes.play(scene.level, test("waiting"), brief, scene.spot(0, 0)).orElseThrow();
        SceneRun[] back = new SceneRun[1];
        scene.after(
                5,
                () -> {
                    scene.leave(player);
                    back[0] = Scenes.reload(scene.level, run).orElseThrow();
                });
        scene.after(
                20,
                () -> {
                    scene.check(!back[0].isOver() && back[0].isPaused(), "Waits for someone");
                    watcher(scene, 3, 3);
                });
        scene.after(
                25,
                () -> {
                    scene.check(!back[0].isPaused(), "Goes on");
                    end(scene);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void aBrokenFileFailsAloneAndSaysWhy(GameTestHelper helper) {
        helper.assertTrue(Scenes.definitions().containsKey(TRIAL), "The good one is there");
        helper.assertTrue(!Scenes.definitions().containsKey(test("broken")), "Broken left out");
        for (var wrong :
                Map.of(
                                "{\"steps\":[{\"at\":0,\"type\":\"a:b\"}]}",
                                "unknown step type a:b",
                                "{\"steps\":[]}",
                                "at least one step",
                                "{\"steps\":[{\"at\":0,\"type\":\"slop_bosses:animation\","
                                        + "\"animation\":\"x\",\"target\":\"who\"}]}",
                                "no earlier step places",
                                "{\"steps\":[{\"at\":0,\"type\":\"slop_bosses:sound\","
                                        + "\"sound\":\"a:b\"}]}",
                                "no sound called a:b")
                        .entrySet()) {
            var read =
                    SceneDefinition.CODEC.parse(
                            helper.getLevel()
                                    .registryAccess()
                                    .createSerializationContext(JsonOps.INSTANCE),
                            JsonParser.parseString(wrong.getKey()));
            helper.assertTrue(
                    read.isError()
                            && read.error().orElseThrow().message().contains(wrong.getValue()),
                    wrong.getValue() + ": " + read);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void theEndOfTheDragonFightStartsItsScenes(GameTestHelper helper) {
        Scene scene = new Scene(helper, 127);
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(scene.level);
        BlockPos middle = scene.floor.above();
        EndDragonFight fight =
                new EndDragonFight(
                        scene.level,
                        0,
                        new EndDragonFight.Data(
                                false,
                                false,
                                false,
                                false,
                                java.util.Optional.of(dragon.getUUID()),
                                java.util.Optional.empty(),
                                java.util.Optional.empty()),
                        middle);
        // A scene's gate may ask for the dragon, so it must be remembered before scenes start.
        ResourceLocation slain = ResourceLocation.withDefaultNamespace("slain/ender_dragon");
        Facts.world(scene.level.getServer()).clear(slain);
        List<Boolean> rememberedFirst = new ArrayList<>();
        AtomicBoolean listening = new AtomicBoolean(true);
        Signals.SENT.register((server, signal) -> {
            if (listening.get() && signal.values().containsValue("minecraft:ender_dragon")) {
                rememberedFirst.add(
                        Facts.world(server).happened(slain)
                                && Scenes.running(scene.level).stream()
                                        .noneMatch(run -> run.id().equals(test("island"))));
            }
        });
        fight.setDragonKilled(dragon);
        listening.set(false);
        scene.check(rememberedFirst.equals(List.of(true)), "Remembered first: " + rememberedFirst);
        List<SceneRun> started =
                Scenes.running(scene.level).stream()
                        .filter(run -> run.id().equals(test("island")))
                        .toList();
        scene.check(started.size() == 1, "Started: " + started);
        scene.near(started.getFirst().origin().x, middle.getX() + 0.5, 0, "In the middle");
        Scenes.stop(scene.level, started.getFirst());
        // Not the first dragon any more.
        fight.setDragonKilled(dragon);
        scene.check(
                Scenes.running(scene.level).stream()
                        .noneMatch(run -> run.id().equals(test("island"))),
                "Only after the first");
        scene.end();
    }

    private static SceneDefinition parse(Scene scene, String json) {
        return SceneDefinition.CODEC
                .parse(
                        scene.level.registryAccess().createSerializationContext(JsonOps.INSTANCE),
                        JsonParser.parseString(json))
                .getOrThrow();
    }
}
