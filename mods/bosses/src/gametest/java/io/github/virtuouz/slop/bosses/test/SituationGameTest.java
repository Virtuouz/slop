package io.github.virtuouz.slop.bosses.test;

import static io.github.virtuouz.slop.bosses.test.TrialAttacks.log;

import io.github.virtuouz.slop.bosses.attack.Attacks;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** What bosses see of the situation, and what comes at a share of their health. */
public final class SituationGameTest implements FabricGameTest {
    private static final int READY = Scene.ARRIVED;
    private static final String PLAIN = "{'kind': 'slop_bosses:trial/plain', 'weight': ";

    private static ServerPlayer sturdy(Scene scene, double x, double z) {
        ServerPlayer player = scene.player(x, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        return player;
    }

    /** What began, in order. */
    private static List<String> begun(Boss boss) {
        return log(boss).stream()
                .filter(line -> line.contains(" begins "))
                .map(line -> line.substring(0, line.indexOf(' ')))
                .toList();
    }

    private static void began(Scene scene, Boss boss, String... expected) {
        scene.check(
                begun(boss).equals(List.of(expected)),
                "Expected " + List.of(expected) + ", but was " + log(boss));
    }

    /** One attack that asks for all of these, each with the settings behind its name. */
    private static String asks(String... measures) {
        StringBuilder considers = new StringBuilder();
        for (String one : measures) {
            String name = one.replaceFirst(",.*", "");
            considers
                    .append(considers.isEmpty() ? "" : ", ")
                    .append(
                            "'"
                                    + name
                                    + "': {"
                                    + one.substring(name.length()).replaceFirst(",", ""))
                    .append(one.equals(name) ? "" : ", ")
                    .append("'from': 0, 'to': 1, 'weight': [1, 1]}");
        }
        return "{'phases': {'1': {'pause_seconds': 1}}, 'attacks': {'a': "
                + PLAIN
                + "1, 'considers': {"
                + considers
                + "}}}}";
    }

    private static void sees(Scene scene, Boss boss, String... expected) {
        String line = boss.attacks().describe().get(1);
        for (String one : expected) {
            scene.check(line.contains("(" + one + ")"), "Expected " + one + " in " + line);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aBossSeesWhatGoesOnAroundIt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 440);
        ServerPlayer front = sturdy(scene, 0, 5);
        ServerPlayer beside = sturdy(scene, 2, 5);
        ServerPlayer hidden = sturdy(scene, 0, 18);
        ServerPlayer fallen = sturdy(scene, 1, 5);
        TrialAttacks.DOWN.add(fallen.getUUID());
        BlockPos.betweenClosed(scene.floor.offset(-24, 1, 12), scene.floor.offset(24, 12, 12))
                .forEach(pos ->
                        scene.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        Boss boss = scene.still("placeholder", 0, 0);
        TrialAttacks.give(
                boss,
                asks(
                        "distance",
                        "angle",
                        "health",
                        "players",
                        "near,'radius': 7",
                        "together,'radius': 3",
                        "weakest",
                        "hiding",
                        "healing,'seconds': 1",
                        "shooting,'seconds': 1",
                        "down",
                        "own_health",
                        "followers_lost",
                        "space,'reach': 24"));
        // Those it doesn't see aren't noticed, but whoever hurts it is in the fight.
        scene.after(
                READY,
                () -> {
                    scene.hit(boss, hidden, 0.1F);
                    for (int i = 0; i < 3; i++) {
                        scene.hit(boss, front, 1);
                    }
                    boss.setHealth(boss.getMaxHealth() / 2);
                    beside.setHealth(250);
                });
        scene.after(
                READY + 20,
                () -> {
                    scene.check(boss.getTarget() == front, "It turns to the one before it");
                    sees(
                            scene,
                            boss,
                            "distance 5",
                            "angle 0",
                            "health 1",
                            "players 3",
                            "near 2",
                            "together 2",
                            "weakest 0.25",
                            "hiding 1",
                            "healing 0",
                            "shooting 0",
                            "down 1",
                            "own_health 0.5",
                            "followers_lost 0");
                    String line = boss.attacks().describe().get(1);
                    double space =
                            Double.parseDouble(line.replaceAll(".*\\(space ([0-9.]+)\\).*", "$1"));
                    // Three of eight ways end at the wall: at 12, and twice at 17 blocks.
                    scene.near(space, (5 * 24 + 12 + 2 * 17) / (8 * 24.0), 0.03, "Space");
                    beside.setItemInHand(
                            InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE));
                    beside.startUsingItem(InteractionHand.MAIN_HAND);
                    Arrow arrow = EntityType.ARROW.create(scene.level);
                    arrow.setOwner(front);
                    boss.invulnerableTime = 0;
                    boss.hurt(scene.level.damageSources().arrow(arrow, front), 1);
                    boss.followers().defeat(1);
                });
        scene.after(
                READY + 32,
                () -> {
                    sees(scene, boss, "healing 1", "shooting 1", "followers_lost 1");
                    beside.stopUsingItem();
                });
        scene.after(
                READY + 75,
                () -> {
                    sees(scene, boss, "healing 0", "shooting 0");
                    TrialAttacks.DOWN.remove(fallen.getUUID());
                    sees(scene, boss, "down 0", "together 3");
                    BlockPos.betweenClosed(
                                    scene.floor.offset(-24, 1, 12), scene.floor.offset(24, 12, 12))
                            .forEach(pos ->
                                    scene.level.setBlockAndUpdate(
                                            pos, Blocks.AIR.defaultBlockState()));
                    scene.end();
                });
    }

    /** Neither while an attack goes on, nor in the pause. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void itLooksAroundOnlyToChoose(GameTestHelper helper) {
        Scene scene = new Scene(helper, 441);
        sturdy(scene, 0, 8);
        Boss boss = scene.boss("placeholder", 0, 0);
        // Two that take turns, and both ask the same.
        String one = asks("count,'measure': 'slop_bosses:trial/count'");
        String attack = one.substring(one.indexOf("{'kind'"), one.length() - 2);
        TrialAttacks.give(boss, one.replace("'attacks': {", "'attacks': {'b': " + attack + ", "));
        scene.after(
                240,
                () -> {
                    int chosen = begun(boss).size();
                    scene.check(chosen >= 3, "It attacks: " + log(boss));
                    scene.near(
                            TrialAttacks.COUNTED.get(boss.getUUID()),
                            chosen,
                            0,
                            "Measured once for each");
                    scene.end();
                });
    }

    private static final String MOMENTS =
            "'landmarks': {'last': {'at': 0.3, 'attack': 'z'},"
                    + " 'first': {'at': 0.9, 'attack': 'x'},"
                    + " 'second': {'at': 0.5, 'calls': 'slop_bosses:trial/note'}},"
                    + " 'attacks': {'a': "
                    + PLAIN
                    + "1}, 'x': "
                    + PLAIN
                    + "0}, 'z': "
                    + PLAIN
                    + "0}}}";

    /** One blow from whole to a tenth, in the middle of an attack. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 600)
    public void aGreatBlowSkipsNoLandmark(GameTestHelper helper) {
        Scene scene = new Scene(helper, 442);
        sturdy(scene, 0, 8);
        Boss boss = scene.boss("placeholder", 0, 0);
        Attacks attacks =
                TrialAttacks.give(
                        boss,
                        "{'phases': {'1': {'pause_seconds': 9}, '2': {'starts_at': 0.01}},"
                                + MOMENTS);
        boolean[] struck = new boolean[1];
        helper.onEachTick(() -> {
            if (!struck[0] && attacks.running().contains("a")) {
                struck[0] = true;
                boss.setHealth(boss.getMaxHealth() / 10);
            }
        });
        scene.after(
                330,
                () -> {
                    // The call finds a way the second time, and meanwhile the next one comes.
                    began(scene, boss, "a", "x", "called", "z", "called");
                    List<String> log = log(boss);
                    scene.check(
                            log.indexOf("a WHOLE 20") > 0
                                    && log.indexOf("a WHOLE 20") < log.indexOf("x begins 0"),
                            "It waits for the running one: " + log);
                    scene.check(
                            attacks.describe().contains("landmark last at 30 %, z: came"),
                            "It is told: " + attacks.describe());
                    scene.check(boss.phase() == 0, "The file says when phases begin");
                    scene.end();
                });
    }

    /** What has come doesn't come again, and what is still to come does. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 600)
    public void landmarksOutlastARestart(GameTestHelper helper) {
        Scene scene = new Scene(helper, 443);
        sturdy(scene, 0, 8);
        String rules =
                "{'phases': {'1': {'pause_seconds': 60}, '2': {'starts_at': 0.01}},"
                        + MOMENTS.replace("trial/plain", "trial/tough");
        Boss boss = scene.boss("placeholder", 0, 0);
        TrialAttacks.give(boss, rules);
        Boss[] back = new Boss[1];
        scene.after(READY + 5, () -> boss.setHealth(boss.getMaxHealth() * 0.2F));
        boolean[] done = new boolean[1];
        helper.onEachTick(() -> {
            if (!done[0] && begun(boss).contains("x")) {
                done[0] = true;
                CompoundTag saved = new CompoundTag();
                boss.saveWithoutId(saved);
                boss.discard();
                Boss loaded = Bosses.type("placeholder").create(scene.level);
                TrialAttacks.give(loaded, rules);
                loaded.load(saved);
                log(loaded).clear();
                // Healed since: those it had reached still come.
                loaded.setHealth(loaded.getMaxHealth() * 0.95F);
                scene.keep(loaded);
                scene.level.addFreshEntity(loaded);
                back[0] = loaded;
            }
        });
        scene.after(
                READY + 240,
                () -> {
                    scene.check(back[0] != null, "It was loaded again: " + log(boss));
                    began(scene, back[0], "called", "z", "called");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 600)
    public void anyNumberOfPhasesAnywhere(GameTestHelper helper) {
        Scene scene = new Scene(helper, 444);
        sturdy(scene, 0, 8);
        Boss boss = scene.boss("placeholder", 0, 0);
        TrialAttacks.give(
                boss,
                "{'phases': {'1': {'pause_seconds': 60}, '2': {'starts_at': 0.8},"
                        + " '3': {'starts_at': 0.5}, '4': {'starts_at': 0.4},"
                        + " '5': {'starts_at': 0.1}},"
                        + " 'landmarks': {'cut': {'at': 0.7, 'attack': 'x'}},"
                        + " 'attacks': {'a': "
                        + PLAIN
                        + "1, 'to_phase': 4}, 'b': "
                        + PLAIN
                        + "1, 'from_phase': 'last'}, 'x': "
                        + PLAIN
                        + "0, 'settings': {'hit': 10, 'free': 60, 'end': 60}}}}");
        scene.after(READY + 5, () -> boss.setHealth(boss.getMaxHealth() * 0.65F));
        scene.after(
                READY + 60,
                () -> {
                    scene.check(boss.phase() == 1, "In the second: " + boss.phase());
                    scene.check(boss.attacks().running().contains("x"), "Its moment");
                    boss.setHealth(boss.getMaxHealth() * 0.3F);
                });
        scene.after(
                READY + 62, () -> scene.check(boss.phase() == 3, "Two at once: " + boss.phase()));
        scene.after(
                READY + 200,
                () -> {
                    List<String> log = log(boss);
                    scene.check(
                            log.stream().filter("x begins 0"::equals).count() == 2
                                    && log.contains("x WHOLE 60"),
                            "A new phase cut it off, so it comes again: " + log);
                    boss.setHealth(boss.getMaxHealth() * 0.05F);
                });
        scene.after(
                READY + 205,
                () -> {
                    scene.check(boss.phase() == 4, "The last");
                    List<String> now = boss.attacks().describe();
                    scene.check(now.get(1).equals("a: not in this phase"), "As it is: " + now);
                    scene.check(now.get(2).startsWith("b: weight 1"), "The last one's: " + now);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aLandmarkPlaysAScene(GameTestHelper helper) {
        Scene scene = new Scene(helper, 445);
        sturdy(scene, 0, 8);
        Boss boss = scene.boss("placeholder", 0, 0);
        TrialAttacks.give(
                boss,
                "{'phases': {'1': {'pause_seconds': 0}, '2': {'starts_at': 0.01}},"
                        + " 'landmarks': {'sky': {'at': 1, 'calls': 'scene', 'settings': {"
                        + "'scene': 'slop_bosses_test:trial', 'hold_seconds': 5}}},"
                        + " 'attacks': {'a': "
                        + PLAIN
                        + "1}}}");
        long[] played = new long[1];
        long[] began = new long[1];
        helper.onEachTick(() -> {
            var here =
                    Scenes.running(scene.level).stream()
                            .filter(run -> run.origin().closerThan(scene.spot(0, 0), 24))
                            .toList();
            if (played[0] == 0 && !here.isEmpty()) {
                played[0] = scene.level.getGameTime();
            }
            if (began[0] == 0 && !begun(boss).isEmpty()) {
                began[0] = scene.level.getGameTime();
            }
        });
        scene.after(
                260,
                () -> {
                    scene.check(played[0] > 0, "The scene plays");
                    scene.near(began[0] - played[0], 100, 2, "It holds back meanwhile");
                    Scenes.running(scene.level).stream()
                            .filter(run -> run.origin().closerThan(scene.spot(0, 0), 24))
                            .forEach(run -> Scenes.stop(scene.level, run));
                    scene.end();
                });
    }
}
