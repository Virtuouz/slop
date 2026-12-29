package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.TestExposure;
import io.github.virtuouz.slop.mobaffixes.behavior.Values;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.PathType;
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
    private static final String BURNT = "burnt_out";
    private static final String RAIN = "burnt_out_rain";
    // Places of its own, clear of those of GiantsGameTest.
    private static final int ARENAS = 500;
    private static final BlockPos ROOM_BOSS = new BlockPos(4, 2, 4);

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

    /** While it hauls itself up nothing hurts it, and then it is done with that. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BURNT)
    public void worldEnderCantBeHurtUntilItHasArrived(GameTestHelper helper) {
        Creeper boss =
                TestMobs.spawn(
                        helper, EntityType.CREEPER, Tier.NETHER_STAR, Keywords.WALKING_CATACLYSM);
        Behaviors.arrive(boss);
        float full = boss.getHealth();
        helper.runAtTickTime(
                10,
                () -> {
                    boss.hurt(boss.damageSources().generic(), 20);
                    helper.assertTrue(boss.getHealth() == full, "hurt while arriving");
                    String move = BossPoses.pose(boss, Keywords.WALKING_CATACLYSM).move();
                    helper.assertTrue(move.equals("spawn"), "playing " + move);
                });
        helper.runAtTickTime(
                80,
                () -> {
                    String move = BossPoses.pose(boss, Keywords.WALKING_CATACLYSM).move();
                    helper.assertTrue(move.isEmpty(), "still playing " + move);
                    boss.hurt(boss.damageSources().generic(), 20);
                    helper.assertTrue(boss.getHealth() < full, "not hurt after arriving");
                    boss.discard();
                    helper.succeed();
                });
    }

    /** Players see it swell and flash by the fuse, so that has to last as long as the warning. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BURNT)
    public void cataclysmFuseLastsAsLongAsItsWarning(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "cataclysm", false);
        helper.runAtTickTime(
                START + 5,
                () -> {
                    CompoundTag saved = fight.boss.saveWithoutId(new CompoundTag());
                    same(
                            helper,
                            ticksOf("cataclysm_windup_seconds"),
                            (int) saved.getShort("Fuse"),
                            "fuse in ticks");
                    fight.finish();
                });
    }

    /** The blast spends all its heat: it burns out for eight seconds and takes far more damage. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = BURNT)
    public void cataclysmLeavesItBurntOut(GameTestHelper helper) {
        burnout(helper, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 460, batch = BURNT)
    public void enragedBurnoutComesAfterThePulses(GameTestHelper helper) {
        burnout(helper, true);
    }

    /** A time as the game has it, where a warning is as long as it takes to get away. */
    private static int ticksOf(String name) {
        return new Values(Keywords.WALKING_CATACLYSM).ticks(name);
    }

    private static void burnout(GameTestHelper helper, boolean enraged) {
        Fight fight = Fight.of(helper, "cataclysm", enraged);
        // High up and alone, so that the blast reaches nothing.
        fight.boss.setPos(
                fight.boss.getX(), fight.boss.getY() + (enraged ? 60 : 30), fight.boss.getZ());
        fight.boss.setNoGravity(true);
        // The roar comes first when enraged, then a pause.
        int lit = enraged ? START + 64 : START;
        int blast = lit + ticksOf("cataclysm_windup_seconds"); // time to walk out of it
        helper.runAtTickTime(lit, ((Creeper) fight.boss)::ignite);
        int cold = blast + (enraged ? 2 * ticksOf("pulse_windup_seconds") + 6 : 6);
        int ticks = ticksOf("vulnerable_seconds");
        helper.runAtTickTime(
                blast - 3, () -> near(helper, 10, fight.damageFrom(10), "not burnt out yet"));
        helper.runAtTickTime(
                cold - 3,
                () -> helper.assertTrue(!Behaviors.isExposed(fight.boss), "after the last blast"));
        helper.runAtTickTime(
                cold + 5,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(fight.boss), "burnt out");
                    same(helper, "burnout", fight.pose().loop(), "animation");
                    near(helper, 0, fight.pose().glow(), "dark");
                    near(helper, 15, fight.damageFrom(10), "vulnerable");
                });
        helper.runAtTickTime(
                cold + ticks - 4,
                () -> helper.assertTrue(Behaviors.isExposed(fight.boss), "still cold"));
        helper.runAtTickTime(
                cold + ticks + 4,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(fight.boss), "lit again");
                    near(helper, 1, fight.pose().glow(), "glowing");
                    near(helper, 10, fight.damageFrom(10), "no longer vulnerable");
                    fight.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = BURNT)
    public void specialMovesSpendItsHeat(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "ember_spit", false);
        // Three spent: this spit is the fourth.
        TestExposure.movesDone(fight.boss, 3);
        helper.runAtTickTime(
                SPIT + 31,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(fight.boss), "one heat left");
                    near(helper, 0.2, fight.pose().glow(), "dim");
                    helper.assertTrue(
                            Behaviors.startMove(fight.boss, "ember_spit"), "the fifth move");
                });
        helper.runAtTickTime(
                SPIT + 100,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(fight.boss), "out of heat");
                    fight.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BURNT)
    public void crawlsToTheNearestFireAndFlares(GameTestHelper helper) {
        Room room = Room.of(helper);
        // Magma in the floor: one two and a half blocks away, one five.
        helper.setBlock(3, 1, 4, Blocks.MAGMA_BLOCK);
        helper.setBlock(6, 1, 1, Blocks.MAGMA_BLOCK);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(2, 2, 4));
        cow.setNoAi(true);
        Mob bystander = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 5));
        bystander.setNoAi(true);
        float spared = bystander.getHealth();
        room.boss.setTarget(cow);
        float health = cow.getHealth();
        float full = room.boss.getHealth();
        room.whenRelit(
                () -> {
                    room.assertNear(3.5, 4.5, "the nearer fire");
                    near(helper, health, cow.getHealth(), "not before the flare strikes");
                    same(helper, "relight", room.pose().move(), "animation");
                    Vec3 stood = room.boss.position();
                    helper.runAfterDelay(
                            12,
                            () -> {
                                near(helper, health, cow.getHealth(), "still warning");
                                helper.assertTrue(
                                        room.boss.position().distanceTo(stood) < 0.1,
                                        "it stands where the ring is");
                            });
                },
                () -> {
                    helper.assertTrue(cow.getHealth() < health, "the flare burns those close");
                    helper.assertTrue(
                            cow.getDeltaMovement().y > 0 || cow.getY() > room.floor(),
                            "and throws them back");
                    helper.assertTrue(room.boss.getHealth() >= full, "but never itself");
                    near(helper, spared, bystander.getHealth(), "only its foes");
                    room.finish(cow, bystander);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 165, batch = BURNT)
    public void behemothRecoversAfterTheFlare(GameTestHelper helper) {
        relight(helper, Tier.NETHERITE, 50);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 165, batch = BURNT)
    public void worldEnderRecoversAfterTheFlare(GameTestHelper helper) {
        relight(helper, Tier.NETHER_STAR, 55);
    }

    private static void relight(GameTestHelper helper, Tier tier, int length) {
        Room room = Room.of(helper, tier);
        helper.setBlock(ROOM_BOSS.below(), Blocks.MAGMA_BLOCK);
        room.whenRelit(
                () -> {
                    same(helper, "relight", room.pose().move(), "flare");
                    same(helper, 25, room.pose().windUp(), "flare warning");
                    // New observers miss the name after impact. The warning resets on stop.
                    helper.runAfterDelay(
                            length - 2,
                            () -> same(helper, 25, room.pose().windUp(), "flare recovery"));
                    helper.runAfterDelay(
                            length + 1,
                            () -> {
                                same(helper, 0, room.pose().windUp(), "flare finished");
                                room.finish();
                            });
                },
                () -> same(helper, 25, room.pose().windUp(), "after the flare"));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = BURNT)
    public void doesNotWantFireBehindAWall(GameTestHelper helper) {
        Room room = Room.of(helper);
        for (int x = 0; x < 8; x++) {
            for (int y = 2; y < 6; y++) {
                helper.setBlock(x, y, 3, Blocks.STONE);
            }
        }
        // Nearer, but walled off, against farther but open.
        helper.setBlock(1, 1, 2, Blocks.MAGMA_BLOCK);
        helper.setBlock(6, 1, 6, Blocks.MAGMA_BLOCK);
        room.whenRelit(() -> room.assertNear(6.5, 6.5, "the open one"), () -> room.finish());
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BURNT)
    public void lavaRelightsIt(GameTestHelper helper) {
        touching(helper, Blocks.LAVA);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BURNT)
    public void aLitCampfireRelightsIt(GameTestHelper helper) {
        touching(helper, Blocks.CAMPFIRE);
    }

    private static void touching(GameTestHelper helper, Block fire) {
        Room room = Room.of(helper);
        BlockPos beside = ROOM_BOSS.offset(1, 0, 0);
        helper.setBlock(beside, fire);
        float full = room.boss.getHealth();
        room.whenRelit(
                () -> {},
                () -> {
                    helper.assertTrue(room.boss.getHealth() >= full, "fire doesn't harm it");
                    helper.setBlock(beside, Blocks.AIR);
                    room.finish();
                });
    }

    /** Its own pool far off stays alight, and it can still crawl there. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = BURNT)
    public void aFarPoolStillBurnsAndRelightsIt(GameTestHelper helper) {
        Fight fight = walled(helper, "ember_spit", new BlockPos(1, 2, 1), new BlockPos(6, 2, 6));
        // Over eight blocks from the middle pool. The others are beyond the walls.
        Vec3 pool = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(6, 2, 6)));
        Vec3 from = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 2, 0)));
        boolean[] cold = {false, false};
        helper.runAtTickTime(
                SPIT + 40,
                () -> {
                    fight.cow.discard();
                    fight.boss.setPos(from.add(0.2, 0, 0.2));
                    fight.boss.setNoAi(false);
                    helper.assertTrue(Behaviors.startMove(fight.boss, "vulnerable"), "the command");
                    cold[0] = true;
                });
        helper.onEachTick(() -> {
            if (cold[0] && !cold[1] && !Behaviors.isExposed(fight.boss)) {
                cold[1] = true;
                double off = fight.boss.position().distanceTo(pool);
                helper.assertTrue(off < 3.5, "relit at the pool: " + off + " away");
                fight.finish();
            }
        });
        helper.runAtTickTime(
                SPIT + 180, () -> helper.assertTrue(cold[1], "never reached the pool"));
    }

    /**
     * A long leap: the start of its trail stays alight, but can't light it again for three seconds.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = BURNT)
    public void aLongLungeAsItsLastMoveDoesNotRelightItAtOnce(GameTestHelper helper) {
        // Corner to corner, a little over nine blocks.
        Fight fight = Fight.of(helper, "lunge", false);
        fight.boss.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 2, 0))));
        fight.cow.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(7, 2, 6))));
        fight.boss.setNoAi(false);
        TestExposure.movesDone(fight.boss, 4);
        // Where it will land is fixed by now: nobody is left there to burn.
        helper.runAtTickTime(
                START + 26,
                () -> {
                    Vec3 aside = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 6)));
                    fight.cow.teleportTo(aside.x, aside.y, aside.z);
                });
        // In the second tick it is cold, it is put back on the far part of its own trail.
        List<Vec3> flown = new ArrayList<>();
        int[] cold = {0};
        helper.onEachTick(() -> {
            if (!Behaviors.isExposed(fight.boss)) {
                if (cold[0] == 0) {
                    flown.add(fight.boss.position());
                    return;
                }
                helper.assertTrue(cold[0] >= 60, "relit after " + cold[0] + " ticks");
                fight.finish();
                return;
            }
            if (++cold[0] == 2) {
                Vec3 landed = fight.boss.position();
                // In flight and well beyond the snuff radius, so fire is left there.
                Vec3 far =
                        flown.stream()
                                .filter(at -> at.y > fight.boss.getY() + 0.5)
                                .filter(at -> horizontal(at, landed) > 6)
                                .findFirst()
                                .orElse(null);
                helper.assertTrue(far != null, "it leapt far enough to leave fire");
                fight.boss.setPos(far.x, landed.y, far.z);
                fight.boss.setNoAi(true);
            }
            helper.assertTrue(cold[0] < 80, "the far part of the trail still burns");
        });
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        return a.subtract(b).horizontalDistance();
    }

    /** Its gobs are still in the air as it goes cold: they go out where they land. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = BURNT)
    public void anEmberSpitAsItsLastMoveDoesNotRelightItAtOnce(GameTestHelper helper) {
        Fight fight = walled(helper, "ember_spit", new BlockPos(4, 2, 1), new BlockPos(4, 2, 5));
        // Or the gob sets it alight, and a burning creature is fire of another kind.
        fight.cow.setInvulnerable(true);
        TestExposure.movesDone(fight.boss, 4);
        // Its legs come once it is spitting: a step closer first and the target is too near.
        helper.runAtTickTime(START + 5, () -> fight.boss.setNoAi(false));
        coldForThreeSeconds(helper, fight);
    }

    private static void coldForThreeSeconds(GameTestHelper helper, Fight fight) {
        int[] cold = {0};
        helper.onEachTick(() -> {
            if (Behaviors.isExposed(fight.boss)) {
                cold[0]++;
            } else if (cold[0] > 0 && cold[0] < 60) {
                helper.fail("relit after " + cold[0] + " ticks");
            }
            if (cold[0] == 60) {
                fight.finish();
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BURNT)
    public void theGroundAtItsFeetGoesOutAsItGoesCold(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "fissure", false);
        Vec3 crack = Vec3.atBottomCenterOf(helper.absolutePos(BOSS)).add(0, 0, 2.5);
        helper.runAtTickTime(
                STAMP + 30,
                () -> {
                    fight.boss.setPos(crack);
                    fight.move(3, 6);
                    helper.assertTrue(Behaviors.startMove(fight.boss, "vulnerable"), "the command");
                });
        helper.runAtTickTime(
                STAMP + 110,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(fight.boss), "it went out");
                    fight.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 350, batch = BURNT)
    public void theGroundFartherOffRelightsItUntilTheFlamesAreOut(GameTestHelper helper) {
        Fight fight = Fight.of(helper, "fissure", false);
        Vec3 crack = Vec3.atBottomCenterOf(helper.absolutePos(BOSS)).add(0, 0, 2.5);
        // It goes cold well above the crack, out of reach of it, and is then put on it.
        Runnable goCold =
                () -> {
                    fight.boss.setPos(crack.add(0, 10, 0));
                    fight.move(3, 6);
                    helper.assertTrue(Behaviors.startMove(fight.boss, "vulnerable"), "the command");
                    fight.boss.setPos(crack);
                };
        // Two objects: the helper keeps only one time for each.
        helper.runAtTickTime(STAMP + 30, goCold::run);
        helper.runAtTickTime(
                STAMP + 80,
                () -> helper.assertTrue(Behaviors.isExposed(fight.boss), "not in the grace"));
        helper.runAtTickTime(
                STAMP + 100,
                () -> helper.assertTrue(!Behaviors.isExposed(fight.boss), "relit by the ground"));
        // The flames last eight seconds from the stamp.
        helper.runAtTickTime(STAMP + 180, goCold::run);
        helper.runAtTickTime(
                STAMP + 220,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(fight.boss), "nothing burns there now");
                    fight.finish();
                });
    }

    /** A {@link Fight} inside glass walls, out of reach of other tests' fires. */
    private static Fight walled(GameTestHelper helper, String move, BlockPos at, BlockPos cowAt) {
        Fight fight = Fight.of(helper, move, false);
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                if (x == 0 || x == 7 || z == 0 || z == 7) {
                    for (int y = 2; y < 6; y++) {
                        helper.setBlock(x, y, z, Blocks.GLASS);
                    }
                }
            }
        }
        fight.boss.setPos(Vec3.atBottomCenterOf(helper.absolutePos(at)));
        fight.cow.setPos(Vec3.atBottomCenterOf(helper.absolutePos(cowAt)));
        return fight;
    }

    /** Rain keeps it out like standing water does, even beside a fire. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 350, batch = RAIN, skyAccess = true)
    public void rainKeepsItColdTwice(GameTestHelper helper) {
        // The weather is the whole world's, so this has a batch to itself.
        ServerLevel level = helper.getLevel();
        level.setWeatherParameters(0, 6000, true, false);
        level.setRainLevel(1);
        Room room = Room.of(helper);
        helper.setBlock(ROOM_BOSS.offset(1, -1, 0), Blocks.MAGMA_BLOCK);
        helper.runAtTickTime(
                30,
                () -> helper.assertTrue(level.isRainingAt(room.boss.blockPosition()), "rained on"));
        helper.runAtTickTime(
                210, () -> helper.assertTrue(Behaviors.isExposed(room.boss), "kept out"));
        helper.runAtTickTime(
                240,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(room.boss), "only twice");
                    room.finish();
                });
    }

    /** Also when the rain test failed. */
    @AfterBatch(batch = RAIN)
    public void clearTheRain(ServerLevel level) {
        level.setWeatherParameters(6000, 0, false, false);
        level.setRainLevel(0);
    }

    /** Two splash bottles and no more, at two seconds each. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 350, batch = BURNT)
    public void waterBottlesKeepItColdTwice(GameTestHelper helper) {
        Room room = Room.of(helper);
        for (int at = 20; at <= 60; at += 20) {
            helper.runAtTickTime(at, () -> room.splash());
        }
        // Seven seconds and four more, from tick 2.
        helper.runAtTickTime(
                215, () -> helper.assertTrue(Behaviors.isExposed(room.boss), "kept out"));
        helper.runAtTickTime(
                230,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(room.boss), "no third time");
                    room.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 350, batch = BURNT)
    public void standingInWaterKeepsItColdEvenByFire(GameTestHelper helper) {
        Room room = Room.of(helper);
        helper.setBlock(ROOM_BOSS, Blocks.WATER);
        helper.setBlock(ROOM_BOSS.offset(1, -1, 0), Blocks.MAGMA_BLOCK);
        helper.runAtTickTime(
                210, () -> helper.assertTrue(Behaviors.isExposed(room.boss), "kept out"));
        helper.runAtTickTime(
                240,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(room.boss), "only twice");
                    helper.setBlock(ROOM_BOSS, Blocks.AIR);
                    room.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BURNT)
    public void cannotLightItsFuseWhileCold(GameTestHelper helper) {
        Room room = Room.of(helper);
        helper.runAtTickTime(
                10,
                () -> {
                    helper.assertTrue(
                            !Behaviors.startMove(room.boss, "cataclysm"), "not by command");
                    ((Creeper) room.boss).ignite();
                });
        helper.runAtTickTime(
                60,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(room.boss), "no fuse");
                    helper.assertTrue(Behaviors.isExposed(room.boss), "still cold");
                    room.finish();
                });
    }

    /** Whoever burns is fuel, whether it was after them or not. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BURNT)
    public void crawlsToTheBurningPlayerNotItsTarget(GameTestHelper helper) {
        Room room = Room.of(helper);
        ServerPlayer hunted = survivor(helper, new BlockPos(6, 2, 4));
        ServerPlayer burning = survivor(helper, new BlockPos(1, 2, 1));
        room.boss.setTarget(hunted);
        burning.igniteForSeconds(30);
        room.whenRelit(
                () -> room.assertNear(1.5, 1.5, "the burning one"),
                () -> {
                    remove(helper, hunted);
                    remove(helper, burning);
                    room.finish();
                });
    }

    /** A burning player at its side from the start still leaves them their opening. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BURNT)
    public void aBurningPlayerBesideItRelightsItOnlyAfterTheGrace(GameTestHelper helper) {
        Room room = Room.of(helper);
        ServerPlayer burning = survivor(helper, ROOM_BOSS.offset(1, 0, 0));
        burning.igniteForSeconds(30);
        // Three seconds from tick 2.
        helper.runAtTickTime(
                60, () -> helper.assertTrue(Behaviors.isExposed(room.boss), "not in the grace"));
        helper.runAtTickTime(
                70,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(room.boss), "relit after it");
                    remove(helper, burning);
                    room.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BURNT)
    public void atNetheriteSizeItStillCrawlsToFire(GameTestHelper helper) {
        fullSize(helper, Tier.NETHERITE, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BURNT)
    public void atNetherStarSizeItStillCrawlsToFire(GameTestHelper helper) {
        fullSize(helper, Tier.NETHER_STAR, 1);
    }

    /** From against its body a player walks out in time, at the largest size as at any. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BURNT)
    public void canBeWalkedAwayFromAsItRelights(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 2, 24);
        Mob boss = arena.boss(Arena.Boss.ALL.getFirst(), Tier.NETHER_STAR, 0.5, 0.5);
        boss.setNoAi(true);
        TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM);
        double edge = boss.getBbWidth() / 2;
        ServerPlayer stays = survivor(helper, BOSS);
        ServerPlayer walks = survivor(helper, BOSS);
        Vec3 left = arena.spot(0.5 - edge - 0.3, 0.5);
        Vec3 right = arena.spot(0.5 + edge + 0.3, 0.5);
        stays.teleportTo(left.x, left.y, left.z);
        walks.teleportTo(right.x, right.y, right.z);
        helper.runAtTickTime(
                2, () -> helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "the command"));
        // Past the grace, and past the time a new player can't be hurt.
        helper.runAtTickTime(80, () -> arena.fill(0, 0, 0, 0, 0, 0, Blocks.MAGMA_BLOCK));
        float health = stays.getHealth();
        int[] since = {-1};
        helper.onEachTick(() -> {
            if (helper.getTick() <= 80 || Behaviors.isExposed(boss)) {
                return;
            }
            since[0]++;
            if (since[0] >= 10 && since[0] < 25) {
                // Walking pace, after half a second to notice.
                walks.teleportTo(walks.getX() + 0.2158, walks.getY(), walks.getZ());
            }
            if (since[0] == 22) {
                near(helper, health, stays.getHealth(), "not before the warning ends");
            }
            if (since[0] == 30) {
                helper.assertTrue(stays.getHealth() < health, "the flare reaches the edge");
                near(helper, health, walks.getHealth(), "walked out");
                remove(helper, stays);
                remove(helper, walks);
                arena.close(boss);
                helper.succeed();
            }
        });
    }

    /** At the largest size some of its own fire is out of the reach of its snuffing. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = BURNT)
    public void atNetherStarSizeItsFarGroundStillRelightsIt(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 3, 24);
        Mob boss = arena.boss(Arena.Boss.ALL.getFirst(), Tier.NETHER_STAR, 0, 0);
        boss.setNoAi(true);
        TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM, "fissure");
        Mob cow = arena.victim(12, 0);
        cow.setInvulnerable(true);
        helper.runAtTickTime(
                2,
                () -> {
                    boss.setTarget(cow);
                    helper.assertTrue(Behaviors.startMove(boss, "fissure"), "the move");
                });
        int[] cold = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() < 5 || cold[0] < 0) {
                return;
            }
            if (cold[0] == 0) {
                if (!Behaviors.isAttacking(boss)) {
                    cow.teleportTo(cow.getX(), cow.getY(), cow.getZ() + 15);
                    if (Behaviors.startMove(boss, "vulnerable")) {
                        cold[0] = 1;
                    }
                }
                return;
            }
            cold[0]++;
            if (cold[0] == 65) {
                helper.assertTrue(Behaviors.isExposed(boss), "cold where it stood");
                // Onto the crack, 12 blocks from where it went cold.
                Vec3 crack = arena.spot(12, 0);
                boss.teleportTo(crack.x, crack.y, crack.z);
            }
            if (cold[0] == 75) {
                helper.assertTrue(!Behaviors.isExposed(boss), "relit by its far ground");
                cold[0] = -1;
                arena.close(boss, cow);
                helper.succeed();
            }
        });
    }

    /** However large, it doesn't set out for fire that is very far off. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BURNT)
    public void atNetherStarSizeItLeavesVeryFarFire(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 4, 36);
        arena.fill(30, 0, -1, 31, 0, 0, Blocks.MAGMA_BLOCK);
        Mob boss = arena.boss(Arena.Boss.ALL.getFirst(), Tier.NETHER_STAR, 0, 0);
        TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM);
        helper.runAtTickTime(
                2, () -> helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "the command"));
        helper.runAtTickTime(
                140,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(boss), "still cold");
                    helper.assertTrue(
                            boss.position().distanceTo(arena.spot(0, 0)) < 2, "stayed put");
                    arena.close(boss);
                    helper.succeed();
                });
    }

    /** Its tier's own size and hitbox, with magma farther off than its body reaches. */
    private static void fullSize(GameTestHelper helper, Tier tier, int number) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + number, 24);
        arena.fill(9, 0, -1, 10, 0, 0, Blocks.MAGMA_BLOCK);
        Mob boss = arena.boss(Arena.Boss.ALL.getFirst(), tier, 0, 0);
        TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM);
        helper.runAtTickTime(
                2, () -> helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "the command"));
        // Three seconds of grace from tick 2.
        helper.runAtTickTime(
                60, () -> helper.assertTrue(Behaviors.isExposed(boss), "not in the grace"));
        helper.runAtTickTime(
                120,
                () -> {
                    helper.assertTrue(
                            !Behaviors.isExposed(boss),
                            "reached the fire: " + boss.position().subtract(arena.spot(0, 0)));
                    arena.close(boss);
                    helper.succeed();
                });
    }

    /** Its target leaves in the middle: it goes on to whoever is left. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BURNT)
    public void turnsToAnotherPlayerWhenItsTargetLeaves(GameTestHelper helper) {
        Room room = Room.of(helper);
        ServerPlayer first = survivor(helper, new BlockPos(6, 2, 4));
        ServerPlayer second = survivor(helper, new BlockPos(1, 2, 4));
        room.boss.setTarget(first);
        helper.runAtTickTime(20, () -> remove(helper, first));
        helper.succeedWhen(() -> {
            helper.assertTrue(room.boss.distanceTo(second) < 1.8, "crawled to the one left");
            helper.assertTrue(Behaviors.isExposed(room.boss), "still cold");
            remove(helper, second);
            room.finish();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BURNT)
    public void dyingColdLeavesNothingBehind(GameTestHelper helper) {
        Room room = Room.of(helper);
        float fear = room.boss.getPathfindingMalus(PathType.DAMAGE_FIRE);
        helper.runAtTickTime(
                10,
                () -> {
                    near(helper, 0, room.boss.getPathfindingMalus(PathType.DAMAGE_FIRE), "bold");
                    room.boss.hurt(helper.getLevel().damageSources().generic(), 10000);
                    helper.assertTrue(!Behaviors.isExposed(room.boss), "over");
                    near(
                            helper,
                            fear,
                            room.boss.getPathfindingMalus(PathType.DAMAGE_FIRE),
                            "undone");
                    room.finish();
                });
    }

    /** A real server player in survival. The helper's own mock is always in creative. */
    private static ServerPlayer survivor(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "burnt-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = Vec3.atBottomCenterOf(helper.absolutePos(pos));
        player.teleportTo(spot.x, spot.y, spot.z);
        return player;
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /**
     * A walled room of its own, with the boss awake and burnt out in it. The walls keep it from
     * wanting the fires of other tests.
     */
    private record Room(GameTestHelper helper, Mob boss) {
        static Room of(GameTestHelper helper) {
            return of(helper, Tier.NETHERITE);
        }

        static Room of(GameTestHelper helper, Tier tier) {
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    helper.setBlock(x, 1, z, Blocks.STONE);
                    boolean wall = x == 0 || x == 7 || z == 0 || z == 7;
                    for (int y = 2; y < 6; y++) {
                        helper.setBlock(x, y, z, wall ? Blocks.GLASS : Blocks.AIR);
                    }
                }
            }
            Mob boss = spawn(helper, EntityType.CREEPER, tier, Keywords.WALKING_CATACLYSM);
            boss.setPos(Vec3.atBottomCenterOf(helper.absolutePos(ROOM_BOSS)));
            boss.setOnGround(true);
            boss.setNoAi(false);
            TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM);
            helper.runAtTickTime(
                    2,
                    () ->
                            helper.assertTrue(
                                    Behaviors.startMove(boss, "vulnerable"), "the command"));
            return new Room(helper, boss);
        }

        BossPoses.Pose pose() {
            return BossPoses.pose(boss, Keywords.WALKING_CATACLYSM);
        }

        double floor() {
            return helper.absolutePos(ROOM_BOSS).getY();
        }

        /** Checks once on the tick it relights, and again after the flare has struck. */
        void whenRelit(Runnable then, Runnable after) {
            boolean[] seen = {false, false};
            helper.onEachTick(() -> {
                boolean cold = Behaviors.isExposed(boss);
                if (!seen[0]) {
                    seen[0] = cold;
                } else if (!cold && !seen[1]) {
                    seen[1] = true;
                    then.run();
                    helper.runAfterDelay(30, after);
                }
            });
            // Running out would end it too, so it has to come well before.
            helper.runAtTickTime(
                    90, () -> helper.assertTrue(seen[1], "never found the fire and relit"));
        }

        void assertNear(double x, double z, String what) {
            Vec3 at = boss.position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(ROOM_BOSS)));
            double off = Math.hypot(at.x + ROOM_BOSS.getX() - x, at.z + ROOM_BOSS.getZ() - z);
            helper.assertTrue(off < 1.8, what + ": " + off + " away");
        }

        void splash() {
            ThrownPotion bottle = EntityType.POTION.create(helper.getLevel());
            bottle.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.WATER));
            bottle.setPos(boss.getX(), boss.getY() + 2.5, boss.getZ());
            bottle.setDeltaMovement(0, -0.8, 0);
            helper.getLevel().addFreshEntity(bottle);
        }

        void finish(Mob... others) {
            for (Mob other : others) {
                other.discard();
            }
            boss.discard();
            helper.succeed();
        }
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
        int strike = enraged ? STAMP + 64 : STAMP;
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

        BossPoses.Pose pose() {
            return BossPoses.pose(boss, Keywords.WALKING_CATACLYSM);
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
