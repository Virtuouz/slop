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

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void voidPullDrawsItsTargetFourBlocks(GameTestHelper helper) {
        Fight fight = fight(helper, 130, 6);
        double[] before = new double[1];
        fight.start(START, "void_pull");
        helper.runAtTickTime(
                STRIKE - 1,
                () -> {
                    before[0] = fight.cow.distanceTo(fight.herald);
                    near(helper, 6, before[0], "not pulled early");
                });
        helper.runAtTickTime(
                STRIKE + 20,
                () -> {
                    double pulled = before[0] - fight.cow.distanceTo(fight.herald);
                    helper.assertTrue(pulled > 3 && pulled < 5, "pulled " + pulled);
                });
        fight.done(STRIKE + 22);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 200)
    public void aWallStopsThePullAndTheGaze(GameTestHelper helper) {
        Fight fight = fight(helper, 136, 6);
        fight.start(START, "void_pull");
        helper.runAtTickTime(STRIKE - 8, () -> fight.wall(Blocks.STONE));
        helper.runAtTickTime(
                STRIKE + 20,
                () -> {
                    near(helper, 6, fight.cow.distanceTo(fight.herald), "not pulled");
                    fight.wall(Blocks.AIR);
                });
        fight.start(70, "void_gaze");
        helper.runAtTickTime(92, () -> fight.wall(Blocks.STONE));
        fight.unhurt(70 + 30 + 45);
        helper.runAtTickTime(146, () -> fight.wall(Blocks.AIR));
        fight.done(148);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void voidGazeBurnsAndDarkens(GameTestHelper helper) {
        Fight fight = fight(helper, 142, 6);
        fight.start(START, "void_gaze");
        fight.unhurt(STRIKE - 1);
        helper.runAtTickTime(
                STRIKE + 4,
                () -> {
                    helper.assertTrue(fight.cow.getHealth() < HEALTH, "burned");
                    same(helper, true, fight.cow.hasEffect(MobEffects.DARKNESS), "darkness");
                });
        fight.done(STRIKE + 6);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void aShieldBlocksTheGaze(GameTestHelper helper) {
        Fight fight = fight(helper, 148, 6);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, POS);
        husk.setPos(fight.home.x, fight.home.y, fight.home.z + 6);
        husk.setPersistenceRequired();
        husk.setYRot(180);
        husk.setYHeadRot(180);
        husk.setYBodyRot(180);
        husk.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        husk.startUsingItem(InteractionHand.OFF_HAND);
        fight.cow.discard();
        helper.runAtTickTime(1, () -> fight.herald.setTarget(husk));
        fight.start(START, "void_gaze");
        helper.runAtTickTime(
                STRIKE + 30,
                () -> {
                    same(helper, husk.getMaxHealth(), husk.getHealth(), "blocked");
                    husk.discard();
                });
        fight.done(STRIKE + 32);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 150)
    public void riftOrbsDriftOutOneAfterAnother(GameTestHelper helper) {
        Fight fight = fight(helper, 154, 6);
        int[] hits = fight.countHits();
        boolean[] floated = new boolean[1];
        helper.onEachTick(() -> floated[0] |= fight.cow.hasEffect(MobEffects.LEVITATION));
        fight.start(START, "rift_orbs");
        fight.unhurt(START + 20);
        helper.runAtTickTime(
                120,
                () -> {
                    same(helper, 3, hits[0], "orbs that hit");
                    same(helper, true, floated[0], "levitation");
                });
        fight.done(121);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 150)
    public void enragedHeraldThrowsMoreOrbs(GameTestHelper helper) {
        Fight fight = fight(helper, 160, 6);
        fight.enrage();
        int[] hits = fight.countHits();
        fight.start(START, "rift_orbs");
        helper.runAtTickTime(
                140, () -> helper.assertTrue(hits[0] > 3, "orbs that hit: " + hits[0]));
        fight.done(141);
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
    public void umbralRiftsCollapseOneAfterAnother(GameTestHelper helper) {
        Fight fight = fight(helper, 172, 6);
        long[] start = new long[1];
        helper.runAtTickTime(START, () -> start[0] = helper.getLevel().getGameTime());
        fight.start(START, "umbral_rifts");
        fight.unhurt(STRIKE - 1);
        // From the middle mark to the first of those around it, after they stopped moving.
        helper.runAtTickTime(
                STRIKE - 5,
                () -> {
                    double angle = start[0] * 0.7 + Math.PI * 2 / 3;
                    fight.put(Math.cos(angle) * 3.4, 6 + Math.sin(angle) * 3.4);
                });
        fight.unhurt(STRIKE + 5);
        helper.runAtTickTime(
                STRIKE + 9, () -> helper.assertTrue(fight.cow.getHealth() < HEALTH, "second rift"));
        fight.done(STRIKE + 10);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 200)
    public void umbralRiftsHitThoseWhoStayAndSpareThoseWhoLeave(GameTestHelper helper) {
        Fight fight = fight(helper, 178, 6);
        int[] hits = fight.countHits();
        fight.start(START, "umbral_rifts");
        fight.unhurt(STRIKE - 1);
        helper.runAtTickTime(
                STRIKE + 30,
                () -> {
                    same(helper, 1, hits[0], "hurt once a cast");
                    fight.reset(6);
                });
        fight.start(100, "umbral_rifts");
        helper.runAtTickTime(100 + 25, () -> fight.put(7, 6));
        fight.unhurt(100 + 60);
        fight.done(161);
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

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void dyingCancelsTheWarning(GameTestHelper helper) {
        Fight fight = fight(helper, 190, 6);
        fight.start(START, "umbral_rifts");
        helper.runAtTickTime(STRIKE - 10, () -> fight.herald.kill());
        fight.unhurt(STRIKE + 30);
        fight.done(STRIKE + 31);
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
                }
                last[0] = cow.getHealth();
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
