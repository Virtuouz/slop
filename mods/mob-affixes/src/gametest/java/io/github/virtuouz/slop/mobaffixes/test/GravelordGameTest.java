package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.behavior.TestExposure;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.miniboss.Minibosses;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class GravelordGameTest implements FabricGameTest {
    private static final Keyword TITLE = Keywords.GRAVELORD;
    // The boss gets its target on this tick and starts its move on the next.
    private static final int START = 2;
    private static final BlockPos CORNER = new BlockPos(1, 2, 1);
    private static final BlockPos FAR = new BlockPos(6, 2, 6);
    private static final BlockPos GRAVE = new BlockPos(2, 2, 5);
    private static final BlockPos NEAR_GRAVE = new BlockPos(3, 2, 5);
    // Further than the calm hands reach, but not the enraged ones.
    private static final BlockPos BESIDE_GRAVE = new BlockPos(1, 2, 3);

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void raisesArmoredZombiesUpToItsLimit(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS, "raise_dead");
        Mob cow = victim(helper, FAR);
        // The guards go after it, and it has to stay alive.
        cow.setInvulnerable(true);
        helper.onEachTick(() ->
                Summons.of(boss)
                        .forEach(guard -> {
                            guard.setPersistenceRequired();
                            guard.setNoAi(true);
                        }));
        List<Item> iron =
                List.of(
                        Items.IRON_BOOTS,
                        Items.IRON_LEGGINGS,
                        Items.IRON_CHESTPLATE,
                        Items.IRON_HELMET);
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(36, () -> same(helper, 0, Summons.of(boss).size(), "warning first"));
        helper.runAtTickTime(
                48,
                () -> {
                    same(helper, 4, Summons.of(boss).size(), "first call");
                    for (Mob guard : Summons.of(boss)) {
                        same(helper, EntityType.ZOMBIE, guard.getType(), "guard");
                        int slot = 0;
                        for (ItemStack armor : guard.getArmorSlots()) {
                            same(helper, iron.get(slot++), armor.getItem(), "armor");
                        }
                        noDrops(helper, guard);
                    }
                });
        helper.runAtTickTime(85, () -> Cooldowns.start(boss, "move.raise_dead", 0));
        helper.runAtTickTime(
                140,
                () -> {
                    same(helper, 8, Summons.of(boss).size(), "second call");
                    Cooldowns.start(boss, "move.raise_dead", 0);
                });
        helper.runAtTickTime(
                170,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "not tried at the limit");
                    same(helper, 8, Summons.of(boss).size(), "at the limit");
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void cleaveStrikesAfterItsWindUpAndCanBeDodged(GameTestHelper helper) {
        floor(helper);
        Mob boss = spawn(helper, EntityType.ZOMBIE, Tier.NETHERITE, TITLE, Keywords.VENOMOUS);
        TestMobs.onlyMoves(boss, TITLE, "cleave");
        Mob cow = victim(helper, POS.south(2));
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                24,
                () -> {
                    same(
                            helper,
                            1,
                            BossPoses.pose(boss, TITLE).strikeIn(),
                            "last tick before contact");
                    same(helper, 22, BossPoses.pose(boss, TITLE).windUp(), "full warning");
                    same(helper, "cleave", BossPoses.pose(boss, TITLE).move(), "animation");
                    near(helper, full, cow.getHealth(), "no damage before the strike");
                });
        helper.runAtTickTime(
                25,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "cleaved");
                    helper.assertTrue(cow.hasEffect(MobEffects.POISON), "Venomous too");
                    cow.removeAllEffects();
                    cow.setHealth(full);
                });
        // The hit knocked it out of reach.
        helper.runAtTickTime(40, () -> move(helper, cow, POS.south(2)));
        // 22 + 22 ticks of the first and a second of rest, then it swings again.
        helper.runAtTickTime(
                78,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(boss), "winding up again");
                    move(helper, cow, new BlockPos(7, 2, 7));
                });
        helper.runAtTickTime(
                95,
                () -> {
                    near(helper, full, cow.getHealth(), "dodged");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void enragedCleaveIsFaster(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS, "cleave", "enraged_cleave");
        boss.setHealth(boss.getMaxHealth() * 0.3F);
        Mob cow = victim(helper, POS.south(2));
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                17,
                () -> {
                    BossPoses.Pose pose = BossPoses.pose(boss, TITLE);
                    same(helper, "cleave", pose.move(), "the same animation");
                    same(helper, 16, pose.windUp(), "shorter wind-up");
                    near(helper, full, cow.getHealth(), "no damage before the strike");
                });
        helper.runAtTickTime(
                21,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "already struck");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void chainDragHaulsItsTargetIn(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "chain_drag");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        double[] before = {0};
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                28,
                () -> {
                    near(helper, full, cow.getHealth(), "no damage before the strike");
                    before[0] = boss.distanceTo(cow);
                });
        helper.runAtTickTime(
                50,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "hit");
                    double after = boss.distanceTo(cow);
                    helper.assertTrue(
                            after < before[0] - 3, "pulled from " + before[0] + " to " + after);
                    helper.assertTrue(after > 1, "not into the boss " + after);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void chainDragCanBeSidestepped(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "chain_drag");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        BlockPos aside = new BlockPos(6, 2, 1);
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        // The aim no longer follows by now.
        helper.runAtTickTime(28, () -> move(helper, cow, aside));
        helper.runAtTickTime(
                50,
                () -> {
                    near(helper, full, cow.getHealth(), "dodged");
                    helper.assertTrue(
                            cow.position().distanceTo(bottom(helper, aside)) < 1, "not pulled");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aWallStopsTheChain(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "chain_drag");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        // It gets behind cover during the wind-up.
        helper.runAtTickTime(12, () -> wall(helper));
        helper.runAtTickTime(
                50,
                () -> {
                    near(helper, full, cow.getHealth(), "behind the wall");
                    helper.assertTrue(
                            cow.position().distanceTo(bottom(helper, FAR)) < 1, "not pulled");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theRaisedDeadRiseFromTheirGraves(GameTestHelper helper) {
        risingAgain(helper, false, NEAR_GRAVE, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void graspingDeadCanBeEscaped(GameTestHelper helper) {
        risingAgain(helper, false, new BlockPos(0, 2, 7), false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void graspingDeadSparesThoseJustOutOfReach(GameTestHelper helper) {
        risingAgain(helper, false, BESIDE_GRAVE, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void enragedGraspingDeadReachesFurther(GameTestHelper helper) {
        risingAgain(helper, true, BESIDE_GRAVE, true);
    }

    // On its own, as so many mobs could disturb other tests.
    @GameTest(template = EMPTY_STRUCTURE, batch = "calledZombies")
    public void calledZombiesNeverComeRiding(GameTestHelper helper) {
        floor(helper);
        Mob caller = spawn(helper, EntityType.ZOMBIE, Tier.NONE);
        caller.setNoAi(true);
        // About one zombie in 400 would be a chicken jockey, which stays where its chicken is.
        int riding = 0;
        for (int i = 0; i < 3000; i++) {
            for (Mob called : Summons.call(caller, EntityType.ZOMBIE, 1, 1, zombie -> {})) {
                if (called.getVehicle() != null) {
                    riding++;
                    called.getVehicle().discard();
                }
                called.discard();
            }
        }
        same(helper, 0, riding, "riding");
        caller.discard();
        helper.succeed();
    }

    /** One guard dies, and the cow waits somewhere for the grave to burst. */
    private static void risingAgain(
            GameTestHelper helper, boolean enraged, BlockPos waits, boolean caught) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "raise_dead", "grasping_dead");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        if (enraged) {
            boss.setHealth(boss.getMaxHealth() * 0.3F);
        }
        stillGuards(helper, boss);
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(60, () -> killGuard(helper, boss));
        helper.runAtTickTime(
                95,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(boss), "reaching into the grave");
                    same(helper, 3, Summons.of(boss).size(), "not risen yet");
                    near(helper, full, cow.getHealth(), "warning first");
                    move(helper, cow, waits);
                });
        // Looked at as it rises, because it walks off at once.
        List<Double> fromGrave = new ArrayList<>();
        helper.onEachTick(() -> {
            List<Mob> guards = Summons.of(boss);
            if (helper.getTick() > 95 && guards.size() == 4 && fromGrave.isEmpty()) {
                guards.forEach(
                        guard -> fromGrave.add(guard.position().distanceTo(bottom(helper, GRAVE))));
            }
        });
        helper.runAtTickTime(
                115,
                () -> {
                    same(helper, 4, Summons.of(boss).size(), "risen again");
                    helper.assertTrue(
                            fromGrave.stream().anyMatch(distance -> distance < 1),
                            "out of its grave, but " + fromGrave + " away");
                    if (caught) {
                        helper.assertTrue(cow.getHealth() < full, "seized");
                        same(
                                helper,
                                4,
                                cow.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier(),
                                "held fast");
                    } else {
                        near(helper, full, cow.getHealth(), "out of reach");
                    }
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void noGraspingWithoutGraves(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "grasping_dead");
        Mob cow = victim(helper, FAR);
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                40,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "nothing to raise");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "gravelord_sealing")
    public void standingOnAGraveSealsIt(GameTestHelper helper) {
        sealing(helper, 30, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "gravelord_half_sealing")
    public void steppingOffTooSoonLeavesItOpen(GameTestHelper helper) {
        sealing(helper, 14, 4);
    }

    /** A player stands on a fresh grave for a while, before the boss can reach into it. */
    private static void sealing(GameTestHelper helper, int stands, int guards) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "raise_dead", "grasping_dead");
        Mob cow = victim(helper, FAR);
        ServerPlayer player = player(helper, new BlockPos(6, 2, 1));
        stillGuards(helper, boss);
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(60, () -> killGuard(helper, boss));
        helper.runAtTickTime(62, () -> move(helper, player, GRAVE));
        helper.runAtTickTime(62 + stands, () -> move(helper, player, new BlockPos(6, 2, 1)));
        helper.runAtTickTime(
                125,
                () -> {
                    same(helper, guards, Summons.of(boss).size(), "guards");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250)
    public void gravesKeepToTheArmyLimit(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "raise_dead", "grasping_dead");
        Mob cow = victim(helper, FAR);
        cow.setInvulnerable(true);
        stillGuards(helper, boss);
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(60, () -> Cooldowns.start(boss, "move.raise_dead", 0));
        // Raised a second time by now, and the grasping dead has no grave to reach into.
        helper.runAtTickTime(
                140,
                () -> {
                    same(helper, 8, Summons.of(boss).size(), "full army");
                    killGuard(helper, boss);
                });
        helper.runAtTickTime(
                142,
                () -> helper.assertTrue(Behaviors.startMove(boss, "raise_dead"), "free to call"));
        helper.runAtTickTime(
                230,
                () -> {
                    same(helper, 8, Summons.of(boss).size(), "no more than that");
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void dyingCancelsItsReachIntoTheGraves(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "raise_dead", "grasping_dead");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        stillGuards(helper, boss);
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(60, () -> killGuard(helper, boss));
        helper.runAtTickTime(
                95,
                () -> {
                    move(helper, cow, NEAR_GRAVE);
                    kill(helper, boss);
                });
        helper.runAtTickTime(
                140,
                () -> {
                    same(helper, 3, Summons.of(boss).size(), "nothing rose");
                    near(helper, full, cow.getHealth(), "nothing struck");
                    helper.assertTrue(!Behaviors.isAttacking(boss), "cancelled");
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void theGravestoneGuardsItsBack(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS);
        Mob front = victim(helper, POS.south(2));
        Mob behind = victim(helper, POS.north(2));
        Mob side = victim(helper, POS.east(2));
        helper.runAtTickTime(
                5,
                () -> {
                    boss.setYBodyRot(0); // facing south
                    DamageSources sources = helper.getLevel().damageSources();
                    float fromFront = lost(boss, sources.mobAttack(front));
                    near(helper, fromFront, lost(boss, sources.mobAttack(side)), "from the side");
                    float fromBehind = lost(boss, sources.mobAttack(behind));
                    helper.assertTrue(
                            fromBehind > 0 && fromBehind < fromFront * 0.4F,
                            "melee from behind " + fromBehind + " of " + fromFront);
                    near(
                            helper,
                            fromBehind,
                            lost(boss, arrow(helper, behind, 1)),
                            "arrow from behind");
                    near(
                            helper,
                            fromFront,
                            lost(boss, arrow(helper, front, -1)),
                            "arrow from the front");
                    helper.assertTrue(
                            boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.8,
                            "hard to push");
                    side.discard();
                    behind.discard();
                    done(helper, boss, front);
                });
    }

    // The state: the fall strikes on tick 25, and it starts back after 160.

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void theChainsSnapAfterItsMoves(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS);
        helper.runAtTickTime(2, () -> TestExposure.movesDone(boss, 5));
        helper.runAtTickTime(
                10,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(boss), "started by itself");
                    same(helper, BossEvent.BossBarColor.WHITE, Minibosses.barColor(boss), "bar");
                    same(helper, "stone_falls", BossPoses.pose(boss, TITLE).move(), "animation");
                });
        helper.runAtTickTime(
                34,
                () -> {
                    helper.assertTrue(!stones(helper, boss).isEmpty(), "stone on the ground");
                    // A new viewer no longer gets the move name after the strike. The
                    // original clock remains until the pose stops for existing viewers.
                    same(helper, 25, BossPoses.pose(boss, TITLE).windUp(), "recoil");
                });
        helper.runAtTickTime(
                45,
                () -> {
                    same(helper, 0, BossPoses.pose(boss, TITLE).windUp(), "recoil over");
                    same(helper, "unburdened", BossPoses.pose(boss, TITLE).loop(), "bare back");
                    boss.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void onlyItsBareBackIsWeakAndItOnlyCleaves(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS, "cleave", "raise_dead", "chain_drag");
        Mob cow = victim(helper, POS.south(2));
        boss.setYBodyRot(0); // facing south
        helper.runAtTickTime(2, () -> start(helper, boss));
        helper.runAtTickTime(
                26,
                () -> {
                    same(helper, 25, BossPoses.pose(boss, TITLE).windUp(), "fall warning");
                    same(helper, 0, stones(helper, boss).size(), "still on its back");
                    near(helper, 0.3, multiplier(helper, boss, 180), "still guarded");
                    near(helper, 1, multiplier(helper, boss, 0), "from the front");
                    helper.assertTrue(!Behaviors.startMove(boss, "cleave"), "tearing free");
                });
        helper.runAtTickTime(
                30,
                () -> {
                    boss.setYBodyRot(0);
                    near(helper, 3, multiplier(helper, boss, 180), "straight behind");
                    near(helper, 3, multiplier(helper, boss, 180 - 68), "edge of the arc");
                    near(helper, 3, multiplier(helper, boss, 180 + 68), "other edge");
                    near(helper, 1, multiplier(helper, boss, 180 - 72), "past the edge");
                    near(helper, 1, multiplier(helper, boss, 180 + 72), "past the other edge");
                    near(helper, 1, multiplier(helper, boss, 0), "front");
                    DamageSources sources = helper.getLevel().damageSources();
                    Mob behind = victim(helper, POS.north(2));
                    near(helper, 3, incoming(boss, arrow(helper, behind, 1)), "arrow in the back");
                    near(helper, 1, incoming(boss, arrow(helper, cow, -1)), "arrow from the front");
                    near(helper, 1, incoming(boss, sources.magic()), "not aimed");
                    behind.discard();
                    for (String move : List.of("raise_dead", "chain_drag", "grasping_dead")) {
                        helper.assertTrue(!Behaviors.startMove(boss, move), move + " refused");
                    }
                    Cooldowns.start(boss, "move.cleave", 0);
                    boss.setTarget(cow);
                    helper.assertTrue(Behaviors.startMove(boss, "cleave"), "may cleave");
                    BossPoses.Pose pose = BossPoses.pose(boss, TITLE);
                    same(helper, "unburdened_cleave", pose.move(), "without the stone");
                    same(helper, 18, pose.strikeIn(), "25% faster than 22 ticks");
                    done(helper, boss, cow);
                });
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            timeoutTicks = 360,
            batch = "gravelord_unburdened_players")
    public void severalPlayersShareTheFight(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS);
        boss.setYBodyRot(0);
        ServerPlayer tank = player(helper, POS.south());
        ServerPlayer flank = player(helper, POS.north());
        tank.setGameMode(GameType.SURVIVAL);
        flank.setGameMode(GameType.SURVIVAL);
        float full = tank.getHealth();
        // A new player can't be hurt for a while.
        helper.runAtTickTime(
                70,
                () -> {
                    boss.setTarget(tank);
                    start(helper, boss);
                });
        helper.runAtTickTime(
                85,
                () -> {
                    near(helper, full, tank.getHealth(), "warned first");
                    near(helper, full, flank.getHealth(), "both warned");
                });
        helper.runAtTickTime(
                95,
                () -> {
                    helper.assertTrue(tank.getHealth() < full, "the one in front is thrown");
                    helper.assertTrue(flank.getHealth() < full, "and the one behind");
                    for (ServerPlayer player : List.of(tank, flank)) {
                        double thrown = player.getDeltaMovement().horizontalDistance();
                        helper.assertTrue(thrown > 0.5, "thrown back at " + thrown);
                    }
                    boss.setYBodyRot(0);
                    near(helper, 1, incoming(boss, blow(helper, tank)), "whom it faces");
                    near(helper, 3, incoming(boss, blow(helper, flank)), "their friend behind");
                    move(helper, tank, POS.south(2));
                    move(helper, flank, POS.north(2));
                });
        // It starts to lift at about tick 232, and turns its back to its target.
        helper.runAtTickTime(
                240,
                () -> {
                    same(helper, "stone_lift", BossPoses.pose(boss, TITLE).move(), "lifting");
                    near(helper, 3, incoming(boss, blow(helper, tank)), "behind it now");
                    near(helper, 1, incoming(boss, blow(helper, flank)), "in front now");
                    boss.invulnerableTime = 0;
                    boss.hurt(blow(helper, tank), 1);
                    helper.getLevel().getServer().getPlayerList().remove(tank);
                });
        // It would have been done at 262, without the blow that pushed it back.
        helper.runAtTickTime(267, () -> helper.assertTrue(Behaviors.isExposed(boss), "delayed"));
        helper.runAtTickTime(
                290,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "lifted all the same");
                    same(helper, 0, stones(helper, boss).size(), "no stone left");
                    helper.getLevel().getServer().getPlayerList().remove(flank);
                    boss.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void blowsToItsBackStallTheLiftUntilTheLimit(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS);
        boss.setYBodyRot(0);
        Mob attacker = victim(helper, FAR);
        helper.runAtTickTime(2, () -> start(helper, boss));
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            if (tick >= 170 && tick < 276 && tick % 11 == 0) {
                // Wherever it has turned, this comes from behind.
                Vec3 back = Vec3.directionFromRotation(0, boss.yBodyRot).scale(-2);
                attacker.setPos(boss.position().add(back));
                boss.invulnerableTime = 0;
                boss.hurt(helper.getLevel().damageSources().mobAttack(attacker), 1);
            }
        });
        helper.runAtTickTime(276, () -> helper.assertTrue(Behaviors.isExposed(boss), "stalled"));
        helper.runAtTickTime(
                286,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "14 seconds at most");
                    same(helper, 0, stones(helper, boss).size(), "no stone left");
                    done(helper, boss, attacker);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void walksAroundAWallToItsStone(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS);
        boss.setYBodyRot(0);
        helper.runAtTickTime(2, () -> start(helper, boss));
        boolean[] lifted = {false};
        helper.runAtTickTime(
                140,
                () -> {
                    for (int x = 0; x < 6; x++) {
                        for (int y = 2; y <= 4; y++) {
                            helper.setBlock(x, y, 5, Blocks.STONE);
                        }
                    }
                    move(helper, boss, new BlockPos(1, 2, 6));
                    boss.setNoAi(false);
                });
        helper.onEachTick(() -> {
            lifted[0] |= BossPoses.pose(boss, TITLE).move().equals("stone_lift");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(lifted[0], "got there and lifted");
            helper.assertTrue(!Behaviors.isExposed(boss), "done");
            same(helper, 0, stones(helper, boss).size(), "no stone left");
            boss.discard();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void givesUpOnAStoneItCannotReach(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS);
        helper.runAtTickTime(2, () -> start(helper, boss));
        // Without its AI it can't walk a step.
        helper.runAtTickTime(40, () -> move(helper, boss, new BlockPos(0, 2, 7)));
        helper.runAtTickTime(215, () -> helper.assertTrue(Behaviors.isExposed(boss), "trying"));
        helper.runAtTickTime(
                235,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "gave up after 3 seconds");
                    near(helper, 0.3, multiplier(helper, boss, 180), "the stone is back");
                    boss.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void theStoneStaysOutOfWalls(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS);
        boss.setYBodyRot(0);
        // Walled in behind and on both sides.
        for (int y = 2; y <= 4; y++) {
            for (BlockPos wall : List.of(POS.north(), POS.east(), POS.west())) {
                helper.setBlock(wall.getX(), y, wall.getZ(), Blocks.STONE);
            }
            for (BlockPos wall : List.of(POS.north().east(), POS.north().west())) {
                helper.setBlock(wall.getX(), y, wall.getZ(), Blocks.STONE);
            }
        }
        helper.runAtTickTime(2, () -> start(helper, boss));
        helper.runAtTickTime(
                30,
                () -> {
                    for (Entity part : stones(helper, boss)) {
                        near(helper, 0, part.position().distanceTo(boss.position()), "at its feet");
                    }
                    helper.assertTrue(!stones(helper, boss).isEmpty(), "fallen");
                    boss.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void theStoneNeverHangsOverAPit(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS);
        boss.setNoGravity(true);
        boss.setPos(boss.position().add(0, 30, 0));
        helper.runAtTickTime(2, () -> start(helper, boss));
        helper.runAtTickTime(
                30,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "the chains held");
                    same(helper, 0, stones(helper, boss).size(), "no stone");
                    boss.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void noStoneIsLeftAfterDeathUnloadingOrACrash(GameTestHelper helper) {
        floor(helper);
        Mob dying = boss(helper, CORNER);
        Mob leaving = boss(helper, FAR);
        helper.runAtTickTime(
                2,
                () -> {
                    start(helper, dying);
                    start(helper, leaving);
                });
        List<Entity> parts = new ArrayList<>();
        List<CompoundTag> saved = new ArrayList<>();
        helper.runAtTickTime(
                30,
                () -> {
                    parts.addAll(stones(helper, dying));
                    parts.addAll(stones(helper, leaving));
                    helper.assertTrue(parts.size() >= 2, "both stones are down");
                    for (Entity part : parts) {
                        CompoundTag tag = new CompoundTag();
                        part.save(tag);
                        saved.add(tag);
                    }
                    kill(helper, dying);
                    leaving.discard();
                });
        List<Entity> found = new ArrayList<>();
        helper.runAtTickTime(
                35,
                () -> {
                    helper.assertTrue(parts.stream().allMatch(Entity::isRemoved), "removed");
                    // What a crash would have left in the world.
                    for (CompoundTag tag : saved) {
                        Entity part =
                                EntityType.loadEntityRecursive(
                                        tag, helper.getLevel(), entity -> entity);
                        part.setUUID(UUID.randomUUID());
                        helper.getLevel().addFreshEntity(part);
                        found.add(part);
                    }
                });
        helper.runAtTickTime(
                40,
                () -> {
                    helper.assertTrue(found.stream().allMatch(Entity::isRemoved), "swept up");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void gravesAndTheGravestoneWorkAsBeforeAfterwards(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS, "raise_dead", "grasping_dead");
        boss.setYBodyRot(0);
        Mob cow = victim(helper, FAR);
        cow.setInvulnerable(true);
        stillGuards(helper, boss);
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(60, () -> killGuard(helper, boss));
        helper.runAtTickTime(
                65,
                () -> {
                    boss.setTarget(null);
                    Cooldowns.start(boss, "move.grasping_dead", 1_000_000);
                    start(helper, boss);
                });
        helper.runAtTickTime(
                320,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "over");
                    boss.setYBodyRot(0);
                    near(helper, 0.3, multiplier(helper, boss, 180), "guarded again");
                    helper.assertTrue(Behaviors.startMove(boss, "grasping_dead"), "still reaches");
                });
        helper.runAtTickTime(
                360,
                () -> {
                    same(helper, 4, Summons.of(boss).size(), "the grave still gives up its dead");
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    /** In the open, the stone lands clear of the whole body, and it can get it back. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "gravelord_stone_room")
    public void theStoneLandsClearOfTheLongBody(GameTestHelper helper) {
        landsClear(helper, Tier.NETHER_STAR, 600);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "gravelord_stone_room")
    public void theStoneLandsClearOfTheTitansHips(GameTestHelper helper) {
        landsClear(helper, Tier.NETHERITE, 601);
    }

    private static void landsClear(GameTestHelper helper, Tier tier, int number) {
        Arena arena = Arena.at(helper.getLevel(), number, 24);
        Mob boss = arena.boss(Arena.Boss.ALL.get(1), tier, 0, 0);
        boss.setYRot(0);
        boss.setYBodyRot(0);
        // Time for its body to be there, and to have arrived.
        helper.runAtTickTime(70, () -> start(helper, boss));
        boolean[] seen = {false, false};
        helper.onEachTick(() -> {
            List<Display.BlockDisplay> stone = stones(helper, boss, 16);
            if (!seen[0] && !stone.isEmpty()) {
                seen[0] = true;
                Vec3 at = stone.getFirst().position();
                Vec3 way = at.subtract(boss.position());
                // It faces south: the model reaches 1.9 blocks to each side of its middle, and
                // the Titan's 3.4 back.
                boolean beside = Math.abs(way.x) > 2.5;
                boolean behind = tier == Tier.NETHERITE && way.z < -3.6;
                helper.assertTrue(beside || behind, "stone in the body: " + way);
                for (Entity part : Bodies.parts(boss)) {
                    double apart = part.position().subtract(at).horizontalDistance();
                    helper.assertTrue(apart > part.getBbWidth() / 2 + 1, "stone in a segment");
                }
            }
            seen[1] |= BossPoses.pose(boss, TITLE).move().equals("stone_lift");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0], "the stone fell");
            helper.assertTrue(seen[1], "got to it and lifted it");
            helper.assertTrue(!Behaviors.isExposed(boss), "done");
            arena.close(boss);
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 180)
    public void bothCollapsesFinishBeforeRemoval(GameTestHelper helper) {
        floor(helper);
        Mob titan = boss(helper, CORNER);
        Mob grave = spawn(helper, EntityType.ZOMBIE, Tier.NETHER_STAR, TITLE);
        grave.setPos(bottom(helper, FAR));
        Mob cow = victim(helper, POS);
        helper.runAtTickTime(
                60,
                () -> {
                    for (Mob mob : List.of(titan, grave, cow)) {
                        kill(helper, mob);
                        helper.assertTrue(mob.isDeadOrDying(), "dead at once");
                    }
                });
        helper.runAtTickTime(
                130,
                () -> {
                    helper.assertTrue(cow.isRemoved(), "ordinary body gone");
                    helper.assertTrue(
                            !titan.isRemoved() && !grave.isRemoved(), "last frame still visible");
                });
        helper.runAtTickTime(
                134,
                () -> {
                    helper.assertTrue(titan.isRemoved() && grave.isRemoved(), "both bodies gone");
                    helper.succeed();
                });
    }

    private static void start(GameTestHelper helper, Mob boss) {
        helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "the state starts");
    }

    /** The blocks of the stone that lies near it. */
    private static List<Display.BlockDisplay> stones(GameTestHelper helper, Mob boss) {
        return stones(helper, boss, 2.5);
    }

    private static List<Display.BlockDisplay> stones(
            GameTestHelper helper, Mob boss, double within) {
        return helper.getLevel()
                .getEntitiesOfClass(
                        Display.BlockDisplay.class, boss.getBoundingBox().inflate(within));
    }

    private static double incoming(Mob boss, DamageSource source) {
        return Behaviors.incomingDamageMultiplier(boss, source);
    }

    private static DamageSource blow(GameTestHelper helper, ServerPlayer player) {
        return helper.getLevel().damageSources().playerAttack(player);
    }

    /** What a blow is multiplied by from this side, in degrees from the front of a boss at 0. */
    private static double multiplier(GameTestHelper helper, Mob boss, double degrees) {
        Mob attacker = EntityType.ZOMBIE.create(helper.getLevel());
        double angle = Math.toRadians(degrees);
        attacker.setPos(boss.position().add(2 * Math.sin(angle), 0, 2 * Math.cos(angle)));
        return incoming(boss, helper.getLevel().damageSources().mobAttack(attacker));
    }

    /** An arrow flying south or north. */
    private static DamageSource arrow(GameTestHelper helper, Mob shooter, int south) {
        Arrow arrow = EntityType.ARROW.create(helper.getLevel());
        arrow.setPos(shooter.position().add(0, 1, 0));
        arrow.setDeltaMovement(0, 0, 2.0 * south);
        return helper.getLevel().damageSources().arrow(arrow, shooter);
    }

    /** How much health 20 points of damage take. */
    private static float lost(Mob mob, DamageSource source) {
        mob.setHealth(mob.getMaxHealth());
        mob.invulnerableTime = 0;
        mob.hurt(source, 20);
        float lost = mob.getMaxHealth() - mob.getHealth();
        mob.setHealth(mob.getMaxHealth());
        return lost;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void beatsItsGravestoneWhenEnraged(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS, "enrage");
        Mob cow = victim(helper, POS.south(2));
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setHealth(boss.getMaxHealth() * 0.3F));
        helper.runAtTickTime(
                10,
                () -> {
                    BossPoses.Pose pose = BossPoses.pose(boss, TITLE);
                    same(helper, "enrage", pose.move(), "animation");
                    helper.assertTrue(pose.enraged(), "enraged");
                });
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, full, cow.getHealth(), "only for show");
                    done(helper, boss, cow);
                });
    }

    private static void stillGuards(GameTestHelper helper, Mob boss) {
        helper.onEachTick(() ->
                Summons.of(boss)
                        .forEach(guard -> {
                            guard.setPersistenceRequired();
                            guard.setNoAi(true);
                        }));
    }

    /** Takes one guard to where the grave is wanted, and kills it there. */
    private static void killGuard(GameTestHelper helper, Mob boss) {
        Mob guard = Summons.of(boss).getFirst();
        move(helper, guard, GRAVE);
        kill(helper, guard);
    }

    private static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "grave-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.CREATIVE);
        move(helper, player, pos);
        return player;
    }

    private static void move(GameTestHelper helper, ServerPlayer player, BlockPos to) {
        Vec3 at = bottom(helper, to);
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, 0, 0);
    }

    /** The Grave of Nations draws itself together before it does anything. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theGraveOfNationsArrivesAndThenStopsArriving(GameTestHelper helper) {
        floor(helper);
        Mob boss = spawn(helper, EntityType.ZOMBIE, Tier.NETHER_STAR, TITLE);
        boss.setPos(bottom(helper, new BlockPos(4, 2, 4)));
        Behaviors.arrive(boss);
        helper.runAfterDelay(
                10,
                () -> {
                    helper.assertTrue("spawn".equals(move(boss)), "move " + move(boss));
                });
        helper.runAfterDelay(
                80,
                () -> {
                    helper.assertTrue("".equals(move(boss)), "move " + move(boss));
                    boss.discard();
                    helper.succeed();
                });
    }

    private static String move(Mob mob) {
        return BossPoses.pose(mob, Keywords.GRAVELORD).move();
    }

    private static Mob boss(GameTestHelper helper, BlockPos pos, String... moves) {
        Mob boss = spawn(helper, EntityType.ZOMBIE, Tier.NETHERITE, TITLE);
        boss.setPos(bottom(helper, pos));
        TestMobs.onlyMoves(boss, TITLE, moves);
        return boss;
    }

    /** A target that can take a miniboss's hits, and can be pushed and pulled. */
    private static Mob victim(GameTestHelper helper, BlockPos pos) {
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, pos);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        cow.setHealth(200);
        return cow;
    }

    private static Vec3 bottom(GameTestHelper helper, BlockPos pos) {
        return Vec3.atBottomCenterOf(helper.absolutePos(pos));
    }

    private static void move(GameTestHelper helper, Mob mob, BlockPos to) {
        Vec3 at = bottom(helper, to);
        mob.teleportTo(at.x, at.y, at.z);
    }

    private static void kill(GameTestHelper helper, Mob mob) {
        mob.hurt(helper.getLevel().damageSources().generic(), 10000);
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    /** Across the floor, between the corners. */
    private static void wall(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int y = 2; y <= 5; y++) {
                helper.setBlock(x, y, 7 - x, Blocks.STONE);
            }
        }
    }

    private static void noDrops(GameTestHelper helper, Mob mob) {
        CompoundTag tag = new CompoundTag();
        mob.saveWithoutId(tag);
        ListTag chances = tag.getList("ArmorDropChances", 5);
        for (int i = 0; i < 4; i++) {
            same(helper, 0F, chances.getFloat(i), "drop chance");
        }
    }

    private static void done(GameTestHelper helper, Mob boss, Mob cow) {
        boss.discard();
        cow.discard();
        helper.succeed();
    }
}
