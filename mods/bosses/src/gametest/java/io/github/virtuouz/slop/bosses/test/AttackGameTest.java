package io.github.virtuouz.slop.bosses.test;

import static io.github.virtuouz.slop.bosses.test.TrialAttacks.log;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Attacks;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.core.api.config.ConfigReload;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;

/** The engine for attacks, with attacks that only write down what happens to them. */
public final class AttackGameTest implements FabricGameTest {
    private static final int READY = Scene.ARRIVED;

    /** One plain attack and nothing else. */
    private static final String ONE =
            "{'phases': {'1': {'pause_seconds': 1}},"
                    + " 'attacks': {'a': {'kind': 'slop_bosses:trial/plain', 'weight': 1}}}";

    private static ServerPlayer sturdy(Scene scene, double x, double z) {
        ServerPlayer player = scene.player(x, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        return player;
    }

    private static int marks(Scene scene) {
        return scene.level
                .getEntitiesOfClass(AttackEffect.class, new AABB(scene.floor).inflate(40))
                .size();
    }

    private static void same(Scene scene, List<String> actual, String... expected) {
        scene.check(
                actual.equals(List.of(expected)),
                "Expected " + List.of(expected) + ", but was " + actual);
    }

    /** What began, in order. */
    private static List<String> begun(Boss boss) {
        return log(boss).stream()
                .filter(line -> line.contains(" begins "))
                .map(line -> line.substring(0, line.indexOf(' ')))
                .toList();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void anAttackWarnsHitsAndCleansUp(GameTestHelper helper) {
        Scene scene = new Scene(helper, 420);
        Boss boss = scene.still("placeholder", 0, 0);
        Attacks attacks = TrialAttacks.give(boss, ONE);
        scene.after(
                READY,
                () -> {
                    scene.check(attacks.cast("a") == null, "It begins");
                    scene.check(attacks.cast("a") != null, "But not twice");
                    scene.check(attacks.cast("b") != null, "Nor one it doesn't have");
                });
        scene.after(
                READY + 30,
                () -> {
                    same(
                            scene,
                            log(boss),
                            "a begins 0",
                            "a warns 5",
                            "a hits 10",
                            "a WHOLE 20",
                            "a undone first 20",
                            "a undone 20");
                    scene.near(marks(scene), 1, 0, "What it showed stays its own time");
                    scene.check(attacks.running().isEmpty(), "Nothing goes on");
                    scene.end();
                });
    }

    /** Whoever brings it down, and however it goes. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void whateverBreaksAnAttackOffUndoesIt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 421);
        ServerPlayer player = sturdy(scene, 0, 12);
        Boss weak = scene.still("placeholder", -12, 0);
        Boss dead = scene.still("placeholder", 0, 0);
        Boss gone = scene.still("placeholder", 12, 0);
        for (Boss boss : List.of(weak, dead, gone)) {
            TrialAttacks.give(boss, ONE);
        }
        scene.after(READY, () -> List.of(weak, dead, gone).forEach(one -> one.attacks().cast("a")));
        scene.after(
                READY + 7,
                () -> {
                    scene.near(marks(scene), 3, 0, "Three marks");
                    weak.expose(20);
                    scene.hit(dead, player, 1_000_000);
                    gone.discard();
                    for (Boss boss : List.of(weak, dead, gone)) {
                        List<String> log = log(boss);
                        String ending = boss == weak ? "WEAK" : boss == dead ? "DIED" : "UNLOADED";
                        String at = log.get(2).substring(log.get(2).lastIndexOf(' '));
                        same(
                                scene,
                                log,
                                "a begins 0",
                                "a warns 5",
                                "a " + ending + at,
                                "a undone first" + at,
                                "a undone" + at);
                    }
                    scene.check(weak.attacks().cast("a") != null, "Weak, it can't attack");
                });
        scene.after(
                READY + 9,
                () -> {
                    scene.near(marks(scene), 0, 0, "No mark is left");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void someGoOnThroughAWeakState(GameTestHelper helper) {
        Scene scene = new Scene(helper, 422);
        Boss boss = scene.still("placeholder", 0, 0);
        Attacks attacks = TrialAttacks.give(boss, ONE.replace("trial/plain", "trial/tough"));
        scene.after(
                READY,
                () -> {
                    attacks.cast("a");
                    scene.check(!attacks.staggers(), "Nor does a full bar bring it down");
                });
        scene.after(READY + 7, () -> boss.expose(40));
        scene.after(
                READY + 25,
                () -> {
                    scene.check(log(boss).contains("a WHOLE 20"), "It ended whole: " + log(boss));
                    scene.check(attacks.staggers(), "Afterwards it does");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void theyTakeTurnsWithAPause(GameTestHelper helper) {
        Scene scene = new Scene(helper, 423);
        sturdy(scene, 0, 8);
        Boss boss = scene.boss("placeholder", 0, 0);
        Attacks attacks =
                TrialAttacks.give(
                        boss,
                        """
                        {'phases': {'1': {'pause_seconds': 1}}, 'attacks': {
                          'no': {'kind': 'slop_bosses:trial/plain', 'weight': 9,
                            'settings': {'refuses': true}},
                          'a': {'kind': 'slop_bosses:trial/plain', 'weight': 1},
                          'b': {'kind': 'slop_bosses:trial/plain', 'weight': 1}}}
                        """);
        long[] began = new long[3];
        for (int i = 1; i < 260; i++) {
            scene.after(
                    i,
                    () -> {
                        int count = begun(boss).size();
                        if (count > 0 && count <= 3 && began[count - 1] == 0) {
                            began[count - 1] = scene.level.getGameTime();
                        }
                    });
        }
        scene.after(
                260,
                () -> {
                    scene.check(began[2] > 0, "Three of them: " + log(boss));
                    same(scene, begun(boss).subList(0, 3), "a", "b", "a");
                    // 20 of the attack, and 20 of the pause.
                    scene.near(began[1] - began[0], 40, 1, "From one to the next");
                    scene.near(began[2] - began[1], 40, 1, "And again");
                    scene.check(
                            attacks.why().getFirst().contains("chosen"),
                            "It says why: " + attacks.why());
                    scene.check(
                            log(boss).contains("no undone 0"),
                            "What couldn't begin is undone: " + log(boss));
                    scene.end();
                });
    }

    /** Whenever it notices someone after there was nobody, there is time before the first one. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 700)
    public void aFightNeverBeginsWithAnAttack(GameTestHelper helper) {
        Scene scene = new Scene(helper, 424);
        Boss boss = scene.boss("placeholder", 0, 0);
        TrialAttacks.give(
                boss,
                "{'first_pause_seconds': 3, " + ONE.substring(1).replace("': 1}},", "': 0}},"));
        ServerPlayer first = sturdy(scene, 0, 8);
        long[] noticed = new long[2];
        long[] began = new long[2];
        int[] fight = new int[1];
        int[] before = new int[1];
        for (int i = 1; i < 460; i++) {
            scene.after(
                    i,
                    () -> {
                        int now = fight[0];
                        if (noticed[now] == 0 && boss.getTarget() != null) {
                            noticed[now] = scene.level.getGameTime();
                        }
                        if (began[now] == 0 && begun(boss).size() > before[0]) {
                            began[now] = scene.level.getGameTime();
                        }
                    });
        }
        // Longer than its pause of none, but it doesn't have to have given up.
        scene.after(
                220,
                () -> {
                    scene.check(began[0] > 0, "It attacked");
                    scene.leave(first);
                });
        scene.after(
                280,
                () -> {
                    scene.check(boss.getTarget() == null, "Nobody is there");
                    before[0] = begun(boss).size();
                    fight[0] = 1;
                    sturdy(scene, 0, 8);
                });
        scene.after(
                460,
                () -> {
                    for (int i = 0; i < 2; i++) {
                        scene.check(noticed[i] > 0 && began[i] > 0, "Noticed and attacked " + i);
                        scene.near(began[i] - noticed[i], 60, 2, "The time to get ready " + i);
                    }
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theSecondOfAPairComesWhenTheFirstLetsGo(GameTestHelper helper) {
        Scene scene = new Scene(helper, 425);
        sturdy(scene, 0, 8);
        Boss boss = scene.boss("placeholder", 0, 0);
        Attacks attacks =
                TrialAttacks.give(
                        boss,
                        """
                        {'phases': {'1': {'pause_seconds': 9, 'at_once': 2}}, 'attacks': {
                          'a': {'kind': 'slop_bosses:trial/plain', 'weight': 0,
                            'settings': {'free': 20, 'end': 100}},
                          'b': {'kind': 'slop_bosses:trial/plain', 'weight': 0}},
                         'pairs': {'ab': {'first': 'a', 'then': 'b', 'gap_seconds': 0.5,
                           'weight': 1}}}
                        """);
        boolean[] both = new boolean[1];
        int[] age = {-1, -1};
        for (int i = 1; i < 240; i++) {
            int now = i;
            scene.after(
                    i,
                    () -> {
                        both[0] |= attacks.running().equals(List.of("a", "b"));
                        for (int which = 0; which < 2; which++) {
                            if (age[which] < 0 && begun(boss).size() > which) {
                                age[which] = now;
                            }
                        }
                    });
        }
        scene.after(
                240,
                () -> {
                    same(scene, begun(boss), "a", "b");
                    scene.check(both[0], "The first was still there");
                    scene.near(age[1] - age[0], 30, 1, "Free after 20, and 10 more");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void whatNeverEndsIsBrokenOff(GameTestHelper helper) {
        Scene scene = new Scene(helper, 426);
        Boss boss = scene.still("placeholder", 0, 0);
        Attacks attacks =
                TrialAttacks.give(
                        boss,
                        """
                        {'phases': {'1': {'pause_seconds': 1}}, 'attacks': {'a': {
                          'kind': 'slop_bosses:trial/short', 'weight': 1,
                          'settings': {'free': 1000, 'end': 0}}}}
                        """);
        scene.after(READY, () -> attacks.cast("a"));
        scene.after(
                READY + 60,
                () -> {
                    scene.check(log(boss).contains("a STOPPED 50"), "Stopped: " + log(boss));
                    scene.check(attacks.running().isEmpty(), "Nothing goes on");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aRestartForgetsTheAttackButNotTheRest(GameTestHelper helper) {
        Scene scene = new Scene(helper, 427);
        String rules =
                """
                {'phases': {'1': {'pause_seconds': 5, 'at_once': 2}}, 'attacks': {
                  'a': {'kind': 'slop_bosses:trial/plain', 'weight': 1, 'cooldown_seconds': 8},
                  'b': {'kind': 'slop_bosses:trial/again', 'weight': 1,
                    'settings': {'free': 0, 'end': 0}}}}
                """;
        sturdy(scene, 0, 8);
        Boss boss = scene.still("placeholder", 0, 0);
        TrialAttacks.give(boss, rules);
        CompoundTag saved = new CompoundTag();
        Boss[] back = new Boss[1];
        scene.after(
                READY,
                () -> {
                    scene.check(boss.attacks().cast("b") == null, "The lasting one");
                    scene.check(boss.attacks().cast("a") == null, "And one beside it");
                    boss.loop("walk");
                });
        scene.after(
                READY + 7,
                () -> {
                    boss.saveWithoutId(saved);
                    boss.discard();
                    log(boss).clear();
                });
        scene.after(
                READY + 10,
                () -> {
                    Boss loaded = Bosses.type("placeholder").create(scene.level);
                    TrialAttacks.give(loaded, rules);
                    loaded.load(saved);
                    loaded.setNoAi(true);
                    scene.keep(loaded);
                    scene.level.addFreshEntity(loaded);
                    back[0] = loaded;
                });
        scene.after(
                READY + 13,
                () -> {
                    List<String> log = log(back[0]);
                    scene.check(
                            log.size() > 1 && log.getFirst().startsWith("b goes on from "),
                            "The lasting one goes on: " + log);
                    same(scene, back[0].attacks().running(), "b");
                    scene.check(back[0].loop().isEmpty(), "Its pose is put right");
                    List<String> now = back[0].attacks().describe();
                    scene.check(now.getFirst().contains("pause 4."), "The pause: " + now);
                    scene.check(now.get(1).contains("cooldown, 8 s"), "The cooldown: " + now);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void whatAnAttackShowsCanBeStruck(GameTestHelper helper) {
        Scene scene = new Scene(helper, 428);
        ServerPlayer player = sturdy(scene, 3, 0);
        Boss boss = scene.still("placeholder", 0, 0);
        TrialAttacks.give(boss, ONE);
        int[] struck = new int[1];
        scene.after(
                READY,
                () -> {
                    boss.attacks().cast("a");
                    AttackEffect mark =
                            scene.level
                                    .getEntitiesOfClass(
                                            AttackEffect.class, new AABB(scene.floor).inflate(40))
                                    .getFirst();
                    scene.check(!mark.isPickable(), "By itself it is only a picture");
                    mark.hittable(
                            2,
                            3,
                            (effect, source, amount) -> {
                                struck[0]++;
                                effect.breakUp(1, 3);
                                return true;
                            });
                    mark.moveTo(scene.spot(8, 0));
                    scene.near(mark.getBoundingBox().getYsize(), 3, 0.01, "Its height");
                    scene.check(
                            AttackEffect.between(
                                            scene.level,
                                            scene.spot(8, -9).add(0, 1, 0),
                                            scene.spot(8, 9).add(0, 1, 0),
                                            TrialAttacks.MARK)
                                    != null,
                            "It is in the way");
                    scene.check(
                            AttackEffect.between(
                                            scene.level,
                                            scene.spot(4, -9),
                                            scene.spot(4, 9),
                                            TrialAttacks.MARK)
                                    == null,
                            "Only where it is");
                    scene.check(
                            !mark.hurt(scene.level.damageSources().mobAttack(boss), 5),
                            "Its boss doesn't hit it");
                    player.attack(mark);
                    scene.near(struck[0], 1, 0, "A blow does");
                    scene.check(mark.stage() == 1, "Its painter shows it breaking");
                    scene.check(!mark.isPickable(), "Nothing more to strike");
                });
        scene.after(
                READY + 5,
                () -> {
                    scene.near(marks(scene), 0, 0, "And it is gone");
                    scene.end();
                });
    }

    /** The owner's files: a mistake is told, and only that file is left out. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void mistakesInTheOwnersFilesAreTold(GameTestHelper helper) {
        Scene scene = new Scene(helper, 429);
        ServerPlayer operator = scene.player(0, 0);
        ServerPlayer guest = scene.player(2, 0);
        PlayerList everyone = scene.level.getServer().getPlayerList();
        // By itself the test server gives operators no rights at all.
        everyone.getOps().add(new ServerOpListEntry(operator.getGameProfile(), 2, false));
        Path folder = FabricLoader.getInstance().getConfigDir().resolve("slop_bosses/fights");
        Path unknown = folder.resolve("nobody.json");
        Path wrong = folder.resolve("trial.json");
        try {
            Files.createDirectories(folder);
            Files.writeString(unknown, "{}");
            Files.writeString(wrong, "{\"attacks\": {\"a\": {\"wieght\": 1}}}");
            reload(scene);
            String all = String.join("\n", FightFiles.mistakes());
            Files.delete(unknown);
            Files.delete(wrong);
            reload(scene);
            everyone.deop(operator.getGameProfile());
            String told = String.join("\n", scene.heard(operator));
            scene.check(told.contains("attacks.a.wieght is not a setting"), "Told: " + told);
            scene.check(told.contains("fights/nobody.json"), "Told: " + told);
            scene.check(
                    scene.heard(guest).stream().noneMatch(line -> line.contains("nobody.json")),
                    "Nobody else is told");
            scene.check(all.contains("fights/nobody.json: there is no fight"), all);
            scene.check(all.contains("attacks.a.wieght is not a setting"), all);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        scene.check(FightFiles.mistakes().isEmpty(), "All is well: " + FightFiles.mistakes());
        scene.end();
    }

    /** Weak or not, the first attack comes as long after the arrival. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void steadyPausesRunOnThroughAWeakState(GameTestHelper helper) {
        Scene scene = new Scene(helper, 431);
        sturdy(scene, 0, 8);
        Boss weak = scene.boss("placeholder", -8, 0);
        Boss other = scene.boss("placeholder", 8, 0);
        for (Boss boss : List.of(weak, other)) {
            TrialAttacks.give(
                    boss,
                    ONE.replaceFirst("\\{", "{'steady_pauses': true, 'first_pause_seconds': 5, "));
        }
        scene.after(READY, () -> scene.check(weak.expose(40), "Weak"));
        long[] began = new long[2];
        helper.onEachTick(() -> {
            for (int i = 0; i < 2; i++) {
                if (began[i] == 0 && !begun(i == 0 ? weak : other).isEmpty()) {
                    began[i] = scene.level.getGameTime();
                }
            }
        });
        scene.after(
                READY + 60,
                () -> scene.check(began[0] == 0 && began[1] == 0, "Not before the first pause"));
        scene.after(
                READY + 120,
                () -> {
                    scene.check(began[1] > 0, "It begins");
                    scene.near(began[0], began[1], 0, "The weak one at the same time");
                    scene.end();
                });
    }

    /** One finds no way to begin, and the other steps in and rests for both. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aSharedCooldownCountsFromTheStart(GameTestHelper helper) {
        Scene scene = new Scene(helper, 432);
        sturdy(scene, 0, 8);
        Boss boss = scene.boss("placeholder", 0, 0);
        TrialAttacks.give(
                boss,
                "{'steady_pauses': true, 'phases': {'1': {'pause_seconds': 1}}, 'attacks': {"
                        + "'a': {'kind': 'slop_bosses:trial/plain', 'first': true,"
                        + " 'retry_seconds': 0, 'settings': {'refuses': true}},"
                        + "'b': {'kind': 'slop_bosses:trial/plain', 'first': true,"
                        + " 'cooldown_seconds': 2, 'cooldown_from': 'start',"
                        + " 'cooldown_with': 'a'},"
                        + "'c': {'kind': 'slop_bosses:trial/plain', 'weight': 1,"
                        + " 'range': [90, 99]}}}");
        List<Long> began = new ArrayList<>();
        helper.onEachTick(() -> {
            if (begun(boss).size() > began.size()) {
                began.add(scene.level.getGameTime());
            }
        });
        scene.after(
                READY + 130,
                () -> {
                    scene.check(began.size() >= 3, "Again and again: " + began);
                    for (int i = 1; i < began.size(); i++) {
                        scene.near(began.get(i) - began.get(i - 1), 40, 0, "From its start");
                    }
                    long asked = log(boss).stream().filter("a undone 0"::equals).count();
                    scene.near(asked, began.size(), 0, "The other is only asked after the rest");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void oneThatOverlapsBeginsBesideItsLeftovers(GameTestHelper helper) {
        Scene scene = new Scene(helper, 433);
        Boss boss = scene.still("placeholder", 0, 0);
        Attacks attacks =
                TrialAttacks.give(
                        boss,
                        "{'phases': {'1': {'pause_seconds': 1}}, 'attacks': {"
                                + "'a': {'kind': 'slop_bosses:trial/twice', 'weight': 1,"
                                + " 'settings': {'free': 5, 'end': 100}}}}");
        scene.after(READY, () -> scene.check(attacks.cast("a") == null, "It begins"));
        scene.after(
                READY + 2, () -> scene.check(attacks.cast("a") != null, "Not while it is busy"));
        scene.after(
                READY + 10,
                () -> {
                    scene.check(attacks.cast("a") == null, "But once it is free");
                    same(scene, attacks.running(), "a", "a");
                    scene.end();
                });
    }

    /** What an owner set before a boss had a file lies over the packs. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void olderSettingsStillCount(GameTestHelper helper) {
        Scene scene = new Scene(helper, 434);
        Boss boss = scene.still("placeholder", 0, 0);
        boss.useAttacks(TrialAttacks.FIGHT);
        JsonObject all =
                JsonParser.parseString("{\"a\": {\"settings\": {\"hit\": 3}}}").getAsJsonObject();
        TrialAttacks.OLDER.add("attacks", all);
        reload(scene);
        List<String> with = boss.attacks().settings("a");
        TrialAttacks.OLDER.remove("attacks");
        reload(scene);
        scene.check(
                with.contains("attacks.a.settings.hit = 3 (an older config)"), "Counts: " + with);
        scene.check(
                boss.attacks().settings("a").stream().noneMatch(line -> line.contains("older")),
                "Until it is gone");
        scene.end();
    }

    /** A file in a data pack. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 100)
    public void aBossHasWhatTheFilesSay(GameTestHelper helper) {
        Scene scene = new Scene(helper, 430);
        Boss boss = scene.still("placeholder", 0, 0);
        boss.useAttacks(TrialAttacks.FIGHT);
        same(scene, boss.attacks().names(), "a");
        scene.check(
                boss.attacks().settings("a").getFirst().contains("trial.json in"),
                "Where a number is from: " + boss.attacks().settings("a"));
        scene.after(
                READY,
                () -> {
                    scene.check(boss.attacks().cast("a") == null, "It has that attack");
                    scene.end();
                });
    }

    private static void reload(Scene scene) {
        ConfigReload.EVENT.invoker().reloaded(scene.level.getServer().createCommandSourceStack());
    }
}
