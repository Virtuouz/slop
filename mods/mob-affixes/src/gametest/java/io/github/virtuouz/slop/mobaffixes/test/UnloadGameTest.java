package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.TestMoves;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chunks that really unload in the middle of a move or a weak state, and come back. Whatever reads
 * a block or moves an entity while that happens stops the server, and so this whole run.
 */
public final class UnloadGameTest implements FabricGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("slop_mob_affixes_test");
    private static final int ARENAS = 700;
    private static final int HALF = 16;
    // Long enough for a boss to come apart, and shorter than any weak state.
    private static final int INTO_STATE = 40;
    private static final int LOOKED_AT = 4;

    /**
     * Mobs that are about to come back. Each is a new mob then: nothing of its pauses is saved, and
     * an enderman is given the one it was angry at again if that one is there first. So it may
     * begin an ability by itself in its first tick, which {@code look} can't tell from the old one.
     * Like the first one, the one that comes back gets no target but from the test.
     */
    private static final Set<UUID> RETURNING = new HashSet<>();

    static {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && RETURNING.remove(mob.getUUID())) {
                mob.setTarget(null);
            }
        });
    }

    private static final Arena.Boss KING =
            new Arena.Boss(Keywords.BONE_SOVEREIGN, EntityType.SKELETON);
    private static final Arena.Boss EVOKER =
            new Arena.Boss(Keywords.ARCHSUMMONER, EntityType.EVOKER);

    /** When its chunk unloads. */
    private enum Moment {
        WARNING,
        STRUCK
    }

    /** One move of one mob, cut short once. */
    private record Round(Arena.Boss boss, Tier tier, String move, Moment moment) {
        boolean isState() {
            return move.equals("vulnerable");
        }

        @Override
        public String toString() {
            return tier + " " + boss.title().id() + " " + move + " " + moment;
        }
    }

    /** Goes through its rounds in an arena of its own, one after the other. */
    private static final class Course {
        private enum Step {
            START,
            MOVES,
            LEAVES,
            VICTIM,
            RETURNS,
            BACK,
            REST
        }

        private final GameTestHelper helper;
        private final Arena arena;
        private final List<Round> rounds;
        private int at;
        private Step step = Step.START;
        private int ticks;
        private Mob mob;
        private Mob victim;
        private int settled;
        private UUID id;
        private float width;
        private float height;

        Course(GameTestHelper helper, int number, List<Round> rounds) {
            this.helper = helper;
            this.arena = Arena.at(helper.getLevel(), ARENAS + number, HALF);
            this.rounds = rounds;
        }

        boolean isDone() {
            return at >= rounds.size();
        }

        void tick() {
            if (isDone()) {
                return;
            }
            Round round = rounds.get(at);
            ticks++;
            switch (step) {
                case START -> start(round);
                case MOVES -> {
                    check(mob.isAlive() && !mob.isRemoved(), round, "is gone too early");
                    if (due(round)) {
                        arena.release();
                        next(Step.LEAVES);
                    }
                }
                case LEAVES -> {
                    if (mob.isRemoved() && victim.isRemoved() && arena.isGone()) {
                        RETURNING.add(id);
                        // The hard order, which chance chose now and then: the victim is there
                        // before the mob is read, so an enderman finds whom it was angry at.
                        if (victim.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK
                                && !victim.chunkPosition().equals(mob.chunkPosition())) {
                            arena.loadOnly(victim.chunkPosition());
                            next(Step.VICTIM);
                        } else {
                            arena.load();
                            next(Step.RETURNS);
                        }
                    }
                }
                case VICTIM -> {
                    if (helper.getLevel().getEntity(victim.getUUID()) != null) {
                        arena.load();
                        arena.loadedOnly(victim.chunkPosition());
                        next(Step.RETURNS);
                    } else {
                        disk();
                    }
                }
                case RETURNS -> {
                    if (helper.getLevel().getEntity(id) instanceof Mob back) {
                        check(back != mob, round, "never left");
                        mob = back;
                        next(Step.BACK);
                    } else {
                        disk();
                    }
                }
                case BACK -> {
                    if (ticks == LOOKED_AT) {
                        look(round);
                        settled = 0;
                        next(Step.REST);
                    }
                }
                case REST -> {
                    // What lay in the chunks beside the mob's can come later than the mob. If the
                    // round ended before that, it would stay in the saved chunks for whoever
                    // loads them next. The mod removes it at the end of the tick it comes in.
                    settled = arena.isBack() ? settled + 1 : 0;
                    if (settled == 0) {
                        disk();
                    }
                    if (settled == 2) {
                        check(all(Display.class).isEmpty(), round, "left displays behind, late");
                        clear();
                        at++;
                        next(Step.START);
                        if (isDone()) {
                            arena.release();
                        }
                    }
                }
            }
            check(ticks < 400, round, "is stuck: " + step);
        }

        /**
         * For a tick that waits for entities to be read. A tick of the test server takes next to no
         * time, so the ticks until "is stuck" would be over long before a slow disk has read
         * anything. And a server that is behind leaves the chunks' own work lying, which has to be
         * done before the entities are even asked for.
         */
        private void disk() {
            while (helper.getLevel().getChunkSource().pollTask()) {
                // Until nothing is left for now.
            }
            LockSupport.parkNanos(2_000_000);
        }

        private void next(Step now) {
            step = now;
            ticks = 0;
        }

        private void start(Round round) {
            if (ticks == 1) {
                mob = arena.boss(round.boss, round.tier, 0, 0);
                id = mob.getUUID();
                victim = arena.victim(5, 0);
                mob.setTarget(victim);
                TestMobs.onlyMoves(mob, round.boss.title());
                return;
            }
            if (ticks < 5) {
                // Until it has its size and its body.
                return;
            }
            width = mob.getBbWidth();
            height = mob.getBbHeight();
            // It may still be busy with an ability that it began by itself.
            if (Behaviors.startMove(mob, round.move)) {
                next(Step.MOVES);
            }
        }

        private boolean due(Round round) {
            if (round.moment == Moment.WARNING) {
                return ticks == 3;
            }
            if (round.isState() || round.tier == Tier.DIAMOND) {
                return ticks == INTO_STATE;
            }
            return TestMoves.strikesIn(mob) <= -2 || !Behaviors.isAttacking(mob);
        }

        /** It is back, once, as it was before the move, and nothing of that is left. */
        private void look(Round round) {
            check(!mob.isRemoved() && mob.isAlive(), round, "isn't there");
            check(!Behaviors.isExposed(mob), round, "is still in its weak state");
            check(!Behaviors.isAttacking(mob), round, "is still in its move");
            check(!Behaviors.isImmobile(mob), round, "can't move");
            check(!mob.isInvulnerable() && !mob.isInvisible(), round, "can't be hurt or seen");
            check(!mob.isNoAi(), round, "has no mind");
            check(
                    Behaviors.incomingDamageMultiplier(
                                    mob, helper.getLevel().damageSources().generic())
                            > 0,
                    round,
                    "takes no damage");
            check(
                    Math.abs(mob.getBbWidth() - width) < 0.01
                            && Math.abs(mob.getBbHeight() - height) < 0.01,
                    round,
                    "has another size: " + mob.getBbWidth() + " x " + mob.getBbHeight());
            check(!mob.isInWall(), round, "is in a wall");
            check(arena.space().contains(mob.position()), round, "is far away");
            List<Mob> same =
                    all(Mob.class).stream().filter(other -> Behaviors.hasOwnMoves(other)).toList();
            check(
                    same.size() == (Behaviors.hasOwnMoves(mob) ? 1 : 0),
                    round,
                    "is there " + same.size() + " times");
            check(all(Display.class).isEmpty(), round, "left displays behind");
            // Those that ride on it widen what players can hit. A leg may reach out of the arena,
            // so
            // their number says nothing.
            List<Interaction> old =
                    all(Interaction.class).stream()
                            .filter(part -> part.getVehicle() != mob && !Bodies.holds(part))
                            .toList();
            check(old.isEmpty(), round, "has parts of before: " + old);
            check(
                    Bodies.parts(mob).stream().noneMatch(Entity::isRemoved),
                    round,
                    "lacks parts of its body");
        }

        private <T extends Entity> List<T> all(Class<T> type) {
            return helper.getLevel().getEntitiesOfClass(type, arena.space());
        }

        private void clear() {
            for (Entity entity : all(Entity.class)) {
                if (!(entity instanceof Player)) {
                    entity.discard();
                }
            }
        }

        private void check(boolean that, Round round, String what) {
            if (!that) {
                // The game writes failures to the report file only, which GitHub's log lacks.
                LOG.error("{}: it {}, in step {} after {} ticks", round, what, step, ticks);
            }
            helper.assertTrue(that, round + ": it " + what);
        }
    }

    private static List<Round> both(Arena.Boss boss, Tier tier, List<String> moves) {
        List<Round> rounds = new ArrayList<>();
        for (String move : moves) {
            for (Moment moment : Moment.values()) {
                rounds.add(new Round(boss, tier, move, moment));
            }
        }
        return rounds;
    }

    private static void run(GameTestHelper helper, List<Course> courses, String what) {
        long began = System.nanoTime();
        int rounds = courses.stream().mapToInt(course -> course.rounds.size()).sum();
        helper.onEachTick(() -> courses.forEach(Course::tick));
        helper.succeedWhen(() -> {
            for (Course course : courses) {
                helper.assertTrue(course.isDone(), "Not done");
            }
            LOG.info(
                    "{}: {} unloaded and loaded again in {} ms",
                    what,
                    rounds,
                    (System.nanoTime() - began) / 1_000_000);
        });
    }

    /** The crash of issue #562: he looked for room to stand up in the chunk that was going. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "unload_king", timeoutTicks = 1000)
    public void aKingInPiecesUnloads(GameTestHelper helper) {
        Round round = new Round(KING, Tier.NETHERITE, "vulnerable", Moment.STRUCK);
        run(helper, List.of(new Course(helper, 0, List.of(round))), "The king");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "unload_moves", timeoutTicks = 12000)
    public void everyMoveOfEveryBossUnloads(GameTestHelper helper) {
        List<Course> courses = new ArrayList<>();
        for (Tier tier : List.of(Tier.NETHERITE, Tier.NETHER_STAR)) {
            for (Arena.Boss boss : Arena.Boss.ALL) {
                List<String> moves = new ArrayList<>(Behaviors.moveNames(boss.title()));
                moves.add("enrage");
                moves.add("vulnerable");
                courses.add(new Course(helper, 1 + courses.size(), both(boss, tier, moves)));
            }
        }
        run(helper, courses, "Moves and weak states");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "unload_abilities", timeoutTicks = 12000)
    public void everyAbilityUnloads(GameTestHelper helper) {
        List<Course> courses = new ArrayList<>();
        TestMoves.abilities()
                .forEach((type, abilities) -> {
                    List<Round> rounds = new ArrayList<>();
                    for (String ability : abilities) {
                        Keyword keyword = Keywords.get(ability).orElseThrow();
                        rounds.addAll(
                                both(
                                        new Arena.Boss(keyword, type),
                                        Tier.DIAMOND,
                                        List.of(ability)));
                    }
                    courses.add(new Course(helper, 20 + courses.size(), rounds));
                });
        run(helper, courses, "Abilities");
    }

    /** With a player near enough to be seen, as where the server shows only a few chunks. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "unload_seen", timeoutTicks = 1000)
    public void aFightUnloadsWithItsPlayerNear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        PlayerList players = level.getServer().getPlayerList();
        int usual = players.getViewDistance();
        players.setViewDistance(2);
        Party party = new Party(helper, ARENAS + 40, Party.at(5, 0));
        ServerPlayer player = party.players.getFirst();
        Mob boss = party.boss(EVOKER.title(), EVOKER.type(), 0, 0);
        helper.runAtTickTime(
                5,
                () -> {
                    party.engage(boss);
                    helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "No weak state");
                });
        helper.runAtTickTime(
                20,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(boss), "Not in its weak state");
                    party.move(player, 110, 0);
                    player.setNoGravity(true);
                    boss.setTarget(null);
                    party.arena.release();
                });
        helper.succeedWhen(() -> {
            helper.assertTrue(boss.isRemoved(), "Still loaded");
            players.setViewDistance(usual);
            players.remove(player);
        });
    }
}
