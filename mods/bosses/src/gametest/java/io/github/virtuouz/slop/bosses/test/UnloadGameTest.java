package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.bolt.Bolt;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.hole.BlackHole;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chunks that really unload in the middle of an attack or a weak state, and come back. Whatever
 * takes an entity out of the world while that happens stops the server, and so this whole run.
 */
public final class UnloadGameTest implements FabricGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("slop_bosses_test");
    private static final String WEAK = "weak";
    private static final String ONLY_DURING = "only during ";
    // Into an attack: its warning, in the middle of most, and late in the long ones.
    private static final int[] MOMENTS = {3, 30, 75};
    // By then one that was gone has come up, and what it left has been taken away.
    private static final int LOOKED_AT = 60;

    private record Round(String attack, int moment) {}

    /** Goes through its rounds in a place of its own, one after the other. */
    private static final class Course {
        private enum Step {
            ARRIVES,
            ATTACKS,
            LEAVES,
            RETURNS,
            BACK
        }

        private final Scene scene;
        private final String kind;
        // Two, as nobody who fights alone is possessed.
        private final List<ServerPlayer> players;
        private final List<Round> rounds = new ArrayList<>();
        private final List<String> problems = new ArrayList<>();
        private int at;
        private Step step = Step.ARRIVES;
        private int ticks;
        private Boss boss;
        private UUID id;

        Course(GameTestHelper helper, int number, String kind) {
            this.kind = kind;
            scene = new Scene(helper, number);
            players = List.of(scene.player(0, 6), scene.player(2, 6));
            for (ServerPlayer player : players) {
                // Not in creative mode, or no attack would be meant for them.
                player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
                player.setNoGravity(true);
            }
            begin();
            List<String> all = new ArrayList<>();
            if (boss.attacks() != null) {
                all.addAll(boss.attacks().names());
            }
            all.add(WEAK);
            for (String attack : all) {
                for (int moment : MOMENTS) {
                    rounds.add(new Round(attack, moment));
                }
            }
        }

        boolean isDone() {
            return at >= rounds.size();
        }

        private void begin() {
            boss = scene.still(kind, 0, 0);
            id = boss.getUUID();
            move(6);
        }

        /** Goes on after a problem, so that one run tells all of them. */
        void tick() {
            if (isDone()) {
                return;
            }
            Round round = rounds.get(at);
            try {
                tick(round);
            } catch (GameTestAssertException problem) {
                problems.add(problem.getMessage());
                scene.load();
                following();
            }
        }

        private void move(double z) {
            for (int i = 0; i < players.size(); i++) {
                scene.move(players.get(i), scene.spot(2 * i, z));
            }
        }

        /** Far away, as after a death or a portal. */
        private void sendAway() {
            move(5000);
            // A real player's game answers a teleport, and only then do the chunks around them
            // change. Possession tells the server where they are too.
            players.forEach(scene.level.getChunkSource()::move);
        }

        private void following() {
            all(Entity.class).stream()
                    .filter(entity -> !(entity instanceof Player))
                    .forEach(Entity::discard);
            at++;
            next(Step.ARRIVES);
            if (!isDone()) {
                begin();
            }
        }

        private void tick(Round round) {
            ticks++;
            players.forEach(player -> player.setHealth(player.getMaxHealth()));
            switch (step) {
                case ARRIVES -> {
                    if (!boss.isArriving() && begins(round)) {
                        next(Step.ATTACKS);
                    }
                }
                case ATTACKS -> {
                    if (ticks == round.moment) {
                        sendAway();
                        scene.release();
                        next(Step.LEAVES);
                    }
                }
                case LEAVES -> {
                    if (boss.isRemoved() && scene.isGone()) {
                        scene.load();
                        next(Step.RETURNS);
                    } else if (ticks % 20 == 0) {
                        // Whoever is freed from possession comes back to where they last stood.
                        sendAway();
                    }
                }
                case RETURNS -> {
                    if (scene.level.getEntity(id) instanceof Boss back) {
                        check(back != boss, round, "never left");
                        boss = back;
                        scene.keep(back);
                        next(Step.BACK);
                    }
                }
                case BACK -> {
                    if (ticks == LOOKED_AT) {
                        look(round);
                        following();
                    }
                }
            }
            check(ticks < 1200, round, "is stuck: " + step);
        }

        private void next(Step now) {
            step = now;
            ticks = 0;
        }

        private boolean begins(Round round) {
            if (round.attack.equals(WEAK)) {
                return boss.expose();
            }
            if (round.attack.equals("revive") && !boss.followers().anyDead()) {
                boss.followers().defeat(1);
            }
            // In place of what it began by itself.
            String problem = boss.attacks().castOver(round.attack);
            if (problem != null && problem.startsWith(ONLY_DURING)) {
                boss.attacks().castOver(problem.substring(ONLY_DURING.length()));
            }
            check(ticks < 1000, round, "doesn't begin: " + problem);
            return problem == null;
        }

        private void look(Round round) {
            check(!boss.isRemoved() && boss.isAlive(), round, "isn't there");
            check(!boss.isGone(), round, "can't be seen or hurt");
            check(!boss.isInvulnerable() && !boss.isArriving(), round, "can't be hurt");
            check(all(Boss.class).size() == 1, round, "is there more than once");
            check(all(BossPart.class).size() == boss.parts().size(), round, "has parts of before");
            check(
                    boss.followers().all().containsAll(all(Follower.class)),
                    round,
                    "has followers of before");
            if (boss.attacks() != null && boss.attacks().running().isEmpty()) {
                check(all(Bolt.class).isEmpty(), round, "left bolts behind");
                check(all(BlackHole.class).isEmpty(), round, "left a hole behind");
                check(
                        boss.isWeak() || boss.loop().isEmpty(),
                        round,
                        "is still in the pose of " + boss.loop());
                check(
                        boss.isWeak() || boss.hiddenBones().isEmpty(),
                        round,
                        "still hides " + boss.hiddenBones());
            }
        }

        private <T extends Entity> List<T> all(Class<T> type) {
            return scene.level.getEntitiesOfClass(type, new AABB(scene.floor).inflate(40, 60, 40));
        }

        private void check(boolean that, Round round, String what) {
            scene.check(that, kind + " " + round + ": it " + what);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "unload_attacks", timeoutTicks = 40000)
    public void everyAttackOfEveryBossUnloads(GameTestHelper helper) {
        long began = System.nanoTime();
        List<Course> courses = new ArrayList<>();
        for (BossKind kind : Bosses.kinds()) {
            courses.add(new Course(helper, 5620 + courses.size(), kind.name()));
        }
        helper.onEachTick(() -> {
            courses.forEach(Course::tick);
            List<String> problems =
                    courses.stream().flatMap(course -> course.problems.stream()).toList();
            if (courses.stream().allMatch(Course::isDone) && !problems.isEmpty()) {
                helper.fail(String.join("; ", problems));
            }
        });
        helper.succeedWhen(() -> {
            for (Course course : courses) {
                helper.assertTrue(course.isDone(), "Not done");
            }
            courses.forEach(course -> course.scene.close());
            LOG.info(
                    "Attacks and weak states: {} unloaded and loaded again in {} ms",
                    courses.stream().mapToInt(course -> course.rounds.size()).sum(),
                    (System.nanoTime() - began) / 1_000_000);
        });
    }
}
