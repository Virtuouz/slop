package io.github.virtuouz.slop.bosses.test;

import static io.github.virtuouz.slop.bosses.test.TrialAttacks.log;

import io.github.virtuouz.slop.bosses.attack.Attacks;
import io.github.virtuouz.slop.bosses.attack.MoveAttack;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Attacks that are moves of the combat engine, without that engine: a plain blow takes their place.
 * With it they are tested in the testbed. Also a full stagger bar that waits for the attack.
 */
public final class MoveAttackGameTest implements FabricGameTest {
    private static final int READY = Scene.ARRIVED;
    private static final float HEALTH = 1000;

    private static ServerPlayer sturdy(Scene scene, double x, double z) {
        ServerPlayer player = scene.player(x, z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
        player.setHealth(HEALTH);
        return player;
    }

    /** How often a boss's weapon hit each player. The followers of the placeholder strike too. */
    private static final Map<UUID, Integer> HITS = new HashMap<>();

    static {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((hurt, source, before, taken, blocked) -> {
            if (source.is(ResourceKey.create(Registries.DAMAGE_TYPE, MoveAttack.DAMAGE))) {
                HITS.merge(hurt.getUUID(), 1, Integer::sum);
            }
        });
    }

    private static int hits(ServerPlayer player) {
        return HITS.getOrDefault(player.getUUID(), 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aPlainBlowTakesTheirPlace(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4790);
        ServerPlayer front = sturdy(scene, 0, 3);
        ServerPlayer behind = sturdy(scene, 0, -4);
        ServerPlayer far = sturdy(scene, 0, 9);
        Boss boss = scene.still("placeholder", 0, 0);
        Attacks attacks =
                TrialAttacks.give(
                        boss,
                        "{'phases': {'1': {'pause_seconds': 60}}, 'attacks': {'a': {'kind':"
                                + " 'slop_bosses:move', 'weight': 1, 'settings': {'damage': 10,"
                                + " 'strokes': [{'plain': {'ticks': 30, 'hits': [12], 'reach': 5}},"
                                + " {'plain': {'ticks': 20, 'hits': [8], 'reach': 5}}]}}}}");
        scene.after(
                READY + 10,
                () -> {
                    boss.setTarget(front);
                    scene.check(attacks.cast("a") == null, "It begins");
                });
        scene.after(
                READY + 20,
                () -> scene.check(hits(front) == 0, "It strikes too early: " + hits(front)));
        scene.after(
                READY + 30,
                () -> scene.check(hits(front) == 1, "It strikes " + hits(front) + " times"));
        scene.after(
                READY + 55,
                () -> {
                    scene.check(hits(front) == 2, "Its second stroke doesn't strike");
                    scene.check(hits(behind) == 0, "It strikes behind itself");
                    scene.check(hits(far) == 0, "It strikes too far");
                });
        scene.after(
                READY + 62,
                () -> {
                    scene.check(attacks.running().isEmpty(), "It doesn't end");
                    scene.end();
                });
    }

    /** A boss whose file asks for it ends its attack first, and then nothing new begins. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void aFullBarWaitsForTheAttack(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4791);
        ServerPlayer player = sturdy(scene, 0, 8);
        Boss boss = scene.boss("placeholder", 0, 0);
        Attacks attacks =
                TrialAttacks.give(
                        boss,
                        "{'kneels': 'after_attack', 'phases': {'1': {'pause_seconds': 0}},"
                                + " 'first_pause_seconds': 600, 'attacks': {'a': {'kind':"
                                + " 'slop_bosses:trial/plain', 'weight': 1}}}");
        scene.after(
                READY + 10,
                () -> {
                    boss.setTarget(player);
                    scene.check(attacks.cast("a") == null, "It begins");
                });
        scene.after(READY + 15, () -> Stagger.target(boss).orElseThrow().onFull(boss));
        scene.after(
                READY + 25,
                () -> {
                    scene.check(!boss.isWeak(), "It falls in the middle of its attack");
                    scene.check(boss.isBroughtDown(), "It forgot the full bar");
                });
        scene.after(
                READY + 35,
                () -> {
                    scene.check(boss.isWeak(), "It never falls");
                    List<String> log = log(boss);
                    scene.check(log.contains("a hits 10"), "Its attack was broken off: " + log);
                    scene.check(
                            log.stream().filter(line -> line.startsWith("a begins")).count() == 1,
                            "It begins another: " + log);
                    scene.end();
                });
    }

    /** Whoever is too far for everything it has doesn't stop it either. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 600)
    public void anArcherOutOfReachDoesNotStopIt(GameTestHelper helper) {
        oneIsOutOfReach(helper, 4794, false);
    }

    /** Though it wants the archer, it strikes whoever is beside it. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 600)
    public void itTakesWhomItCanReach(GameTestHelper helper) {
        oneIsOutOfReach(helper, 4795, true);
    }

    private static void oneIsOutOfReach(GameTestHelper helper, int number, boolean wanted) {
        Scene scene = new Scene(helper, number);
        ServerPlayer near = sturdy(scene, 0, 3);
        ServerPlayer archer = sturdy(scene, 0, 20);
        Boss boss = scene.still("placeholder", 0, 0);
        boss.setNoAi(false);
        TrialAttacks.give(
                boss,
                "{'choice': {'nobody_alone_seconds': 2}, 'first_pause_seconds': 0, 'phases':"
                        + " {'1': {'pause_seconds': 0}}, 'attacks': {'a': {'kind': 'slop_bosses:move',"
                        + " 'weight': 1, 'range': [0, 10], 'settings': {'damage': 1, 'strokes':"
                        + " [{'plain': {'ticks': 20, 'hits': [10], 'reach': 6}}]}}}}");
        int[] idle = new int[1];
        for (int tick = READY + 60; tick < READY + 260; tick++) {
            scene.after(
                    tick,
                    () -> {
                        scene.move(near, boss.position().add(0, 0, 3));
                        boss.setTarget(wanted ? archer : near);
                        idle[0] += boss.attacks().running().isEmpty() ? 1 : 0;
                    });
        }
        scene.after(
                READY + 261,
                () -> {
                    scene.check(hits(near) > 0, "It never strikes");
                    scene.check(idle[0] <= 5, "It stood about for " + idle[0] + " ticks");
                    scene.end();
                });
    }

    /** One target all the time, and still the other player gets a share. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 600)
    public void nobodyIsLeftAloneForLong(GameTestHelper helper) {
        Scene scene = new Scene(helper, 4792);
        ServerPlayer near = sturdy(scene, 0, 3);
        ServerPlayer other = sturdy(scene, 0, -4.5);
        Scene without = new Scene(helper, 4793);
        ServerPlayer nearHere = sturdy(without, 0, 3);
        ServerPlayer otherHere = sturdy(without, 0, -4.5);
        String fight =
                "{'choice': {%s}, 'first_pause_seconds': 0, 'phases': {'1': {'pause_seconds': 0}},"
                        + " 'attacks': {'a': {'kind': 'slop_bosses:move', 'weight': 1, 'settings':"
                        + " {'strokes': [{'plain': {'ticks': 20, 'hits': [10], 'reach': 6}}]}}}}";
        Boss asked = scene.still("placeholder", 0, 0);
        Boss usual = without.still("placeholder", 0, 0);
        TrialAttacks.give(asked, fight.formatted("'nobody_alone_seconds': 3"));
        TrialAttacks.give(usual, fight.formatted(""));
        scene.after(
                READY,
                () -> {
                    asked.setTarget(near);
                    usual.setTarget(nearHere);
                });
        for (int tick = READY; tick < READY + 200; tick++) {
            scene.after(
                    tick,
                    () -> {
                        asked.setTarget(near);
                        usual.setTarget(nearHere);
                        for (Boss boss : List.of(asked, usual)) {
                            if (boss.attacks().running().isEmpty()) {
                                boss.attacks().cast("a");
                            }
                        }
                    });
        }
        scene.after(
                READY + 201,
                () -> {
                    scene.check(hits(near) > 0 && hits(nearHere) > 0, "The target isn't hit");
                    scene.check(hits(other) > 0, "The other one is left alone");
                    scene.check(hits(other) < hits(near), "The other one is the target now");
                    scene.check(hits(otherHere) == 0, "Without the rule they are hit too");
                    without.close();
                    scene.end();
                });
    }
}
