package io.github.virtuouz.slop.vigils.test;

import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.fire.Fire;
import io.github.virtuouz.slop.vigils.fire.Known;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Resting, traveling, and what a blow does to it. */
public final class JourneyGameTest implements FabricGameTest {
    @GameTest(template = Stage.EMPTY, timeoutTicks = 400)
    public void restsOnceAndThenTravels(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        ServerPlayer bob = stage.join(3.5, 5.5);
        Fire here = stage.place(alice, 3, 3);
        Fire there = stage.far(alice);
        Known.teach(bob, here);
        stage.travel(bob, here, there);
        stage.told(bob, "why.unknown");

        stage.helper.assertTrue(!Known.knows(bob, there.id()), "Knows it without resting");
        bob.setPos(Vec3.atBottomCenterOf(there.at().pos()).add(2, 0, 0));
        use(bob, there);
        helper.assertTrue(Journeys.isOn(bob), "Doesn't rest");
        helper.runAfterDelay(
                65,
                () -> {
                    helper.assertTrue(Known.knows(bob, there.id()), "Rested, but isn't known");
                    stage.put(bob, 3.5, 5.5);
                    stage.travel(bob, here, there);
                    helper.assertTrue(Journeys.isOn(bob), "Doesn't travel");
                });
        helper.runAfterDelay(
                65 + 150,
                () -> helper.assertTrue(Journeys.isOn(bob), "There before 8 seconds were over"));
        helper.runAfterDelay(
                65 + 165,
                () -> {
                    double off = bob.position().distanceTo(Vec3.atBottomCenterOf(there.at().pos()));
                    helper.assertTrue(off < 3.5, "Came out " + off + " blocks from the fire");
                    helper.assertTrue(
                            Math.abs(bob.getY() - there.at().pos().getY()) < 0.01,
                            "Not on the ground");
                    helper.assertTrue(bob.level().noCollision(bob), "Came out inside of something");
                    long rest = Journeys.rest(bob);
                    helper.assertTrue(rest > 5900 && rest <= 6000, "Rests for " + rest);
                    stage.travel(bob, there, here);
                    stage.told(bob, "why.tired");
                    helper.assertTrue(!Journeys.isOn(bob), "Travels again at once");
                    stage.close();
                    helper.succeed();
                });
    }

