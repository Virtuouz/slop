package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Every move starts at tick 5, so one with 1.5 s of warning strikes at tick 35. */
public final class VoidHeraldGameTest implements FabricGameTest {
    private static final String BATCH = "void_herald";
    private static final int START = 5;
    private static final int STRIKE = START + 30;
    private static final double HEALTH = 500;
    // The herald stands this far north, so that what it fights stays where entities tick.
    private static final int NORTH = 3;

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 200)
    public void swipeRakesOnlyWhatIsInFront(GameTestHelper helper) {
        Fight fight = fight(helper, 100, 2);
        int strike = START + 10;
        fight.start(START, "swipe");
        fight.unhurt(strike - 1);
        helper.runAtTickTime(
                strike + 2,
                () -> {
                    fight.helper.assertTrue(fight.cow.getHealth() < HEALTH, "swiped");
                    fight.reset(2);
                });
        fight.start(60, "swipe");
        // Behind it just before the claws come, faster than it can turn.
        helper.runAtTickTime(69, () -> fight.put(0, -2));
        fight.unhurt(75);
        fight.done(76);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void veilStepsBehindAndBlindsAfterAWarning(GameTestHelper helper) {
        Fight fight = fight(helper, 106, 5);
        fight.start(START, "veil");
        helper.runAtTickTime(
                STRIKE - 1,
                () -> {
                    same(helper, fight.home, fight.herald.position(), "still warning");
                    same(helper, false, fight.cow.hasEffect(MobEffects.BLINDNESS), "blind early");
                });
        fight.unhurt(STRIKE - 1);
        helper.runAtTickTime(
                STRIKE + 2,
                () -> {
                    helper.assertTrue(fight.herald.getZ() < fight.cow.getZ() - 1, "behind it");
                    helper.assertTrue(fight.cow.getHealth() < HEALTH, "struck");
                    same(helper, true, fight.cow.hasEffect(MobEffects.BLINDNESS), "blind");
                });
        fight.done(STRIKE + 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void veilMissesThoseWhoLeaveTheMark(GameTestHelper helper) {
        Fight fight = fight(helper, 112, 5);
        fight.start(START, "veil");
        // The mark has stopped following by now.
        helper.runAtTickTime(STRIKE - 8, () -> fight.put(3, 5));
        fight.unhurt(STRIKE + 3);
        helper.runAtTickTime(
                STRIKE + 3,
                () -> same(helper, false, fight.cow.hasEffect(MobEffects.BLINDNESS), "blind"));
        fight.done(STRIKE + 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void enragedVeilBlinksTwiceAndStrikesOnce(GameTestHelper helper) {
        Fight fight = fight(helper, 118, 5);
        fight.enrage();
        fight.start(START, "veil");
        Vec3[] feint = new Vec3[1];
        helper.runAtTickTime(
                START + 15,
                () -> {
                    feint[0] = fight.herald.position();
                    helper.assertTrue(feint[0].distanceTo(fight.home) > 1, "first blink");
                });
        fight.unhurt(STRIKE - 1);
        helper.runAtTickTime(
                STRIKE + 2,
                () -> {
                    helper.assertTrue(
                            fight.herald.position().distanceTo(feint[0]) > 1, "second blink");
                    helper.assertTrue(fight.herald.getZ() < fight.cow.getZ() - 1, "behind it");
                    helper.assertTrue(fight.cow.getHealth() < HEALTH, "struck");
                });
        fight.done(STRIKE + 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void veilNeedsSomewhereToStand(GameTestHelper helper) {
        Fight fight = fight(helper, 124, 5);
        helper.runAtTickTime(
                1,
                () -> {
                    // Only what they stand on is left.
                    fight.floor(Blocks.AIR);
                    helper.setBlock(POS.above(123).north(NORTH), Blocks.STONE);
                    helper.setBlock(POS.above(123).south(5 - NORTH), Blocks.STONE);
                    Cooldowns.start(fight.herald, "move.veil", 0);
                });
        helper.runAtTickTime(
                60,
                () -> {
                    same(helper, fight.home, fight.herald.position(), "no safe spot");
                    same(helper, true, Cooldowns.ready(fight.herald, "move.veil"), "not used");
                    helper.setBlock(POS.above(123).north(NORTH), Blocks.AIR);
                    helper.setBlock(POS.above(123).south(5 - NORTH), Blocks.AIR);
                });
        fight.done(61);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 200)
    public void voidPullDragsItsTargetAsideIntoAHoleThatCollapses(GameTestHelper helper) {
        Fight fight = fight(helper, 130, 6);
        fight.start(START, "void_pull");
        helper.runAtTickTime(
                STRIKE - 1,
                () -> near(helper, fight.home.x, fight.cow.getX(), "not dragged early"));
        // It is dragged in long before the hole falls shut.
        fight.unhurt(STRIKE + 55);
        helper.runAtTickTime(
                STRIKE + 55,
                () ->
                        helper.assertTrue(
                                Math.abs(fight.cow.getX() - fight.home.x) > 3,
                                "dragged aside " + (fight.cow.getX() - fight.home.x)));
        helper.runAtTickTime(
                STRIKE + 65,
                () -> helper.assertTrue(fight.cow.getHealth() < HEALTH, "collapsed on it"));
        fight.done(STRIKE + 66);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 200)
    public void leavingTheMiddleEscapesTheCollapse(GameTestHelper helper) {
        Fight fight = fight(helper, 136, 6);
        fight.start(START, "void_pull");
        // Back to where it stood, which is outside the middle.
        helper.runAtTickTime(STRIKE + 57, () -> fight.put(0, 6));
        fight.unhurt(STRIKE + 70);
        fight.done(STRIKE + 71);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void voidGazeBurnsOnlyThoseWhoLook(GameTestHelper helper) {
        Fight fight = fight(helper, 142, 6);
        fight.start(START, "void_gaze");
        fight.unhurt(STRIKE - 1);
        // Looking away from it, as after a reset.
        fight.unhurt(STRIKE + 20);
        helper.runAtTickTime(STRIKE + 20, () -> fight.look(180));
        helper.runAtTickTime(
                STRIKE + 32,
                () -> {
                    helper.assertTrue(fight.cow.getHealth() < HEALTH, "burned for looking");
                    same(helper, true, fight.cow.hasEffect(MobEffects.DARKNESS), "darkness");
                });
        fight.done(STRIKE + 34);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void aWallHidesTheGaze(GameTestHelper helper) {
        Fight fight = fight(helper, 148, 6);
        fight.start(START, "void_gaze");
        helper.runAtTickTime(
                10,
                () -> {
                    fight.wall(Blocks.STONE);
                    fight.look(180);
                });
        fight.unhurt(STRIKE + 42);
        helper.runAtTickTime(STRIKE + 42, () -> fight.wall(Blocks.AIR));
        fight.done(STRIKE + 44);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void aShieldDoesNotHelpAgainstTheGaze(GameTestHelper helper) {
        Fight fight = fight(helper, 178, 6);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, POS);
        husk.setPos(fight.home.x, fight.home.y, fight.home.z + 5);
        husk.setPersistenceRequired();
        husk.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        husk.startUsingItem(InteractionHand.OFF_HAND);
        float health = husk.getHealth();
        fight.cow.discard();
        helper.onEachTick(() -> {
            husk.setYRot(180);
            husk.setYHeadRot(180);
            husk.setYBodyRot(180);
            husk.setXRot(-10);
        });
        helper.runAtTickTime(1, () -> fight.herald.setTarget(husk));
        fight.start(START, "void_gaze");
        helper.runAtTickTime(
                STRIKE + 4,
                () -> {
                    helper.assertTrue(husk.isBlocking(), "holding its shield up");
                    helper.assertTrue(husk.getHealth() < health, "burned anyway");
                    husk.discard();
                });
        fight.done(STRIKE + 6);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 220)
    public void riftOrbsDriftOutOneAfterAnother(GameTestHelper helper) {
        Fight fight = fight(helper, 154, 6);
        int[] hits = fight.countHits();
        boolean[] floated = new boolean[1];
        helper.onEachTick(() -> floated[0] |= fight.cow.hasEffect(MobEffects.LEVITATION));
        fight.start(START, "rift_orbs");
        fight.unhurt(START + 20);
        helper.runAtTickTime(
                180,
                () -> {
                    same(helper, 3, hits[0], "orbs that hit");
                    same(helper, true, floated[0], "levitation");
                });
        fight.done(181);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 220)
    public void enragedHeraldThrowsMoreOrbs(GameTestHelper helper) {
        Fight fight = fight(helper, 160, 6);
        fight.enrage();
        int[] hits = fight.countHits();
        fight.start(START, "rift_orbs");
        helper.runAtTickTime(200, () -> same(helper, 5, hits[0], "orbs that hit"));
        fight.done(201);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 150)
    public void aWallStopsTheOrbs(GameTestHelper helper) {
        Fight fight = fight(helper, 166, 6);
        fight.start(START, "rift_orbs");
        // Tall and wide enough that the curve can't get around it.
        helper.runAtTickTime(10, () -> fight.wall(Blocks.STONE));
        fight.unhurt(120);
        helper.runAtTickTime(120, () -> fight.wall(Blocks.AIR));
        fight.done(121);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void enrageRoarsWithoutDoingDamage(GameTestHelper helper) {
        Fight fight = fight(helper, 184, 3);
        helper.runAtTickTime(
                START,
                () -> {
                    Cooldowns.start(fight.herald, "move.enrage", 0);
                    fight.enrage();
                });
        helper.runAtTickTime(
                START + 5,
                () ->
                        same(
                                helper,
                                "enrage",
                                BossPoses.pose(fight.herald, Keywords.VOID_HERALD).move(),
                                "roaring"));
        fight.unhurt(START + 45);
        fight.done(START + 46);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 200)
    public void dyingClosesItsHole(GameTestHelper helper) {
        Fight fight = fight(helper, 190, 6);
        fight.start(START, "void_pull");
        helper.runAtTickTime(STRIKE + 20, () -> fight.herald.kill());
        fight.unhurt(STRIKE + 80);
        fight.done(STRIKE + 81);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 200)
    public void dyingTakesItsOrbsWithIt(GameTestHelper helper) {
        Fight fight = fight(helper, 196, 6);
        fight.start(START, "rift_orbs");
        // The first orb is on its way.
        helper.runAtTickTime(START + 23, () -> fight.herald.kill());
        fight.unhurt(100);
        fight.done(101);
    }

    /** A herald and a cow on a floor of their own, the cow south of it. */
    private static Fight fight(GameTestHelper helper, int height, int apart) {
        Fight fight = new Fight(helper, height);
        fight.floor(Blocks.STONE);
        fight.herald = spawn(helper, EntityType.ENDERMAN, Tier.NETHERITE, Keywords.VOID_HERALD);
        fight.herald.setPos(
                fight.herald.getX(), fight.herald.getY() + height, fight.herald.getZ() - NORTH);
        TestMobs.onlyMoves(fight.herald, Keywords.VOID_HERALD);
        fight.home = fight.herald.position();
        fight.cow = helper.spawnWithNoFreeWill(EntityType.COW, POS);
        fight.cow.setPersistenceRequired();
        // Has to survive a miniboss's hits.
        fight.cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
        fight.reset(apart);
        fight.herald.setTarget(fight.cow);
        return fight;
    }

    private static final class Fight {
        final GameTestHelper helper;
        final int height;
        Mob herald;
        Mob cow;
        Vec3 home;

        Fight(GameTestHelper helper, int height) {
            this.helper = helper;
            this.height = height;
        }

        /** Places the cow this far east and south of where the herald began. */
        void put(double x, double z) {
            cow.teleportTo(home.x + x, home.y, home.z + z);
            cow.setDeltaMovement(Vec3.ZERO);
        }

        /** Unhurt, south of the herald and looking away from it. */
        void reset(int apart) {
            put(0, apart);
            cow.setYRot(0);
            cow.setYHeadRot(0);
            cow.setHealth((float) HEALTH);
            cow.invulnerableTime = 0;
        }

        /** Turns the cow. 180 faces the herald, 0 faces away. */
        void look(float yaw) {
            cow.setYRot(yaw);
            cow.setYHeadRot(yaw);
            cow.setYBodyRot(yaw);
        }

        void enrage() {
            herald.setHealth(herald.getMaxHealth() * 0.2F);
        }

        void start(int tick, String move) {
            helper.runAtTickTime(
                    tick,
                    () -> {
                        helper.assertTrue(Behaviors.startMove(herald, move), "started " + move);
                        // Starting it gave it a short cooldown, after which it would go again.
                        TestMobs.onlyMoves(herald, Keywords.VOID_HERALD);
                    });
        }

        void unhurt(int tick) {
            helper.runAtTickTime(
                    tick, () -> same(helper, (float) HEALTH, cow.getHealth(), "cow's health"));
        }

        /** Counts in [0] how often the cow loses health. */
        int[] countHits() {
            int[] hits = new int[1];
            float[] last = {(float) HEALTH};
            helper.onEachTick(() -> {
                if (cow.getHealth() < last[0]) {
                    hits[0]++;
                    // Each one knocks it further back, and in the end off the floor.
                    put(0, 6);
                }
                last[0] = cow.getHealth();
                // So two that arrive close together both count.
                cow.invulnerableTime = 0;
            });
            return hits;
        }

        void floor(Block block) {
            for (int x = -3; x <= 11; x++) {
                for (int z = -3; z <= 15; z++) {
                    helper.setBlock(new BlockPos(x, height + 1, z), block);
                }
            }
        }

        /** Between the two, when they are 6 apart. */
        void wall(Block block) {
            for (int x = 0; x <= 8; x++) {
                for (int y = 0; y < 7; y++) {
                    helper.setBlock(new BlockPos(x, height + 2 + y, POS.getZ()), block);
                }
            }
        }

        void done(int tick) {
            helper.runAtTickTime(
                    tick,
                    () -> {
                        herald.discard();
                        cow.discard();
                        floor(Blocks.AIR);
                        helper.succeed();
                    });
        }
    }
}
