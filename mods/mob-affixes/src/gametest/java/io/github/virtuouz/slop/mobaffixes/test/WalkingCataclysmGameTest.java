package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Walking Cataclysm's ranged and area moves. */
public final class WalkingCataclysmGameTest implements FabricGameTest {
    private static final BlockPos BOSS = new BlockPos(4, 2, 0);
    private static final BlockPos VICTIM = new BlockPos(4, 2, 5);
    // A move starts the tick after the target is set.
    private static final int START = 2;
    private static final int BREATH = START + 30;
    private static final int SPIT = START + 20;
    private static final int STAMP = START + 30;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void magmaBreathBurnsAfterItsWarning(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "magma_breath", false);
        helper.runAtTickTime(
                BREATH - 2,
                () -> {
                    fight.unhurt("no damage before the strike");
                    same(helper, "magma_breath", fight.animation(), "animation");
                });
        helper.runAtTickTime(
                BREATH + 45,
                () -> {
                    helper.assertTrue(fight.lost() > 0, "in the fire");
                    helper.assertTrue(fight.cow.isOnFire(), "set on fire");
                    fight.finish();
                });
    }

    /** It doesn't turn once it has locked: beside it is safe. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void magmaBreathDoesNotFollow(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "magma_breath", false);
        helper.runAtTickTime(BREATH - 6, () -> fight.move(2.5, 1.2));
        helper.runAtTickTime(BREATH + 20, () -> fight.move(-2.5, 1));
        helper.runAtTickTime(
                BREATH + 45,
                () -> {
                    fight.unhurt("outside the cone");
                    fight.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void magmaBreathIsStoppedByAWall(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "magma_breath", false);
        helper.runAtTickTime(
                10,
                () -> {
                    for (int x = 0; x < 8; x++) {
                        for (int y = 2; y < 6; y++) {
                            helper.setBlock(x, y, 3, Blocks.STONE);
                        }
                    }
                });
        helper.runAtTickTime(
                BREATH + 45,
                () -> {
                    fight.unhurt("behind cover");
                    fight.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void dyingStopsTheMagmaBreath(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "magma_breath", false);
        helper.runAtTickTime(BREATH - 5, fight::kill);
        helper.runAtTickTime(
                BREATH + 45,
                () -> {
                    fight.unhurt("a dead boss breathes nothing");
                    fight.finish();
                });
    }

    /** Spent after the big blast: slumped for three seconds, and it takes far more damage. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void cataclysmLeavesItBurntOut(GameTestHelper helper) {
        burnout(helper, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250)
    public void enragedBurnoutComesLaterAndIsShorter(GameTestHelper helper) {
        burnout(helper, true);
    }

    private static void burnout(GameTestHelper helper, boolean enraged) {
        Fight fight = Fight.of(helper, "cataclysm", enraged);
        // High up and alone, so that the blast reaches nothing.
        fight.boss.setPos(
                fight.boss.getX(), fight.boss.getY() + (enraged ? 60 : 30), fight.boss.getZ());
        fight.boss.setNoGravity(true);
        // The roar comes first when enraged, then a pause.
        int lit = enraged ? START + 58 : START;
        int blast = lit + 62; // long enough to walk out of the blast
        helper.runAtTickTime(lit, ((Creeper) fight.boss)::ignite);
        int slump = blast + (enraged ? 74 : 6);
        int ticks = enraged ? 40 : 60;
        helper.runAtTickTime(
                blast - 3, () -> near(helper, 10, fight.damageFrom(10), "not burnt out yet"));
        helper.runAtTickTime(
                slump + 5,
                () -> {
                    same(helper, "burnout", fight.animation(), "animation");
                    near(helper, 17.5, fight.damageFrom(10), "vulnerable");
                });
        helper.runAtTickTime(
                slump + ticks - 4,
                () -> helper.assertTrue(Behaviors.isAttacking(fight.boss), "still slumped"));
        helper.runAtTickTime(
                slump + ticks + 4,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(fight.boss), "up again");
                    near(helper, 10, fight.damageFrom(10), "no longer vulnerable");
                    fight.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void emberSpitLeavesPoolsThatBurnOut(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "ember_spit", false);
        float[] health = {0};
        helper.runAtTickTime(SPIT - 2, () -> fight.unhurt("no damage before the strike"));
        helper.runAtTickTime(
                SPIT + 34,
                () -> {
                    helper.assertTrue(fight.lost() > 0, "the gob landed on it");
                    health[0] = fight.cow.getHealth();
                });
        helper.runAtTickTime(
                SPIT + 130,
                () -> {
                    helper.assertTrue(fight.cow.getHealth() < health[0], "the pool burns on");
                });
        helper.runAtTickTime(
                SPIT + 200,
                () -> {
                    fight.cow.clearFire();
                    health[0] = fight.cow.getHealth();
                });
        helper.runAtTickTime(
                SPIT + 230,
                () -> {
                    near(helper, health[0], fight.cow.getHealth(), "the pool is gone");
                    fight.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void emberSpitCanBeDodged(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "ember_spit", false);
        // After the marks stop following, between the middle one and the one beside it.
        helper.runAtTickTime(SPIT - 5, () -> fight.move(1.25, 2.5));
        helper.runAtTickTime(
                SPIT + 60,
                () -> {
                    fight.unhurt("not where it was aimed");
                    fight.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void dyingTakesTheGobsAway(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "ember_spit", false);
        helper.runAtTickTime(SPIT + 6, fight::kill);
        helper.runAtTickTime(
                SPIT + 60,
                () -> {
                    fight.unhurt("they went with their caster");
                    fight.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void fissureLaunchesWhoeverStandsOnIt(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "fissure", false);
        double[] top = {0};
        helper.onEachTick(() -> top[0] = Math.max(top[0], fight.cow.getY()));
        helper.runAtTickTime(
                STAMP - 2,
                () -> {
                    fight.unhurt("no damage before the strike");
                    same(helper, "fissure", fight.animation(), "animation");
                });
        helper.runAtTickTime(
                STAMP + 40,
                () -> {
                    float lost = fight.lost();
                    helper.assertTrue(lost > 11 && lost < 40, "erupted under it once: " + lost);
                    double floor = helper.absolutePos(VICTIM).getY();
                    helper.assertTrue(top[0] > floor + 1, "thrown up to " + (top[0] - floor));
                    fight.finish();
                });
    }

    /** A step to the side of the marked line is safe, unless an enraged one forks there. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void fissureCanBeSidestepped(GameTestHelper helper) {
        sidestep(helper, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void enragedFissureForks(GameTestHelper helper) {
        sidestep(helper, true);
    }

    private static void sidestep(GameTestHelper helper, boolean enraged) {
        Fight fight = Fight.of(helper, "fissure", enraged);
        // The roar comes first, then a pause.
        int strike = enraged ? STAMP + 58 : STAMP;
        // 30 degrees off the line, where a fork runs.
        helper.runAtTickTime(strike - 6, () -> fight.move(2.25, 3.9));
        helper.runAtTickTime(
                strike + 30,
                () -> {
                    if (enraged) {
                        helper.assertTrue(fight.lost() > 0, "the fork reaches it");
                    } else {
                        fight.unhurt("beside the crack");
                    }
                    fight.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void enrageRoarsWithoutHurting(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "enrage", true);
        fight.move(0, 1.5);
        helper.runAtTickTime(10, () -> same(helper, "enrage", fight.animation(), "animation"));
        helper.runAtTickTime(
                60,
                () -> {
                    fight.unhurt("only a show");
                    helper.assertTrue(!Behaviors.isAttacking(fight.boss), "over");
                    fight.finish();
                });
    }

    /** The boss at one end of a floor and a sturdy cow five blocks in front of it. */
    private record Fight(GameTestHelper helper, Mob boss, Mob cow, float full) {
        static Fight of(GameTestHelper helper, String move, boolean enraged) {
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    helper.setBlock(x, 1, z, Blocks.STONE);
                }
            }
            Mob boss =
                    spawn(helper, EntityType.CREEPER, Tier.NETHERITE, Keywords.WALKING_CATACLYSM);
            boss.setPos(Vec3.atBottomCenterOf(helper.absolutePos(BOSS)));
            boss.setOnGround(true);
            if (enraged) {
                boss.setHealth(boss.getMaxHealth() * 0.3F);
            }
            TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM, move);
            Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, VICTIM);
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            cow.setHealth(400);
            helper.runAtTickTime(START, () -> boss.setTarget(cow));
            return new Fight(helper, boss, cow, cow.getHealth());
        }

        /** Puts the cow this far to the side of the boss and in front of it. */
        void move(double side, double ahead) {
            Vec3 to = Vec3.atBottomCenterOf(helper.absolutePos(BOSS)).add(side, 0, ahead);
            cow.teleportTo(to.x, to.y, to.z);
        }

        void kill() {
            boss.hurt(helper.getLevel().damageSources().generic(), 10000);
        }

        String animation() {
            return BossPoses.pose(boss, Keywords.WALKING_CATACLYSM).move();
        }

        float lost() {
            return full - cow.getHealth();
        }

        /** Health lost to magic, which armor doesn't stop. */
        float damageFrom(float amount) {
            boss.invulnerableTime = 0;
            float before = boss.getHealth();
            boss.hurt(helper.getLevel().damageSources().magic(), amount);
            float lost = before - boss.getHealth();
            boss.setHealth(before);
            return lost;
        }

        void unhurt(String what) {
            near(helper, full, cow.getHealth(), what);
        }

        void finish() {
            boss.discard();
            cow.discard();
            helper.succeed();
        }
    }
}
