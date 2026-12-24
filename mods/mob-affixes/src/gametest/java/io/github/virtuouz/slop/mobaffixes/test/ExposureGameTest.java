package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.behavior.TestExposure;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.miniboss.Minibosses;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.buffer.Unpooled;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The engine of the weak states, with a state that only exists here. */
public final class ExposureGameTest implements FabricGameTest {
    private static final Keyword TITLE = Keywords.GRAVELORD;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
    public void startsAfterExactlyTheSetNumberOfSpecialMoves(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        TestExposure state = TestExposure.give(boss);
        // Basic attacks and the roar come in between, and don't count.
        Deque<String> moves =
                new ArrayDeque<>(
                        List.of(
                                "cleave",
                                "grasping_dead",
                                "grasping_dead",
                                "enrage",
                                "cleave",
                                "grasping_dead",
                                "grasping_dead"));
        boolean[] last = {false};
        int[] idle = {0};
        helper.onEachTick(() -> {
            if (Behaviors.isAttacking(boss) || last[0]) {
                return;
            }
            if (!moves.isEmpty()) {
                Behaviors.startMove(boss, moves.remove());
            } else if (++idle[0] == 30) {
                // Four specials, and the pause after the last one is over.
                same(helper, 0, state.begun, "not after four");
                Behaviors.startMove(boss, "grasping_dead");
                last[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(last[0], "the fifth");
            same(helper, 1, state.begun, "after five");
            boss.discard();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void startsSoonerWhenEnragedAndOnlyAfterThePause(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        TestExposure state = TestExposure.give(boss);
        boss.setHealth(boss.getMaxHealth() * 0.2F);
        helper.runAtTickTime(
                2,
                () -> {
                    // The roar that is due goes first.
                    TestExposure.movesDone(boss, 4);
                });
        helper.runAtTickTime(
                10,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(boss), "roaring");
                    same(helper, 0, state.begun, "not during a move");
                });
        // 20 ticks of wind-up, its recovery, and a second of pause.
        helper.runAtTickTime(45, () -> same(helper, 0, state.begun, "not in the pause"));
        helper.succeedWhen(() -> {
            same(helper, 1, state.begun, "four are enough when enraged");
            boss.discard();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void waitsBetweenTwoStatesUnlessAMoveAsks(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        TestExposure state = TestExposure.give(boss);
        state.ticks = 40;
        helper.runAtTickTime(2, () -> TestExposure.movesDone(boss, 4));
        helper.runAtTickTime(6, () -> same(helper, 0, state.begun, "four are too few"));
        helper.runAtTickTime(8, () -> TestExposure.movesDone(boss, 5));
        helper.runAtTickTime(12, () -> same(helper, 1, state.begun, "five"));
        // It ended at tick 49, so the next can't start before 549.
        helper.runAtTickTime(60, () -> TestExposure.movesDone(boss, 9));
        helper.runAtTickTime(540, () -> same(helper, 1, state.begun, "too soon"));
        helper.runAtTickTime(
                560,
                () -> {
                    same(helper, 2, state.begun, "25 seconds later");
                });
        // A move that asks doesn't wait, and needs no count.
        helper.runAtTickTime(610, () -> TestExposure.ask(boss));
        helper.runAtTickTime(
                613,
                () -> {
                    same(helper, 3, state.begun, "asked for");
                    done(helper, boss);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void usesNoSpecialMovesAndBasicsOnlyIfAllowed(GameTestHelper helper) {
        floor(helper);
        Mob boss = spawn(helper, EntityType.ZOMBIE, Tier.NETHERITE, TITLE);
        Mob cow = victim(helper, POS.south(2));
        cow.setInvulnerable(true);
        TestExposure state = TestExposure.give(boss);
        state.ticks = 60;
        helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "the command starts it");
        helper.assertTrue(!Behaviors.startMove(boss, "vulnerable"), "not twice");
        for (String move : List.of("grasping_dead", "raise_dead", "enrage", "cleave")) {
            helper.assertTrue(!Behaviors.startMove(boss, move), move + " refused");
        }
        boss.setTarget(cow);
        helper.onEachTick(() -> {
            if (Behaviors.isExposed(boss)) {
                helper.assertTrue(!Behaviors.isAttacking(boss) || state.basics, "no attack at all");
                String move = BossPoses.pose(boss, TITLE).move();
                helper.assertTrue(move.isEmpty() || move.equals("cleave"), "only basics: " + move);
            }
        });
        helper.runAtTickTime(
                90,
                () -> {
                    same(helper, List.of("RAN_OUT"), state.endings, "over");
                    state.basics = true;
                    state.basicSpeed = 1.25;
                    state.ticks = 200;
                });
        // Between two moves, start it again with cleave allowed.
        boolean[] again = {false};
        boolean[] quick = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() > 90 && !again[0] && !Behaviors.isAttacking(boss)) {
                Cooldowns.start(boss, "move.cleave", 0);
                again[0] = Behaviors.startMove(boss, "vulnerable");
            }
            BossPoses.Pose pose = BossPoses.pose(boss, TITLE);
            // 12 ticks of wind-up, 1.25 times as fast.
            if (again[0] && pose.move().equals("cleave") && pose.strikeIn() == 10) {
                quick[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(quick[0], "a faster cleave");
            done(helper, boss, cow);
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void multipliesDamageAndSwitchesProtectionOff(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        TestExposure state = TestExposure.give(boss);
        boss.setYBodyRot(0);
        Mob behind = victim(helper, POS.north(2));
        var blow = helper.getLevel().damageSources().mobAttack(behind);
        near(helper, 0.3, Behaviors.incomingDamageMultiplier(boss, blow), "gravestone");
        Behaviors.startMove(boss, "vulnerable");
        near(helper, 1.75, Behaviors.incomingDamageMultiplier(boss, blow), "no gravestone");
        state.protection = true;
        near(helper, 0.525, Behaviors.incomingDamageMultiplier(boss, blow), "both");
        state.protection = false;
        state.multiplier = 2;
        near(helper, 2, Behaviors.incomingDamageMultiplier(boss, blow), "may change");
        var magic = helper.getLevel().damageSources().magic();
        float full = boss.getHealth();
        boss.hurt(magic, 5);
        near(helper, full - 10, boss.getHealth(), "hurt twice as much");
        helper.runAtTickTime(
                40,
                () -> {
                    near(helper, 10, state.hits.get(0), "what the state was told");
                    state.ticks = 1;
                });
        helper.runAtTickTime(
                50,
                () -> {
                    // The length is set when it starts.
                    helper.assertTrue(Behaviors.isExposed(boss), "still on");
                    boss.discard();
                    near(helper, 0.3, Behaviors.incomingDamageMultiplier(boss, blow), "back");
                    done(helper, behind);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void showsItselfAndEndsEarlyOrInTime(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        TestExposure state = TestExposure.give(boss);
        state.ticks = 40;
        state.breaksAfter = 12;
        same(helper, BossEvent.BossBarColor.RED, Minibosses.barColor(boss), "before");
        Behaviors.startMove(boss, "vulnerable");
        same(helper, BossEvent.BossBarColor.WHITE, Minibosses.barColor(boss), "during");
        BossPoses.Pose pose = BossPoses.pose(boss, TITLE);
        same(helper, "test_loop", pose.loop(), "loop for one who arrives now");
        near(helper, 0.25, pose.glow(), "glow");
        RegistryFriendlyByteBuf buffer =
                new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        BossPoses.Pose.CODEC.encode(buffer, pose);
        same(helper, pose, BossPoses.Pose.CODEC.decode(buffer), "sent whole");
        var magic = helper.getLevel().damageSources().magic();
        helper.runAtTickTime(3, () -> boss.hurt(magic, 4));
        helper.runAtTickTime(
                20,
                () -> {
                    same(helper, List.of(), state.endings, "7 damage is not enough");
                    boss.hurt(magic, 4);
                });
        helper.runAtTickTime(
                22,
                () -> {
                    same(helper, List.of("BROKEN"), state.endings, "broken");
                    same(helper, BossEvent.BossBarColor.RED, Minibosses.barColor(boss), "after");
                    same(helper, "", BossPoses.pose(boss, TITLE).loop(), "no loop");
                    near(helper, 1, BossPoses.pose(boss, TITLE).glow(), "full glow");
                    helper.assertTrue(state.placed.isRemoved(), "took its things with it");
                    state.breaksAfter = Float.MAX_VALUE;
                    Behaviors.startMove(boss, "vulnerable");
                });
        helper.runAtTickTime(58, () -> same(helper, 1, state.endings.size(), "not yet"));
        helper.runAtTickTime(
                65,
                () -> {
                    same(helper, List.of("BROKEN", "RAN_OUT"), state.endings, "in time");
                    same(helper, 40, state.endedAt, "its length");
                    done(helper, boss);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void walksOrStandsAsTheStateChooses(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        boss.setNoAi(false);
        TestExposure state = TestExposure.give(boss);
        state.ticks = 1000;
        // Its own goals would take it to this cow.
        Mob cow = victim(helper, new BlockPos(7, 2, 7));
        cow.setInvulnerable(true);
        boss.setTarget(cow);
        Behaviors.startMove(boss, "vulnerable");
        Vec3 start = boss.position();
        Vec3 aside = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 6)));
        state.walkTo = aside;
        Vec3[] stood = {start};
        helper.runAtTickTime(
                30,
                () -> {
                    near(helper, 0, boss.position().subtract(start).horizontalDistance(), "held");
                    state.control = "STEERED";
                    state.walkTo = null;
                });
        helper.runAtTickTime(
                33,
                () -> {
                    boss.getNavigation().stop();
                    stood[0] = boss.position();
                });
        helper.runAtTickTime(
                60,
                () -> {
                    helper.assertTrue(
                            boss.position().distanceTo(stood[0]) < 0.5, "its goals choose nothing");
                    state.walkTo = aside;
                });
        helper.runAtTickTime(
                120,
                () -> {
                    helper.assertTrue(
                            boss.position().distanceTo(aside) < 1.5, "walked where it was sent");
                    state.walkTo = null;
                    state.control = "FREE";
                    boss.setTarget(cow);
                });
        helper.runAtTickTime(
                180,
                () -> {
                    helper.assertTrue(boss.distanceTo(cow) < 3, "its goals chose the way");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void deathKillAndUnloadingUndoIt(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        TestExposure state = TestExposure.give(boss);
        Behaviors.startMove(boss, "vulnerable");
        helper.assertTrue(
                !boss.getAttributes()
                        .getInstance(
                                net.minecraft.world.entity.ai.attributes.Attributes
                                        .KNOCKBACK_RESISTANCE)
                        .getModifiers()
                        .isEmpty(),
                "held");
        // What the world saves of it, as a restart would find it.
        CompoundTag saved = new CompoundTag();
        boss.saveWithoutId(saved);
        CompoundTag display = new CompoundTag();
        state.placed.save(display);

        boss.kill();
        same(helper, List.of("CUT_SHORT"), state.endings, "/kill");

        Mob dying = boss(helper);
        TestExposure death = TestExposure.give(dying);
        Behaviors.startMove(dying, "vulnerable");
        dying.hurt(helper.getLevel().damageSources().magic(), 10_000);
        same(helper, List.of("CUT_SHORT"), death.endings, "death");

        Mob leaving = boss(helper);
        TestExposure unload = TestExposure.give(leaving);
        Behaviors.startMove(leaving, "vulnerable");
        leaving.discard();
        same(helper, List.of("CUT_SHORT"), unload.endings, "gone from the world");

        helper.runAtTickTime(
                10,
                () -> {
                    for (TestExposure each : List.of(state, death, unload)) {
                        helper.assertTrue(each.placed.isRemoved(), "display removed");
                    }
                    // A crash leaves the saved one behind.
                    Entity found =
                            EntityType.loadEntityRecursive(
                                    display, helper.getLevel(), entity -> entity);
                    found.setUUID(java.util.UUID.randomUUID());
                    helper.getLevel().addFreshEntity(found);
                    Mob loaded = EntityType.ZOMBIE.create(helper.getLevel());
                    loaded.load(saved);
                    loaded.setUUID(java.util.UUID.randomUUID());
                    helper.getLevel().addFreshEntity(loaded);
                    helper.assertTrue(!Behaviors.isExposed(loaded), "back to normal");
                    near(
                            helper,
                            1.75,
                            1.75
                                    * Behaviors.incomingDamageMultiplier(
                                            loaded, helper.getLevel().damageSources().magic()),
                            "normal damage");
                    helper.runAfterDelay(
                            3,
                            () -> {
                                helper.assertTrue(found.isRemoved(), "leftover removed");
                                done(helper, loaded);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void enragingWaitsAndABossWithoutAStateHasNone(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        TestExposure state = TestExposure.give(boss);
        state.ticks = 30;
        Cooldowns.start(boss, "move.enrage", 0);
        Behaviors.startMove(boss, "vulnerable");
        boss.setHealth(boss.getMaxHealth() * 0.2F);
        // One whose title has no state.
        Mob plain = boss(helper);
        TestExposure.none(plain);
        helper.assertTrue(!Behaviors.startMove(plain, "vulnerable"), "nothing to start");
        TestExposure.movesDone(plain, 5);
        helper.runAtTickTime(
                20,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "no roar yet");
                    helper.assertTrue(!Behaviors.isExposed(plain), "never");
                    helper.assertTrue(Behaviors.startMove(plain, "grasping_dead"), "still attacks");
                });
        // The state ends, and then a second of pause.
        helper.runAtTickTime(
                60,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(boss), "roars now");
                    done(helper, boss, plain);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void switchesTheWardOfTheCongregationOff(GameTestHelper helper) {
        floor(helper);
        Mob boss = spawn(helper, EntityType.EVOKER, Tier.NETHERITE, Keywords.ARCHSUMMONER);
        TestMobs.onlyMoves(boss, Keywords.ARCHSUMMONER, "dark_congregation");
        TestExposure state = TestExposure.give(boss);
        state.ticks = 30;
        Behaviors.startMove(boss, "dark_congregation");
        helper.runAtTickTime(
                75,
                () -> {
                    helper.assertTrue(!Summons.of(boss).isEmpty(), "servants");
                    helper.assertTrue(boss.hasEffect(MobEffects.DAMAGE_RESISTANCE), "warded");
                    Behaviors.startMove(boss, "vulnerable");
                });
        helper.runAtTickTime(
                85,
                () -> {
                    helper.assertTrue(!boss.hasEffect(MobEffects.DAMAGE_RESISTANCE), "no ward");
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss);
                });
    }

    /** A boss that uses no move by itself. */
    private static Mob boss(GameTestHelper helper) {
        Mob boss = spawn(helper, EntityType.ZOMBIE, Tier.NETHERITE, TITLE);
        TestMobs.onlyMoves(boss, TITLE);
        return boss;
    }

    private static Mob victim(GameTestHelper helper, BlockPos pos) {
        Mob cow = helper.spawn(EntityType.COW, pos);
        cow.setNoAi(true);
        return cow;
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