    private static void use(ServerPlayer player, Fire fire) {
        player.gameMode.useItemOn(
                player,
                player.serverLevel(),
                ItemStack.EMPTY,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(
                        Vec3.atCenterOf(fire.at().pos()), Direction.UP, fire.at().pos(), false));
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 500)
    public void aBlowSetsBackAndAFightTakesTwiceAsLong(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        Fire there = stage.far(alice);
        ServerPlayer bob = stage.traveler(here, there);
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 6));
        helper.runAfterDelay(
                80,
                () -> {
                    double before = Journeys.done(bob);
                    helper.assertTrue(
                            Math.abs(before - 0.5) < 0.03, "Half the time, but " + before);
                    bob.hurt(bob.damageSources().mobAttack(zombie), 1);
                    double after = Journeys.done(bob);
                    // 2 of now 16 seconds.
                    helper.assertTrue(
                            Math.abs(before - after - 0.125) < 0.001, "Set back to " + after);
                });
        helper.runAfterDelay(
                100,
                () -> {
                    double done = Journeys.done(bob);
                    helper.assertTrue(
                            Math.abs(done - 0.4375) < 0.03, "Too fast for a fight: " + done);
                    bob.invulnerableTime = 0;
                    bob.hurt(bob.damageSources().onFire(), 1);
                    helper.assertTrue(Journeys.done(bob) >= done, "Burning set them back");
                });
        // The fight is over 10 seconds after the blow, with 1/16 + 120/320 done since.
        helper.runAfterDelay(270, () -> helper.assertTrue(Journeys.isOn(bob), "There too early"));
        helper.runAfterDelay(
                320,
                () -> {
                    helper.assertTrue(
                            !Journeys.isOn(bob) && Journeys.rest(bob) > 0, "Didn't get there");
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 300)
    public void onlyThePlayerGoesWithWhatTheyCarry(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        Fire there = stage.far(alice);
        ServerPlayer bob = stage.join(3.5, 5.5);
        Known.teach(bob, there);
        bob.getInventory().add(new ItemStack(Items.DIAMOND, 7));
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 2, 6));
        cow.setLeashedTo(bob, true);
        var wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(6, 2, 6));
        wolf.tame(bob);
        stage.travel(bob, here, there);
        helper.runAfterDelay(
                170,
                () -> {
                    helper.assertTrue(Journeys.rest(bob) > 0, "Didn't travel");
                    helper.assertTrue(
                            bob.getInventory().countItem(Items.DIAMOND) == 7
                                    && bob.getInventory().countItem(Items.LEAD) == 0,
                            "Carries something else than before");
                    helper.assertTrue(!cow.isLeashed(), "Still on the lead");
                    helper.assertItemEntityCountIs(Items.LEAD, new BlockPos(1, 2, 6), 3, 1);
                    helper.assertItemEntityCountIs(Items.DIAMOND, new BlockPos(4, 4, 4), 8, 0);
                    helper.assertTrue(
                            wolf.isOrderedToSit() && wolf.level() == helper.getLevel(),
                            "The wolf doesn't wait");
                    stage.close();
                    helper.succeed();
                });
    }

    /** Far into land that nobody has loaded, in another dimension. Alone, to see what it costs. */
    @GameTest(template = Stage.EMPTY, timeoutTicks = 1200, batch = "slop_vigils_asleep")
    public void travelsIntoAnotherDimensionThatIsAsleep(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos pos = new BlockPos(6007, 90, 6007);
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 3, 3))) {
            nether.setBlock(
                    near,
                    (near.getY() < pos.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(),
                    Block.UPDATE_CLIENTS);
        }
        var state = Vigil.BLOCK.defaultBlockState();
        nether.setBlockAndUpdate(pos, state);
        Vigil.BLOCK.setPlacedBy(nether, pos, state, alice, new ItemStack(Vigil.ITEM));
        Fire there = stage.at(nether, pos);
        ServerPlayer[] bob = {null};
        // The longest time of the server for one tick on the way, in nanoseconds.
        long[] longest = {0};
        // The same while nothing happens, for as long as a journey takes.
        long[] quiet = {0};
        int[] waited = {0};
        double[] when = {0};
        helper.onEachTick(() -> {
            var server = nether.getServer();
            long last = server.getTickTimesNanos()[(server.getTickCount() + 99) % 100];
            if (bob[0] == null) {
                boolean asleep =
                        nether.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4)
                                == null;
                if (!asleep) {
                    return;
                }
                if (waited[0]++ < 200) {
                    quiet[0] = waited[0] > 40 ? Math.max(quiet[0], last) : 0;
                    return;
                }
                bob[0] = stage.traveler(here, there);
                helper.assertTrue(Journeys.isOn(bob[0]), "Doesn't travel");
                return;
            }
            if (bob[0].level() != nether) {
                if (Journeys.done(bob[0]) > 0.01 && last > longest[0]) {
                    longest[0] = last;
                    when[0] = Journeys.done(bob[0]);
                }
                return;
            }
            SlopVigils.LOGGER.info(
                    "Into land that sleeps: the longest tick took {} ms, {} of the way, and {} ms"
                            + " while nothing happened",
                    longest[0] / 1e6,
                    when[0],
                    quiet[0] / 1e6);
            double off = bob[0].position().distanceTo(Vec3.atBottomCenterOf(pos));
            helper.assertTrue(off < 4, "Came out " + off + " blocks away");
            stage.close();
            helper.succeed();
        });
    }
}
