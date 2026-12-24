package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.TestExposure;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The enderman boss's weak state, in which it hunts by sound. Each test has a batch and a floor of
 * its own, and players of its own, which only move when the test moves them.
 */
public final class SightlessGameTest implements FabricGameTest {
    private static final int START = 5;
    private static final int LENGTH = 180;

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_count", timeoutTicks = 300)
    public void comesByItselfAndLastsNineSeconds(GameTestHelper helper) {
        Room room = new Room(helper, 10);
        helper.runAtTickTime(
                START,
                () -> {
                    same(helper, false, Behaviors.isExposed(room.herald), "not yet");
                    TestExposure.movesDone(room.herald, 5);
                });
        helper.runAtTickTime(
                START + 3,
                () -> {
                    same(helper, true, Behaviors.isSightless(room.herald), "sightless");
                    near(
                            helper,
                            1.75,
                            Behaviors.incomingDamageMultiplier(
                                    room.herald, room.herald.damageSources().generic()),
                            "damage taken");
                });
        helper.runAtTickTime(
                START + LENGTH - 5,
                () -> same(helper, true, Behaviors.isSightless(room.herald), "still"));
        helper.runAtTickTime(
                START + LENGTH + 5,
                () -> same(helper, false, Behaviors.isSightless(room.herald), "over"));
        room.done(START + LENGTH + 6);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_ranges", timeoutTicks = 200)
    public void hearsRunningFarWalkingNearAndNoSneaking(GameTestHelper helper) {
        Room room = new Room(helper, 30);
        Actor player = room.player(0, 2);
        room.expose();
        // Right next to it, creeping about and then standing still.
        helper.runAtTickTime(10, () -> player.go(Gait.SNEAK, 0, 1.5));
        helper.runAtTickTime(20, () -> player.go(Gait.STILL, 0, 1.5));
        helper.runAtTickTime(28, () -> room.deaf("sneaking or still"));
        helper.runAtTickTime(30, () -> player.go(Gait.WALK, 0, 7));
        helper.runAtTickTime(38, () -> room.deaf("walking 7 away"));
        helper.runAtTickTime(40, () -> player.go(Gait.SPRINT, 0, 18));
        helper.runAtTickTime(48, () -> room.deaf("sprinting 18 away"));
        helper.runAtTickTime(50, () -> player.go(Gait.WALK, 0, 4));
        helper.runAtTickTime(58, () -> room.hears(0, 4, "walking 4 away"));
        helper.runAtTickTime(60, () -> player.go(Gait.SPRINT, 0, 14));
        helper.runAtTickTime(90, () -> room.hears(0, 14, "sprinting 14 away"));
        helper.runAtTickTime(92, () -> player.go(Gait.SNEAK, 3, 3));
        helper.runAtTickTime(
                130,
                () -> {
                    room.hears(0, 14, "after sneaking off");
                    helper.assertTrue(room.herald.getTarget() == null, "has a target");
                });
        room.done(131);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_loud", timeoutTicks = 200)
    public void hearsJumpsLandingsAttacksEatingAndPain(GameTestHelper helper) {
        Room room = new Room(helper, 50);
        Actor player = room.player(0, 8);
        room.expose();
        // Each one is after the last has lost its claim, and somewhere else.
        helper.runAtTickTime(10, () -> player.go(Gait.SNEAK, 0, 8));
        helper.runAtTickTime(
                14,
                () -> {
                    room.deaf("before");
                    player.lift(0.5, false);
                });
        helper.runAtTickTime(17, () -> room.hears(0, 8, "a jump"));
        helper.runAtTickTime(20, () -> player.go(Gait.AIR, 3, 8));
        helper.runAtTickTime(40, () -> player.lift(0, true));
        helper.runAtTickTime(43, () -> room.hears(3, 8, "a landing"));
        helper.runAtTickTime(45, () -> player.go(Gait.SNEAK, -3, 8));
        helper.runAtTickTime(65, () -> player.body.swing(InteractionHand.MAIN_HAND));
        helper.runAtTickTime(67, () -> player.body.swinging = false);
        helper.runAtTickTime(68, () -> room.hears(-3, 8, "a swing"));
        helper.runAtTickTime(70, () -> player.go(Gait.SNEAK, 0, 11));
        helper.runAtTickTime(
                90,
                () -> {
                    player.body.setItemInHand(
                            InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE));
                    player.body.startUsingItem(InteractionHand.MAIN_HAND);
                });
        helper.runAtTickTime(93, () -> room.hears(0, 11, "eating"));
        helper.runAtTickTime(94, () -> player.body.stopUsingItem());
        helper.runAtTickTime(95, () -> player.go(Gait.SNEAK, 4, 4));
        helper.runAtTickTime(120, () -> player.body.setHealth(12));
        helper.runAtTickTime(123, () -> room.hears(4, 4, "pain"));
        room.done(125);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_lure", timeoutTicks = 200)
    public void aFriendCanLureItByRunningAndEveryHitTurnsIt(GameTestHelper helper) {
        Room room = new Room(helper, 70);
        Actor striker = room.player(0, 2);
        Actor runner = room.player(8, 0);
        room.expose();
        helper.runAtTickTime(10, () -> runner.go(Gait.SPRINT, 8, 0));
        helper.runAtTickTime(20, () -> room.hears(8, 0, "the runner"));
        helper.runAtTickTime(
                25,
                () -> {
                    float health = room.herald.getHealth();
                    room.herald.hurt(room.herald.damageSources().playerAttack(striker.body), 8);
                    same(helper, true, room.herald.getHealth() < health, "hurt");
                });
        helper.runAtTickTime(27, () -> room.hears(0, 2, "where the hit came from"));
        helper.runAtTickTime(28, () -> striker.go(Gait.SNEAK, -2, 2));
        helper.runAtTickTime(40, () -> room.hears(0, 2, "for a moment"));
        helper.runAtTickTime(55, () -> room.hears(8, 0, "the runner again"));
        // Gone in the middle of it.
        helper.runAtTickTime(60, () -> room.leave(runner));
        helper.runAtTickTime(
                90,
                () -> {
                    room.hears(8, 0, "the last it heard");
                    same(helper, true, Behaviors.isSightless(room.herald), "goes on");
                });
        room.done(92);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_hunt", timeoutTicks = 300)
    public void goesToTheNoiseAndSweepsThere(GameTestHelper helper) {
        Room room = new Room(helper, 90);
        Actor noisy = room.player(0, 10);
        // Beside the place of the noise, and silent: in the way of the claws, but not heard.
        Actor bystander = room.player(1, 10);
        // A new player can't be hurt for its first 60 ticks.
        helper.runAtTickTime(
                61,
                () -> {
                    room.herald.setNoAi(false);
                    room.herald.setTarget(bystander.body);
                    same(helper, true, Behaviors.startMove(room.herald, "vulnerable"), "exposed");
                });
        helper.runAtTickTime(63, () -> noisy.go(Gait.SPRINT, 0, 10));
        helper.runAtTickTime(72, () -> noisy.go(Gait.SNEAK, 8, 0));
        float[] health = new float[1];
        helper.runAtTickTime(72, () -> health[0] = noisy.body.getHealth());
        helper.runAtTickTime(
                74, () -> helper.assertTrue(room.herald.getTarget() == null, "has a target"));
        helper.runAtTickTime(
                200,
                () -> {
                    double far = room.herald.position().distanceTo(room.at(0, 10));
                    helper.assertTrue(far < 4, "went to the noise, but is " + far + " from it");
                    helper.assertTrue(
                            bystander.body.getHealth() < bystander.body.getMaxHealth(), "swept");
                    same(helper, health[0], noisy.body.getHealth(), "the one that crept away");
                });
        room.done(201);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_pillar", timeoutTicks = 300)
    public void sweepsWhereItCanGetNoNearer(GameTestHelper helper) {
        Room room = new Room(helper, 190);
        Actor player = room.player(0, 6);
        helper.runAtTickTime(
                START,
                () -> {
                    room.herald.setNoAi(false);
                    same(helper, true, Behaviors.startMove(room.herald, "vulnerable"), "exposed");
                });
        // Far above its head, and still loud enough to be heard.
        helper.runAtTickTime(
                10,
                () -> {
                    player.spot = player.spot.add(0, 9, 0);
                    player.body.setPos(player.spot);
                    player.body.swing(InteractionHand.MAIN_HAND);
                });
        helper.runAtTickTime(11, () -> player.body.swinging = false);
        boolean[] swept = new boolean[1];
        helper.onEachTick(() ->
                swept[0] |=
                        "swipe".equals(BossPoses.pose(room.herald, Keywords.VOID_HERALD).move()));
        helper.runAtTickTime(150, () -> same(helper, true, swept[0], "swept"));
        room.done(151);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_still", timeoutTicks = 300)
    public void cantTeleportAndCanBeShot(GameTestHelper helper) {
        Room room = new Room(helper, 110);
        Actor archer = room.player(0, 5);
        Vec3 home = room.herald.position();
        room.expose();
        Entity[] arrow = new Entity[1];
        float[] health = new float[1];
        helper.runAtTickTime(
                10,
                () -> {
                    health[0] = room.herald.getHealth();
                    arrow[0] = room.shoot(archer, room.at(0, 4).add(0, 1.5, 0), new Vec3(0, 0, -2));
                });
        helper.runAtTickTime(
                16,
                () -> {
                    helper.assertTrue(room.herald.getHealth() < health[0], "the arrow hurt it");
                    same(helper, true, arrow[0].isRemoved(), "the arrow is gone");
                    same(
                            helper,
                            false,
                            room.herald.randomTeleport(home.x + 3, home.y, home.z, true),
                            "teleported");
                    // Vanilla endermen flee harm that no one dealt, nine times in ten.
                    for (int i = 0; i < 20; i++) {
                        room.herald.invulnerableTime = 0;
                        room.herald.hurt(room.herald.damageSources().magic(), 1);
                    }
                    ThrownPotion potion = new ThrownPotion(helper.getLevel(), archer.body);
                    room.herald.invulnerableTime = 0;
                    float before = room.herald.getHealth();
                    room.herald.hurt(
                            room.herald.damageSources().indirectMagic(potion, archer.body), 6);
                    helper.assertTrue(room.herald.getHealth() < before, "the potion hurt it");
                    helper.setBlock(room.block(0, 0).above(), Blocks.WATER);
                });
        helper.runAtTickTime(
                40,
                () -> {
                    near(helper, 0, room.herald.position().distanceTo(home), "moved");
                    helper.setBlock(room.block(0, 0).above(), Blocks.AIR);
                });
        // Afterwards it is an enderman again.
        helper.runAtTickTime(
                START + LENGTH + 30,
                () -> {
                    room.herald.invulnerableTime = 0;
                    float before = room.herald.getHealth();
                    room.herald.hurt(room.herald.damageSources().thrown(arrow[0], archer.body), 8);
                    same(helper, before, room.herald.getHealth(), "projectiles miss it");
                    same(helper, true, room.herald.position().distanceTo(home) > 1, "it dodged");
                });
        room.done(START + LENGTH + 31);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_arrow", timeoutTicks = 200)
    public void anArrowThatLandsDrawsIt(GameTestHelper helper) {
        Room room = new Room(helper, 130);
        Actor archer = room.player(0, 12);
        room.expose();
        helper.runAtTickTime(
                10, () -> room.shoot(archer, room.at(7, 0).add(0, 2, 0), new Vec3(0, -1, 0)));
        helper.runAtTickTime(20, () -> room.hears(7, 0, "where the arrow landed"));
        room.done(22);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_opens", timeoutTicks = 300)
    public void theEyeOpensWithAWarningOnTheNearestPlayer(GameTestHelper helper) {
        Room room = new Room(helper, 150);
        Actor far = room.player(0, 9);
        Actor close = room.player(5, 0);
        room.herald.setTarget(far.body);
        room.expose();
        helper.runAtTickTime(
                8, () -> helper.assertTrue(room.herald.getTarget() == null, "has a target"));
        helper.runAtTickTime(
                START + LENGTH - 15,
                () -> {
                    same(helper, true, Behaviors.isSightless(room.herald), "still shut");
                    same(
                            helper,
                            "eye_opens",
                            BossPoses.pose(room.herald, Keywords.VOID_HERALD).move(),
                            "warning");
                    // East is a quarter turn left of south.
                    near(helper, -90, room.herald.getYRot(), "faces the nearest");
                });
        helper.runAtTickTime(
                START + LENGTH + 5,
                () -> {
                    same(helper, false, Behaviors.isSightless(room.herald), "over");
                    same(helper, close.body, room.herald.getTarget(), "target");
                });
        room.done(START + LENGTH + 6);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_death", timeoutTicks = 200)
    public void dyingEndsItAndItStopsListening(GameTestHelper helper) {
        Room room = new Room(helper, 170);
        Actor player = room.player(0, 6);
        room.expose();
        helper.runAtTickTime(10, () -> player.go(Gait.SPRINT, 0, 6));
        helper.runAtTickTime(14, () -> room.herald.kill());
        helper.runAtTickTime(
                16,
                () -> {
                    same(helper, false, Behaviors.isSightless(room.herald), "over");
                    room.shoot(player, room.at(3, 0).add(0, 2, 0), new Vec3(0, -1, 0));
                });
        room.done(30);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_aggro", timeoutTicks = 300)
    public void goesToTheNoiseAndThenToWhoeverHurtItMost(GameTestHelper helper) {
        Room room = new Room(helper, 210);
        Actor striker = room.player(12, 0);
        Actor walker = room.player(0, 8);
        helper.runAtTickTime(
                2,
                () -> {
                    room.hurtBy(striker, 30);
                    room.hurtBy(walker, 2);
                });
        room.expose();
        helper.runAtTickTime(10, () -> walker.go(Gait.SPRINT, 0, 8));
        helper.runAtTickTime(
                40,
                () -> {
                    room.hears(0, 8, "the loud one");
                    helper.assertTrue(room.herald.getTarget() == null, "has a target");
                });
        helper.runAtTickTime(
                START + LENGTH - 15,
                () -> {
                    same(helper, true, Behaviors.isSightless(room.herald), "still shut");
                    // East, where the one who hurt it most stands, though the other is nearer.
                    near(helper, -90, room.herald.getYRot(), "the warning faces them");
                });
        helper.runAtTickTime(
                START + LENGTH + 5,
                () -> same(helper, striker.body, room.herald.getTarget(), "target"));
        room.done(START + LENGTH + 6);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_away_close", timeoutTicks = 200)
    public void sneakingStraightBackFromCloseEscapesTheSweep(GameTestHelper helper) {
        hitAndLeave(helper, 230, 1.25, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_away", timeoutTicks = 200)
    public void sneakingStraightBackEscapesTheSweep(GameTestHelper helper) {
        hitAndLeave(helper, 290, 1.8, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_corner_close", timeoutTicks = 200)
    public void sneakingOffCornerwiseFromCloseEscapesTheSweep(GameTestHelper helper) {
        hitAndLeave(helper, 310, 1.25, 45, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_corner", timeoutTicks = 200)
    public void sneakingOffCornerwiseEscapesTheSweep(GameTestHelper helper) {
        hitAndLeave(helper, 330, 1.8, 45, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_stood", timeoutTicks = 200)
    public void standingStillIsSwept(GameTestHelper helper) {
        hitAndLeave(helper, 350, 1.8, 45, false);
    }

    /**
     * A player this far from it, this many degrees east of south, hits it and, if they leave,
     * sneaks straight away from it from the moment the sweep winds up.
     */
    private static void hitAndLeave(
            GameTestHelper helper, int height, double distance, double degrees, boolean leaves) {
        Room room = new Room(helper, height);
        Vec3 way =
                new Vec3(Math.sin(Math.toRadians(degrees)), 0, Math.cos(Math.toRadians(degrees)));
        Actor player = room.player(way.x * distance, way.z * distance);
        boolean[] swept = new boolean[1];
        helper.onEachTick(() -> {
            String move = BossPoses.pose(room.herald, Keywords.VOID_HERALD).move();
            swept[0] |= move.equals("swipe");
            if (leaves && move.equals("swipe")) {
                // A sneaking player covers 1.3 blocks in a second.
                player.body.setShiftKeyDown(true);
                player.body.setPos(player.body.position().add(way.scale(0.065)));
            }
        });
        helper.runAtTickTime(
                61,
                () ->
                        same(
                                helper,
                                true,
                                Behaviors.startMove(room.herald, "vulnerable"),
                                "exposed"));
        helper.runAtTickTime(65, () -> room.hurtBy(player, 4));
        helper.runAtTickTime(
                110,
                () -> {
                    same(helper, true, swept[0], "swept at them");
                    same(
                            helper,
                            leaves,
                            player.body.getHealth() == player.body.getMaxHealth(),
                            "unhurt");
                });
        room.done(111);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_own", timeoutTicks = 300)
    public void itsOwnClawsGiveNobodyAway(GameTestHelper helper) {
        Room room = new Room(helper, 250);
        Actor player = room.player(0, 4);
        helper.runAtTickTime(
                61,
                () ->
                        same(
                                helper,
                                true,
                                Behaviors.startMove(room.herald, "vulnerable"),
                                "exposed"));
        // Hurt, thrown up and set down again by it.
        helper.runAtTickTime(
                65, () -> player.body.hurt(room.herald.damageSources().mobAttack(room.herald), 4));
        helper.runAtTickTime(67, () -> player.lift(0.5, false));
        helper.runAtTickTime(72, () -> player.lift(0, true));
        helper.runAtTickTime(76, () -> room.deaf("its own doing"));
        // Their own jump is heard again, and so is pain from elsewhere.
        helper.runAtTickTime(80, () -> player.lift(0.5, false));
        helper.runAtTickTime(83, () -> room.hears(0, 4, "a jump afterwards"));
        helper.runAtTickTime(84, () -> player.go(Gait.SNEAK, 4, 4));
        helper.runAtTickTime(
                110,
                () -> {
                    player.body.invulnerableTime = 0;
                    player.body.hurt(room.herald.damageSources().cactus(), 2);
                });
        helper.runAtTickTime(113, () -> room.hears(4, 4, "pain from a cactus"));
        room.done(115);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sightless_trident", timeoutTicks = 200)
    public void aTridentHurtsItAndFallsOrReturns(GameTestHelper helper) {
        Room room = new Room(helper, 270);
        Actor thrower = room.player(0, 6);
        room.expose();
        ThrownTrident[] tridents = new ThrownTrident[2];
        float[] health = new float[1];
        helper.runAtTickTime(
                10,
                () -> {
                    health[0] = room.herald.getHealth();
                    tridents[0] = room.hurl(thrower, new ItemStack(Items.TRIDENT));
                });
        helper.runAtTickTime(
                30,
                () -> {
                    helper.assertTrue(room.herald.getHealth() < health[0], "it hurt");
                    helper.assertTrue(
                            tridents[0].getZ() > room.herald.getZ(), "it flew on through");
                    health[0] = room.herald.getHealth();
                    room.herald.invulnerableTime = 0;
                    ItemStack loyal = new ItemStack(Items.TRIDENT);
                    loyal.enchant(
                            helper.getLevel()
                                    .registryAccess()
                                    .lookupOrThrow(Registries.ENCHANTMENT)
                                    .getOrThrow(Enchantments.LOYALTY),
                            3);
                    tridents[1] = room.hurl(thrower, loyal);
                });
        helper.runAtTickTime(
                45,
                () -> {
                    helper.assertTrue(room.herald.getHealth() < health[0], "the loyal one hurt");
                    helper.assertTrue(tridents[1].isNoPhysics(), "on its way back");
                    tridents[0].discard();
                    tridents[1].discard();
                });
        room.done(46);
    }

    /** What a player does each tick. */
    private enum Gait {
        STILL,
        SNEAK,
        WALK,
        SPRINT,
        AIR
    }

    /** A real server player in survival, which stays as it is put. */
    private static final class Actor {
        final Room room;
        final ServerPlayer body;
        Gait gait = Gait.STILL;
        Vec3 spot;
        private boolean other;

        Actor(Room room, ServerPlayer body) {
            this.room = room;
            this.body = body;
        }

        /** Goes there at once, without a sound, and from then on moves as told. */
        void go(Gait next, double x, double z) {
            spot = room.at(x, z);
            gait = next;
            other = false;
            // Creeping there, so that the step itself is not heard.
            body.setShiftKeyDown(true);
            body.setSprinting(false);
            body.setOnGround(next != Gait.AIR);
            body.setPos(spot.x, spot.y + (next == Gait.AIR ? 0.5 : 0), spot.z);
        }

        void lift(double height, boolean grounded) {
            gait = grounded ? Gait.STILL : Gait.AIR;
            body.setOnGround(grounded);
            body.setPos(body.getX(), spot.y + height, body.getZ());
        }

        /** A step to and fro, which is all that walking and sprinting are to a listener. */
        void tick() {
            if (gait == Gait.STILL || gait == Gait.AIR) {
                return;
            }
            // Not in the tick it arrived in, while still marked as sneaking.
            if (body.isShiftKeyDown() && gait != Gait.SNEAK) {
                if (body.position().equals(spot) && !other) {
                    other = true;
                    return;
                }
                body.setShiftKeyDown(false);
                body.setSprinting(gait == Gait.SPRINT);
            }
            other = !other;
            body.setPos(spot.x + (other ? 0.2 : 0), spot.y, spot.z);
        }
    }

    /** The boss on a floor of its own, facing south. Places are east and south of it. */
    private static final class Room {
        final GameTestHelper helper;
        final int height;
        final Mob herald;
        private final Vec3 home;
        private final List<Actor> actors = new ArrayList<>();

        Room(GameTestHelper helper, int height) {
            this.helper = helper;
            this.height = height;
            forceChunks(true);
            floor(Blocks.STONE);
            herald = spawn(helper, EntityType.ENDERMAN, Tier.NETHERITE, Keywords.VOID_HERALD);
            herald.setPos(herald.getX(), herald.getY() + height, herald.getZ());
            TestMobs.onlyMoves(herald, Keywords.VOID_HERALD, "swipe");
            home = herald.position();
            helper.onEachTick(() -> actors.forEach(Actor::tick));
        }

        Vec3 at(double x, double z) {
            return home.add(x, 0, z);
        }

        /** The floor block under a place, for the helper. */
        BlockPos block(int x, int z) {
            return POS.offset(x, height - 1, z);
        }

        Actor player(double x, double z) {
            ServerLevel level = helper.getLevel();
            CommonListenerCookie cookie =
                    CommonListenerCookie.createInitial(
                            new GameProfile(UUID.randomUUID(), "sightless-test"), false);
            ServerPlayer player =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 spot = at(x, z);
            player.teleportTo(spot.x, spot.y, spot.z);
            player.setOnGround(true);
            Actor actor = new Actor(this, player);
            actor.spot = spot;
            actors.add(actor);
            return actor;
        }

        void leave(Actor actor) {
            actors.remove(actor);
            helper.getLevel().getServer().getPlayerList().remove(actor.body);
        }

        void expose() {
            helper.runAtTickTime(
                    START,
                    () -> same(helper, true, Behaviors.startMove(herald, "vulnerable"), "exposed"));
        }

        void hurtBy(Actor attacker, float damage) {
            herald.invulnerableTime = 0;
            float before = herald.getHealth();
            herald.hurt(herald.damageSources().playerAttack(attacker.body), damage);
            helper.assertTrue(herald.getHealth() < before, "hurt");
        }

        /** A trident of this player's, thrown at it from the south. */
        ThrownTrident hurl(Actor thrower, ItemStack stack) {
            ThrownTrident trident = new ThrownTrident(helper.getLevel(), thrower.body, stack);
            trident.setPos(at(0, 3).add(0, 1.5, 0));
            trident.setDeltaMovement(0, 0, -1.5);
            helper.getLevel().addFreshEntity(trident);
            return trident;
        }

        /** An arrow of this player's, from a place of the test's choice. */
        Entity shoot(Actor archer, Vec3 from, Vec3 speed) {
            AbstractArrow arrow =
                    new Arrow(
                            helper.getLevel(),
                            archer.body,
                            new ItemStack(Items.ARROW),
                            new ItemStack(Items.BOW));
            arrow.setPos(from);
            arrow.setDeltaMovement(speed);
            helper.getLevel().addFreshEntity(arrow);
            return arrow;
        }

        void deaf(String when) {
            helper.assertTrue(
                    TestExposure.heard(herald) == null,
                    when + ": heard " + TestExposure.heard(herald));
        }

        void hears(double x, double z, String what) {
            Vec3 heard = TestExposure.heard(herald);
            helper.assertTrue(
                    heard != null && heard.subtract(at(x, z)).horizontalDistance() < 0.6,
                    what + ": expected " + at(x, z) + " but heard " + heard);
        }

        /** What lies beyond the test's own structure doesn't tick unless it is kept loaded. */
        private void forceChunks(boolean forced) {
            for (int x = -6; x <= 14; x += 4) {
                for (int z = -6; z <= 26; z += 4) {
                    BlockPos pos = helper.absolutePos(new BlockPos(x, 0, z));
                    helper.getLevel().setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, forced);
                }
            }
        }

        private void floor(Block block) {
            for (int x = -6; x <= 14; x++) {
                for (int z = -6; z <= 26; z++) {
                    helper.setBlock(new BlockPos(x, height + 1, z), block);
                }
            }
        }

        void done(int tick) {
            helper.runAtTickTime(
                    tick,
                    () -> {
                        List.copyOf(actors).forEach(this::leave);
                        herald.discard();
                        floor(Blocks.AIR);
                        forceChunks(false);
                        helper.succeed();
                    });
        }
    }
}
