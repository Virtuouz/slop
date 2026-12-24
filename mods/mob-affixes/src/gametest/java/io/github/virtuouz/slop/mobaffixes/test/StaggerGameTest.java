package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.TestExposure;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;

/**
 * The bosses' stagger bars without a combat engine: what Mob Affixes tells the core about them, and
 * what a full bar does. Calling the bar's {@code onFull} stands in for the engine.
 */
public final class StaggerGameTest implements FabricGameTest {
    private static final Keyword TITLE = Keywords.GRAVELORD;
    private static final String BLAST_BATCH = "stagger_blast";

    private static final Map<Entity, List<String>> STATES = new ConcurrentHashMap<>();

    static {
        WeakStates.STARTED.register(entity -> note(entity, "started"));
        WeakStates.ENDED.register(entity -> note(entity, "ended"));
    }

    private static void note(LivingEntity entity, String what) {
        STATES.computeIfAbsent(entity, key -> new ArrayList<>()).add(what);
    }

    private static List<String> states(Mob mob) {
        return STATES.getOrDefault(mob, List.of());
    }

    private static void fill(Mob boss) {
        Stagger.target(boss).orElseThrow().onFull(boss);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void netheriteAndNetherStarBossesHaveABar(GameTestHelper helper) {
        floor(helper);
        Mob netherite = boss(helper);
        Mob star = spawn(helper, EntityType.ZOMBIE, Tier.NETHER_STAR, TITLE);
        Mob diamond = spawn(helper, EntityType.ZOMBIE, Tier.DIAMOND);
        StaggerTarget bar = Stagger.target(netherite).orElseThrow();
        same(helper, 150.0, bar.capacity(netherite), "netherite");
        same(helper, 250.0, bar.capacity(star), "nether star");
        helper.assertTrue(Stagger.target(diamond).isEmpty(), "diamond mobs have none");
        helper.assertTrue(bar.bossBar(netherite) != null, "drawn under its boss bar");
        netherite.setInvulnerable(true);
        same(helper, 0.0, bar.capacity(netherite), "can't be hurt");
        netherite.setInvulnerable(false);
        Behaviors.startMove(netherite, "vulnerable");
        same(helper, 0.0, bar.capacity(netherite), "in its weak state");
        helper.assertTrue(WeakStates.isExposed(netherite), "exposed to others");
        done(helper, netherite, star, diamond);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFullBarWaitsForTheMoveAndStartsTheCountOver(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        TestExposure state = TestExposure.give(boss);
        state.ticks = 10;
        TestExposure.movesDone(boss, 4);
        helper.assertTrue(Behaviors.startMove(boss, "grasping_dead"), "a move");
        fill(boss);
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(boss), "still in its move");
                    same(helper, 0, state.begun, "not during the move");
                    // Nothing but the running move: the state comes next.
                    helper.assertTrue(!Behaviors.startMove(boss, "vulnerable"), "busy");
                });
        helper.runAfterDelay(
                100,
                () -> {
                    same(helper, 1, state.begun, "after it");
                    same(helper, List.of("started", "ended"), states(boss), "events");
                    // The move before counted, and was forgotten: a fifth doesn't start one.
                    TestExposure.movesDone(boss, 4);
                    helper.runAfterDelay(
                            10,
                            () -> {
                                same(helper, 1, state.begun, "both start over");
                                done(helper, boss);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
    public void aFullBarWaitsForTheGap(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        TestExposure state = TestExposure.give(boss);
        state.ticks = 40;
        // Ignored while the state is on.
        helper.runAtTickTime(2, () -> fill(boss));
        helper.runAtTickTime(10, () -> fill(boss));
        helper.runAtTickTime(
                60,
                () -> {
                    same(helper, 1, state.begun, "the first");
                    fill(boss);
                });
        // It ended at tick 43 or so, so the next can't start before 543.
        helper.runAtTickTime(530, () -> same(helper, 1, state.begun, "too soon"));
        helper.runAtTickTime(
                560,
                () -> {
                    same(helper, 2, state.begun, "25 seconds later");
                    done(helper, boss);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BLAST_BATCH, timeoutTicks = 400)
    public void theCreepersBlastIsDueNext(GameTestHelper helper) {
        floor(helper);
        Mob boss = spawn(helper, EntityType.CREEPER, Tier.NETHERITE, Keywords.WALKING_CATACLYSM);
        // Everything it has is resting, the great blast too.
        TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM);
        Mob cow = helper.spawn(EntityType.COW, POS.south(2));
        cow.setNoAi(true);
        cow.setInvulnerable(true);
        boss.setTarget(cow);
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "resting");
                    fill(boss);
                });
        helper.runAfterDelay(
                8, () -> helper.assertTrue(Behaviors.isAttacking(boss), "the blast is next"));
        helper.succeedWhen(() -> {
            same(helper, List.of("started"), states(boss), "burnt out");
            boss.discard();
            cow.discard();
        });
    }

    @BeforeBatch(batch = BLAST_BATCH)
    public void keepBlocks(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
    }

    @AfterBatch(batch = BLAST_BATCH)
    public void breakBlocksAgain(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, level.getServer());
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
    public void everyWeakStateIsToldOnceHoweverItEnds(GameTestHelper helper) {
        floor(helper);
        Map<Keyword, EntityType<? extends Mob>> titles =
                Map.of(
                        Keywords.GRAVELORD, EntityType.ZOMBIE,
                        Keywords.BONE_SOVEREIGN, EntityType.SKELETON,
                        Keywords.WALKING_CATACLYSM, EntityType.CREEPER,
                        Keywords.SILK_TYRANT, EntityType.SPIDER,
                        Keywords.VOID_HERALD, EntityType.ENDERMAN,
                        Keywords.HEXMOTHER, EntityType.WITCH,
                        Keywords.ARCHSUMMONER, EntityType.EVOKER);
        List<Mob> all = new ArrayList<>();
        titles.forEach((title, type) -> {
            Mob lasts = exposed(helper, type, title);
            Mob killed = exposed(helper, type, title);
            Mob unloaded = exposed(helper, type, title);
            killed.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
            unloaded.discard();
            same(helper, List.of("started", "ended"), states(killed), title.id() + " killed");
            same(helper, List.of("started", "ended"), states(unloaded), title.id() + " unloaded");
            all.add(lasts);
        });
        helper.succeedWhen(() -> {
            for (Mob mob : all) {
                same(helper, List.of("started", "ended"), states(mob), mob.getType() + " ran out");
            }
            all.forEach(Mob::discard);
        });
    }

    private static Mob exposed(
            GameTestHelper helper, EntityType<? extends Mob> type, Keyword title) {
        Mob boss = spawn(helper, type, Tier.NETHERITE, title);
        TestMobs.onlyMoves(boss, title);
        helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "no state: " + title.id());
        return boss;
    }

    private static Mob boss(GameTestHelper helper) {
        Mob boss = spawn(helper, EntityType.ZOMBIE, Tier.NETHERITE, TITLE);
        TestMobs.onlyMoves(boss, TITLE);
        return boss;
    }

    private static void floor(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 1, 7)) {
            helper.setBlock(pos, Blocks.STONE);
        }
    }

    private static void done(GameTestHelper helper, Mob... mobs) {
        for (Mob mob : mobs) {
            mob.discard();
        }
        helper.succeed();
    }
}
