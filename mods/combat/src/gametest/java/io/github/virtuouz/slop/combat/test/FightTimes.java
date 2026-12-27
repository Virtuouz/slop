package io.github.virtuouz.slop.combat.test;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.hit.WorldField;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * How long thirty fighters take who all strike into one crowd, with moves and with today's swings.
 * It only writes the times to the log, since they depend on the machine. What it checks is that
 * both really hit.
 */
public final class FightTimes implements FabricGameTest {
    private static final ResourceLocation CROSS = ResourceLocation.parse("slop_combat_test:cross");
    private static final int FIGHTERS = 30;
    private static final int CROWD = 40;
    private static final int ROUNDS = 40;
    private static final int TICKS = 20;

    private final class Hitter implements Fighter {
        private final ServerPlayer body;

        private Hitter(ServerPlayer body) {
            this.body = body;
        }

        @Override
        public ServerPlayer body() {
            return body;
        }

        @Override
        public boolean able(Run run) {
            return true;
        }

        @Override
        public boolean aims(Entity target) {
            return PlayerStrikes.aims(body, target);
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
            long start = System.nanoTime();
            boolean hurt = PlayerStrikes.strike(body, run, blow, contact, victim);
            striking += System.nanoTime() - start;
            hits += hurt ? 1 : 0;
            return hurt;
        }
    }

    private long striking;
    private int hits;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void thirtyFightersInACrowd(GameTestHelper helper) {
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < FIGHTERS; i++) {
            Vec3 at = new Vec3(1 + i % 6, 2, 1 + i / 6);
            ServerPlayer player =
                    StrikeGameTest.player(
                            helper,
                            at,
                            new ItemStack(Items.DIAMOND_SWORD),
                            new ItemStack(Items.DIAMOND_SWORD));
            player.setYRot(i * 60);
            players.add(player);
        }
        List<Mob> crowd = new ArrayList<>();
        for (int i = 0; i < CROWD; i++) {
            Mob husk =
                    helper.spawnWithNoFreeWill(
                            EntityType.HUSK, new Vec3(0.5 + i % 7, 2, 0.5 + i / 7 * 1.2));
            husk.setNoAi(true);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            crowd.add(husk);
        }
        helper.runAfterDelay(2, () -> moves(helper, players, crowd));
        swings(helper, players, crowd, 4);
    }

    private void moves(GameTestHelper helper, List<ServerPlayer> players, List<Mob> crowd) {
        Plan plan = MoveData.plan(helper.getLevel().registryAccess(), CROSS).orElseThrow();
        long all = 0;
        for (int round = 0; round < 2 * ROUNDS; round++) {
            if (round == ROUNDS) {
                // The first half only warms it up.
                all = 0;
                striking = 0;
                hits = 0;
            }
            crowd.forEach(husk -> husk.setHealth(1000));
            long now = players.getFirst().server.getTickCount();
            List<Course> courses = new ArrayList<>();
            for (ServerPlayer player : players) {
                Ask ask =
                        new Ask(
                                CROSS,
                                1.6,
                                1,
                                1,
                                false,
                                EnumSet.of(Graph.From.GROUND),
                                Steering.NONE);
                courses.add(
                        new Course(
                                player.getId(),
                                Run.begin(round + 1, plan, ask, now, leap -> true).orElseThrow()));
            }
            long start = System.nanoTime();
            for (int tick = 1; tick <= TICKS; tick++) {
                for (int i = 0; i < FIGHTERS; i++) {
                    ServerPlayer player = players.get(i);
                    Hitter hitter = new Hitter(player);
                    Stand stand = new Stand(player.position(), player.getYRot(), 0);
                    courses.get(i)
                            .tick(
                                    new Footing(now + tick, stand, stand, true),
                                    new WorldField(hitter),
                                    new Course.Striker() {
                                        @Override
                                        public boolean able(Run run) {
                                            return true;
                                        }

                                        @Override
                                        public boolean strike(
                                                Run run, Graph.Blow blow, Contact contact) {
                                            Entity victim =
                                                    helper.getLevel().getEntity(contact.victim());
                                            return hitter.strike(run, blow, contact, victim);
                                        }
                                    });
                }
            }
            all += System.nanoTime() - start;
        }
        helper.assertTrue(hits > 0, "The moves hit nobody");
        SlopCombat.LOGGER.info(
                "MEASURE moves: {} hits a round; a round {} ms, of it looking {} ms; a hit {} us",
                hits / ROUNDS,
                ms(all, ROUNDS),
                ms(all - striking, ROUNDS),
                String.format("%.1f", striking / 1e3 / hits));
    }

    private static String ms(long nanos, int rounds) {
        return String.format("%.2f", nanos / 1e6 / rounds);
    }

    private static final int SWINGS = 12;
    private long asking;
    private long landing;
    private int swingHits;
    private float health;

    /** Today's swings need the server's real ticks. */
    private void swings(
            GameTestHelper helper, List<ServerPlayer> players, List<Mob> crowd, int first) {
        int apart = 22;
        for (int round = 1; round <= SWINGS; round++) {
            int number = round;
            boolean counts = round > SWINGS / 2;
            int begin = first + (round - 1) * apart;
            helper.runAfterDelay(
                    begin,
                    () -> {
                        crowd.forEach(husk -> husk.setHealth(1000));
                        long start = System.nanoTime();
                        players.forEach(player -> Swings.attack(player, number, 0));
                        asking += counts ? System.nanoTime() - start : 0;
                    });
            for (int tick = 1; tick < apart - 2; tick++) {
                helper.runAfterDelay(
                        begin + tick,
                        () -> {
                            for (ServerPlayer player : players) {
                                // A stand-in for what the player's own game finds.
                                List<Integer> met =
                                        crowd.stream()
                                                .filter(husk -> inFront(player, husk))
                                                .map(Entity::getId)
                                                .toList();
                                long start = System.nanoTime();
                                Swings.hits(player, number, met);
                                landing += counts ? System.nanoTime() - start : 0;
                            }
                        });
            }
            helper.runAfterDelay(
                    begin + apart - 1,
                    () -> {
                        for (Mob husk : crowd) {
                            health += counts ? husk.getMaxHealth() - husk.getHealth() : 0;
                            swingHits += counts ? StrikeGameTest.hits(husk) : 0;
                            StrikeGameTest.forget(husk);
                        }
                    });
        }
        helper.runAfterDelay(
                first + SWINGS * apart,
                () -> {
                    int rounds = SWINGS / 2;
                    helper.assertTrue(swingHits > 0 && health > 0, "The swings hit nobody");
                    SlopCombat.LOGGER.info(
                            "MEASURE swings: {} hits a round; a round {} ms, of it asking {} ms; "
                                    + "a hit {} us",
                            swingHits / rounds,
                            ms(asking + landing, rounds),
                            ms(asking, rounds),
                            String.format("%.1f", landing / 1e3 / swingHits));
                    players.forEach(
                            player -> helper.getLevel().getServer().getPlayerList().remove(player));
                    helper.succeed();
                });
    }

    private static boolean inFront(ServerPlayer player, Entity target) {
        Vec3 to = target.position().subtract(player.position());
        return to.length() < 3
                && to.normalize().dot(Vec3.directionFromRotation(0, player.getYRot())) > 0.3;
    }
}
