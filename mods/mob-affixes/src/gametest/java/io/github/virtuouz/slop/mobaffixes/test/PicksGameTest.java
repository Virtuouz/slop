package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.behavior.TestPicks;
import io.github.virtuouz.slop.mobaffixes.config.Pick;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Whom a boss's moves are aimed at. Each test has its own batch, so that its players are alone. */
public final class PicksGameTest implements FabricGameTest {
    private static final int ARENAS = 9000;
    private static final Keyword ANY = Keywords.GRAVELORD;

    private static final Set<UUID> DOWN = Collections.synchronizedSet(new HashSet<>());

    static {
        // As a mod that brings players down says it.
        Downed.when(player -> DOWN.contains(player.getUUID()));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_down")
    public void whoeverIsDownIsPickedLast(GameTestHelper helper) {
        Group group = new Group(helper, 9, 3);
        Mob boss = group.boss(Keywords.GRAVELORD, EntityType.ZOMBIE);
        ServerPlayer main = group.players.get(0);
        ServerPlayer farthest = group.players.get(1);
        ServerPlayer third = group.players.get(2);
        DOWN.add(farthest.getUUID());
        for (int i = 0; i < 3; i++) {
            same(helper, third, pick(boss, main, Pick.OTHER), "other");
        }
        helper.assertTrue(pick(boss, main, Pick.FARTHEST) != farthest, "farthest");
        helper.assertTrue(pick(boss, main, Pick.CLUSTER) != farthest, "cluster");
        same(helper, 3, all(boss, main).size(), "all of them");
        DOWN.add(third.getUUID());
        helper.assertTrue(pick(boss, main, Pick.OTHER) != main, "they aren't spared");
        DOWN.clear();
        group.end(boss);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_alone")
    public void aloneNothingIsDrawnOrChanged(GameTestHelper helper) {
        Group group = new Group(helper, 0, 1);
        Mob boss = group.boss(Keywords.GRAVELORD, EntityType.ZOMBIE);
        ServerPlayer only = group.players.get(0);
        boss.getRandom().setSeed(43);
        long next = boss.getRandom().nextLong();
        boss.getRandom().setSeed(43);
        for (Pick pick : Pick.values()) {
            for (int twice = 0; twice < 2; twice++) {
                same(
                        helper,
                        only,
                        TestPicks.pick(boss, only, pick, ANY, foe -> true, foe -> 1),
                        pick.word());
            }
            helper.assertTrue(
                    TestPicks.pick(boss, only, pick, ANY, foe -> false, foe -> 0) == null,
                    pick.word() + " out of reach is nobody");
        }
        same(
                helper,
                only,
                TestPicks.instead(boss, only, keyword("rune_arrow"), foe -> true),
                "ability");
        same(helper, next, boss.getRandom().nextLong(), "no random number was drawn");
        group.end(boss);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_two")
    public void choicesWithTwo(GameTestHelper helper) {
        Group group = new Group(helper, 1, 2);
        Mob boss = group.boss(Keywords.GRAVELORD, EntityType.ZOMBIE);
        ServerPlayer main = group.players.get(0);
        ServerPlayer far = group.players.get(1);
        // Twice in a row only where nobody else could be: the main one is no OTHER.
        for (int i = 0; i < 3; i++) {
            same(helper, far, pick(boss, main, Pick.OTHER), "other");
        }
        // Who was just picked as OTHER isn't the FARTHEST next, and then is again.
        same(helper, main, pick(boss, main, Pick.FARTHEST), "not twice");
        same(helper, far, pick(boss, main, Pick.FARTHEST), "farthest");
        same(helper, main, pick(boss, main, Pick.CLUSTER), "a tie goes to the main one");
        same(helper, main, pick(boss, main, Pick.MAIN), "main");
        same(helper, main, pick(boss, main, Pick.MARKED), "nobody is marked");
        same(
                helper,
                far,
                TestPicks.pick(boss, main, Pick.MARKED, ANY, foe -> true, foe -> mark(foe, far)),
                "marked");
        same(helper, List.of(main, far), all(boss, main), "all");
        same(
                helper,
                main,
                TestPicks.pick(boss, main, Pick.OTHER, ANY, foe -> foe != far, foe -> 0),
                "nobody else fits");
        // Behind a wall it isn't seen.
        group.arena.fill(-3, 1, -5, 3, 8, -5, Blocks.STONE);
        same(helper, main, pick(boss, main, Pick.OTHER), "out of sight");
        group.end(boss);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_three")
    public void choicesWithThree(GameTestHelper helper) {
        Group group = new Group(helper, 2, 3);
        Mob boss = group.boss(Keywords.GRAVELORD, EntityType.ZOMBIE);
        ServerPlayer main = group.players.get(0);
        ServerPlayer far = group.players.get(1);
        ServerPlayer near = group.players.get(2);
        LivingEntity last = null;
        for (int i = 0; i < 20; i++) {
            LivingEntity other = pick(boss, main, Pick.OTHER);
            helper.assertTrue(other != main && other != last, "another other each time");
            last = other;
        }
        pick(boss, main, Pick.FARTHEST);
        LivingEntity farthest = pick(boss, main, Pick.FARTHEST);
        helper.assertTrue(farthest != pick(boss, main, Pick.FARTHEST), "not twice in a row");
        LivingEntity cluster = pick(boss, main, Pick.CLUSTER);
        helper.assertTrue(cluster == far || cluster == near, "where two stand together");
        same(helper, 3, all(boss, main).size(), "all");
        same(helper, main, all(boss, main).get(0), "the main one first");
        same(
                helper,
                near,
                TestPicks.pick(boss, main, Pick.MARKED, ANY, foe -> true, foe -> mark(foe, near)),
                "marked");
        int others = 0;
        for (int i = 0; i < 2000; i++) {
            LivingEntity aim = TestPicks.instead(boss, main, keyword("rune_arrow"), foe -> true);
            others += aim == main ? 0 : 1;
        }
        helper.assertTrue(others > 400 && others < 600, "about 1 in 4, was " + others + "/2000");
        same(
                helper,
                main,
                TestPicks.instead(boss, main, keyword("ash_step"), foe -> true),
                "a step away stays with the target");
        group.end(boss);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_creeper")
    public void creeperMoves(GameTestHelper helper) {
        Group group = new Group(helper, 3, 3);
        Keyword title = Keywords.WALKING_CATACLYSM;
        group.aims(title, EntityType.CREEPER, "headbutt", 0);
        group.aims(title, EntityType.CREEPER, "lunge", 1);
        group.aims(title, EntityType.CREEPER, "magma_breath", 0);
        group.aims(title, EntityType.CREEPER, "fissure", 1, 2);
        group.shares(title, EntityType.CREEPER, "ember_spit");
        group.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_zombie")
    public void zombieMoves(GameTestHelper helper) {
        Group group = new Group(helper, 4, 3);
        Keyword title = Keywords.GRAVELORD;
        group.aims(title, EntityType.ZOMBIE, "cleave", 0);
        group.aims(title, EntityType.ZOMBIE, "chain_drag", 1);
        group.shares(title, EntityType.ZOMBIE, "raise_dead");
        group.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_skeleton")
    public void skeletonMoves(GameTestHelper helper) {
        Group group = new Group(helper, 5, 3);
        Keyword title = Keywords.BONE_SOVEREIGN;
        group.aims(title, EntityType.SKELETON, "aimed_arrow", 1, 2);
        group.aims(title, EntityType.SKELETON, "soul_lance", 1);
        group.aims(title, EntityType.SKELETON, "arrow_rain", 1, 2);
        group.aims(title, EntityType.SKELETON, "bone_prison", 0);
        group.shares(title, EntityType.SKELETON, "royal_guard");
        group.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_spider")
    public void spiderMoves(GameTestHelper helper) {
        Group group = new Group(helper, 6, 3);
        Keyword title = Keywords.SILK_TYRANT;
        group.aims(title, EntityType.SPIDER, "slash", 0);
        group.aims(title, EntityType.SPIDER, "web_pounce", 1);
        group.aims(title, EntityType.SPIDER, "ambush", 1);
        group.aims(title, EntityType.SPIDER, "silk_spit", 1, 2);
        group.aims(title, EntityType.SPIDER, "silk_lash", 0);
        // The nearer of the two behind is caught.
        ServerPlayer caught = group.players.get(2);
        group.level().setBlock(caught.blockPosition(), Blocks.COBWEB.defaultBlockState(), 2);
        group.aims(title, EntityType.SPIDER, "web_pounce", 2);
        group.aims(title, EntityType.SPIDER, "ambush", 2);
        group.aims(title, EntityType.SPIDER, "silk_lash", 2);
        group.aims(title, EntityType.SPIDER, "slash", 0);
        group.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_enderman")
    public void endermanMoves(GameTestHelper helper) {
        Group group = new Group(helper, 7, 3);
        Keyword title = Keywords.VOID_HERALD;
        group.aims(title, EntityType.ENDERMAN, "swipe", 0);
        group.aims(title, EntityType.ENDERMAN, "veil", 1, 2);
        group.aims(title, EntityType.ENDERMAN, "void_pull", 0);
        group.aims(title, EntityType.ENDERMAN, "void_gaze", 0);
        group.shares(title, EntityType.ENDERMAN, "rift_orbs");
        group.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_witch")
    public void witchMoves(GameTestHelper helper) {
        Group group = new Group(helper, 8, 3);
        Keyword title = Keywords.HEXMOTHER;
        group.aims(title, EntityType.WITCH, "potion_bolt", 0);
        group.aims(title, EntityType.WITCH, "crow_swarm", 1, 2);
        group.aims(title, EntityType.WITCH, "lantern_ray", 0);
        group.players.get(2).addEffect(new MobEffectInstance(MobEffects.UNLUCK, 400));
        group.aims(title, EntityType.WITCH, "lantern_ray", 2);
        group.shares(title, EntityType.WITCH, "triple_hex");
        group.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_evoker")
    public void evokerMoves(GameTestHelper helper) {
        Group group = new Group(helper, 9, 3);
        Keyword title = Keywords.ARCHSUMMONER;
        group.aims(title, EntityType.EVOKER, "fang_line", 0);
        group.aims(title, EntityType.EVOKER, "crimson_verdict", 1, 2);
        group.shares(title, EntityType.EVOKER, "dark_congregation");
        group.shares(title, EntityType.EVOKER, "grimoire_pages");
        // Close enough for the sigil to reach, behind him.
        group.move(1, 0, -5);
        group.aims(title, EntityType.EVOKER, "blood_sigil", 1, 2);
        group.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_turn", timeoutTicks = 200)
    public void turnsToThemBeforeItWarns(GameTestHelper helper) {
        Group group = new Group(helper, 10, 2);
        Mob boss = group.boss(Keywords.WALKING_CATACLYSM, EntityType.CREEPER);
        ServerPlayer main = group.players.get(0);
        ServerPlayer behind = group.players.get(1);
        TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM);
        // Once it has come down from the knock of their hits.
        helper.runAtTickTime(
                30,
                () -> {
                    boss.setYRot(0);
                    group.heard(behind);
                    helper.assertTrue(Behaviors.startMove(boss, "lunge"), "lunge");
                    TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM);
                    same(helper, behind, TestPicks.target(boss), "aimed");
                    helper.assertTrue(TestPicks.turning(boss) >= 14, "takes its time to turn");
                    helper.assertTrue(group.heard(behind), "they hear it");
                    helper.assertTrue(!group.heard(main), "the main one doesn't");
                });
        helper.runAtTickTime(
                37,
                () -> {
                    float yaw = Mth.wrapDegrees(boss.getYRot());
                    helper.assertTrue(
                            Math.abs(yaw) > 40 && Math.abs(yaw) < 120, "half way, at " + yaw);
                });
        helper.runAtTickTime(
                47,
                () -> {
                    helper.assertTrue(
                            Math.abs(Mth.wrapDegrees(boss.getYRot())) > 160, "faces them");
                    same(helper, main, boss.getTarget(), "the main target is still the same");
                });
        helper.runAtTickTime(95, () -> group.end(boss));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_marks", timeoutTicks = 200)
    public void sharedMarksBeginAtEachPlayer(GameTestHelper helper) {
        Group group = new Group(helper, 11, 3);
        List<Mob> bosses = new ArrayList<>();
        Map<String, Keyword> moves =
                Map.of("ember_spit", Keywords.WALKING_CATACLYSM, "triple_hex", Keywords.HEXMOTHER);
        moves.forEach((move, title) -> {
            Mob boss =
                    group.boss(
                            title,
                            title == Keywords.HEXMOTHER ? EntityType.WITCH : EntityType.CREEPER);
            boss.setNoAi(true);
            helper.assertTrue(Behaviors.startMove(boss, move), move);
            TestMobs.onlyMoves(boss, title);
            bosses.add(boss);
        });
        helper.runAtTickTime(
                10,
                () -> {
                    for (Mob boss : bosses) {
                        for (ServerPlayer player : group.players) {
                            helper.assertTrue(
                                    TestPicks.spots(boss).stream()
                                            .anyMatch(
                                                    spot -> spot.distanceTo(player.position()) < 1),
                                    "a mark at each player");
                        }
                    }
                    group.end(bosses.toArray(Mob[]::new));
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_raise", timeoutTicks = 200)
    public void raisedZombiesSpreadOverThePlayers(GameTestHelper helper) {
        spreadCalled(helper, 12, Keywords.GRAVELORD, EntityType.ZOMBIE, "raise_dead");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_followers", timeoutTicks = 200)
    public void followersSpreadOverThePlayers(GameTestHelper helper) {
        spreadCalled(helper, 13, Keywords.ARCHSUMMONER, EntityType.EVOKER, "dark_congregation");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_guards", timeoutTicks = 200)
    public void guardsSpreadOverThePlayers(GameTestHelper helper) {
        spreadCalled(helper, 14, Keywords.BONE_SOVEREIGN, EntityType.SKELETON, "royal_guard");
    }

    /** A vindicator sees only 12 blocks far, but it was sent after someone. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "picks_far_prey", timeoutTicks = 200)
    public void theCalledDontLoseAPlayerFartherThanTheySee(GameTestHelper helper) {
        Group group = new Group(helper, 15, 3);
        Mob boss = group.boss(Keywords.ARCHSUMMONER, EntityType.EVOKER);
        helper.assertTrue(Behaviors.startMove(boss, "dark_congregation"), "dark_congregation");
        TestMobs.onlyMoves(boss, Keywords.ARCHSUMMONER);
        Map<Mob, LivingEntity> sent = new HashMap<>();
        helper.runAtTickTime(
                50,
                () -> {
                    for (Mob mob : Summons.of(boss)) {
                        if (mob.getType() == EntityType.VINDICATOR && mob.getTarget() != null) {
                            LivingEntity prey = mob.getTarget();
                            sent.put(mob, prey);
                            Vec3 at = group.arena.spot(0, prey == group.players.get(0) ? -9 : 6);
                            mob.teleportTo(at.x, at.y, at.z);
                        }
                    }
                    helper.assertFalse(sent.isEmpty(), "A vindicator is sent after somebody");
                });
        for (int tick = 51; tick <= 70; tick++) {
            helper.runAtTickTime(
                    tick,
                    () ->
                            sent.forEach((mob, prey) ->
                                    helper.assertTrue(
                                            mob.getTarget() == prey,
                                            group.name(prey)
                                                    + " became "
                                                    + group.name(mob.getTarget()))));
        }
        helper.runAtTickTime(
                71,
                () -> {
                    Summons.of(boss).forEach(Mob::discard);
                    group.end(boss);
                });
    }

    private static void spreadCalled(
            GameTestHelper helper,
            int number,
            Keyword title,
            EntityType<? extends Mob> type,
            String move) {
        Group group = new Group(helper, number, 3);
        Mob boss = group.boss(title, type);
        helper.assertTrue(Behaviors.startMove(boss, move), move);
        TestMobs.onlyMoves(boss, title);
        helper.runAtTickTime(
                55,
                () -> {
                    List<Mob> called = Summons.of(boss);
                    String who =
                            called.stream()
                                    .map(mob ->
                                            mob.getType().toShortString()
                                                    + ">"
                                                    + group.name(mob.getTarget()))
                                    .collect(Collectors.joining(" "));
                    for (ServerPlayer player : group.players) {
                        helper.assertTrue(
                                called.stream().anyMatch(mob -> mob.getTarget() == player),
                                "somebody after each: " + who);
                    }
                    called.forEach(Mob::discard);
                    group.end(boss);
                });
    }

    private static Keyword keyword(String id) {
        return Keywords.get(id).orElseThrow();
    }

    private static LivingEntity pick(Mob boss, LivingEntity main, Pick pick) {
        return TestPicks.pick(boss, main, pick, ANY, foe -> true, foe -> 0);
    }

    private static List<LivingEntity> all(Mob boss, LivingEntity main) {
        return TestPicks.candidates(boss, main, Pick.ALL, ANY, foe -> true, foe -> 0);
    }

    private static double mark(LivingEntity foe, LivingEntity marked) {
        return foe == marked ? 1 : 0;
    }

    /**
     * A boss's players: the main target in front of where it stands, and others behind it, the
     * second a little farther than the third.
     */
    private static final class Group {
        private static final double[][] STANDS = {{0, 6}, {0, -10}, {1, -8}};

        final GameTestHelper helper;
        final Arena arena;
        final List<ServerPlayer> players = new ArrayList<>();
        private final List<EmbeddedChannel> channels = new ArrayList<>();

        Group(GameTestHelper helper, int number, int count) {
            this.helper = helper;
            arena = Arena.at(helper.getLevel(), ARENAS + number, 20);
            for (int i = 0; i < count; i++) {
                join("picks-" + i);
                move(i, STANDS[i][0], STANDS[i][1]);
            }
        }

        private void join(String name) {
            ServerLevel level = level();
            CommonListenerCookie cookie =
                    CommonListenerCookie.createInitial(
                            new com.mojang.authlib.GameProfile(UUID.randomUUID(), name), false);
            ServerPlayer player =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            channels.add(new EmbeddedChannel(connection));
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            players.add(player);
        }

        ServerLevel level() {
            return helper.getLevel();
        }

        void move(int player, double x, double z) {
            Vec3 at = arena.spot(x, z);
            players.get(player).teleportTo(level(), at.x, at.y, at.z, 0, 0);
        }

        /** Whether they heard the tone since the last call. */
        boolean heard(ServerPlayer player) {
            EmbeddedChannel channel = channels.get(players.indexOf(player));
            channel.runPendingTasks();
            channel.flushOutbound(); // the server holds back its flushes during a tick
            boolean heard = false;
            for (Object packet = channel.readOutbound();
                    packet != null;
                    packet = channel.readOutbound()) {
                heard |=
                        packet instanceof ClientboundSoundPacket sound
                                && sound.getSound().value() == SoundEvents.NOTE_BLOCK_CHIME.value();
            }
            return heard;
        }

        /** A boss that all of them fight, with the first as its main target. */
        Mob boss(Keyword title, EntityType<? extends Mob> type) {
            Mob boss = arena.boss(new Arena.Boss(title, type), Tier.NETHERITE, 0, 0);
            boss.setOnGround(true);
            boss.setTarget(players.get(0));
            for (ServerPlayer player : players) {
                boss.invulnerableTime = 0;
                boss.hurt(level().damageSources().playerAttack(player), 8);
            }
            boss.setTarget(players.get(0));
            return boss;
        }

        /** The move goes to one of these. */
        void aims(Keyword title, EntityType<? extends Mob> type, String move, Integer... who) {
            Mob boss = boss(title, type);
            helper.assertTrue(Behaviors.startMove(boss, move), move);
            int aimed = players.indexOf(TestPicks.target(boss));
            helper.assertTrue(List.of(who).contains(aimed), move + " is aimed at player " + aimed);
            boss.discard();
        }

        /** The move is split between all of them. */
        void shares(Keyword title, EntityType<? extends Mob> type, String move) {
            Mob boss = boss(title, type);
            helper.assertTrue(Behaviors.startMove(boss, move), move);
            same(helper, players.size(), TestPicks.spread(boss).size(), move + " is shared");
            boss.discard();
        }

        String name(LivingEntity target) {
            return target == null ? "nobody" : target.getName().getString();
        }

        void end(Mob... bosses) {
            for (ServerPlayer player : players) {
                level().getServer().getPlayerList().remove(player);
            }
            arena.close(bosses);
            helper.succeed();
        }
    }
}
