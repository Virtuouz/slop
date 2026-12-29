package io.github.virtuouz.slop.vigils.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import io.github.virtuouz.slop.vigils.obol.Asks;
import io.github.virtuouz.slop.vigils.obol.Companions;
import io.github.virtuouz.slop.vigils.obol.Obol;
import io.github.virtuouz.slop.vigils.obol.ObolMessages.State;
import io.github.virtuouz.slop.vigils.test.Staged.Fight;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Going to another player with the coin: asking, arriving, and all that can come in between. */
public final class VisitGameTest implements FabricGameTest {
    // As long as a journey takes in peace, and a little more.
    private static final int THERE = 170;

    @GameTest(template = Stage.EMPTY, timeoutTicks = 270)
    public void lastLandingAlreadyTaken(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer host = stage.join(4.5, 4.5);
        ServerPlayer guard = stage.join(4.5, 6.5);
        ServerPlayer bob = withCoin(stage, 1.5, 1.5);
        // Above the floor there is only one landing, and someone stands on it.
        helper.setBlock(4, 6, 4, Blocks.STONE);
        helper.setBlock(4, 6, 6, Blocks.STONE);
        host.setPos(host.position().add(0, 5, 0));
        guard.setPos(guard.position().add(0, 5, 0));
        Asks.ask(bob, host.getUUID());
        Asks.answer(host, bob.getUUID(), true);
        helper.runAfterDelay(
                THERE,
                () -> {
                    helper.assertTrue(Journeys.isOn(bob), "Arrived on top of another player");
                    stage.put(guard, 2.5, 2.5);
                });
        helper.runAfterDelay(
                THERE + 30,
                () -> {
                    arrived(helper, bob, host);
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 250)
    public void aHostOutsideAFightCannotBringSomeoneIntoIt(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer host = stage.join(4.5, 2.5);
        host.setYRot(0);
        ServerPlayer bob = withCoin(stage, 1.5, 6.5);
        Vec3 stood = bob.position();
        Fight fight =
                new Fight(
                        Level.OVERWORLD,
                        new BossFights.Running(host.position().add(0, 0, 2), 1, List.of()));
        Staged.FIGHTS.add(fight);
        Asks.ask(bob, host.getUUID());
        Asks.answer(host, bob.getUUID(), true);
        helper.runAfterDelay(
                THERE,
                () -> {
                    Staged.FIGHTS.remove(fight);
                    try (stage) {
                        stayed(helper, bob, stood);
                        stage.told(bob, "why.boss_there");
                    }
                    helper.succeed();
                });
    }

    private static ServerPlayer withCoin(Stage stage, double x, double z) {
        ServerPlayer player = stage.join(x, z);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Obol.ITEM));
        return player;
    }

    private static State state(ServerPlayer reads, ServerPlayer of) {
        return Asks.listFor(reads, false).others().stream()
                .filter(other -> other.id().equals(of.getUUID()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Not on the list"))
                .state();
    }

    /** They came out beside the other, on the ground, and still have exactly one coin. */
    private static void arrived(GameTestHelper helper, ServerPlayer player, ServerPlayer host) {
        helper.assertTrue(player.level() == host.level(), "In another dimension");
        double off = player.position().distanceTo(host.position());
        helper.assertTrue(off > 0.7 && off < 5, "Came out " + off + " blocks away");
        helper.assertTrue(player.level().noCollision(player), "Came out inside of something");
        helper.assertTrue(
                !player.level().getBlockState(player.blockPosition().below()).isAir(),
                "Came out in the air");
        helper.assertTrue(ObolGameTest.coins(player) == 1, "Not one coin");
        helper.assertTrue(Journeys.rest(player) > 5000, "Doesn't rest");
        helper.assertTrue(!Journeys.isOn(player), "Still travels");
    }

    private static void stayed(GameTestHelper helper, ServerPlayer player, Vec3 stood) {
        helper.assertTrue(!Journeys.isOn(player), "Travels");
        helper.assertTrue(player.position().distanceTo(stood) < 0.1, "Is somewhere else");
        helper.assertTrue(Journeys.rest(player) == 0, "Rests for nothing");
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 300)
    public void aYesLeadsBesideTheOther(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 1.5, 6.5);
        helper.assertTrue(state(bob, alice) == State.ASK, "Can't be asked");
        Asks.ask(bob, alice.getUUID());
        stage.told(bob, "obol.asked");
        helper.assertTrue(state(bob, alice) == State.ASKED, "Not asked");
        helper.runAfterDelay(
                20,
                () -> {
                    helper.assertTrue(!Journeys.isOn(bob), "Didn't wait for the answer");
                    Asks.answer(alice, bob.getUUID(), true);
                });
        helper.runAfterDelay(23, () -> helper.assertTrue(Journeys.isOn(bob), "Doesn't set out"));
        helper.runAfterDelay(
                20 + THERE,
                () -> {
                    arrived(helper, bob, alice);
                    stage.told(alice, "obol.came");
                    Asks.ask(bob, alice.getUUID());
                    stage.told(bob, "why.tired");
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void aNoHoldsForAWhile(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 1.5, 6.5);
        Vec3 stood = bob.position();
        Asks.ask(bob, alice.getUUID());
        Asks.answer(alice, bob.getUUID(), false);
        stage.told(bob, "obol.refused");
        helper.runAfterDelay(
                30,
                () -> {
                    stayed(helper, bob, stood);
                    Asks.ask(bob, alice.getUUID());
                    stage.told(bob, "obol.later");
                    helper.assertTrue(Asks.askers(alice.getUUID()).isEmpty(), "Asked again");
                    helper.assertTrue(state(bob, alice) == State.LATER, "Isn't told to wait");
                    // Coming back doesn't make it shorter either.
                    stage.leave(bob);
                    ServerPlayer back = stage.join(bob.getGameProfile());
                    Asks.ask(back, alice.getUUID());
                    helper.assertTrue(Asks.askers(alice.getUUID()).isEmpty(), "Asked once more");
                    // An old yes is worth nothing.
                    Asks.answer(alice, back.getUUID(), true);
                });
        helper.runAfterDelay(
                40,
                () -> {
                    ServerPlayer back = bob.server.getPlayerList().getPlayer(bob.getUUID());
                    helper.assertTrue(!Journeys.isOn(back), "Travels after a no");
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 700)
    public void noAnswerMeansNo(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 1.5, 6.5);
        Vec3 stood = bob.position();
        Asks.ask(bob, alice.getUUID());
        helper.runAfterDelay(
                590,
                () ->
                        helper.assertTrue(
                                Asks.askers(alice.getUUID()).size() == 1, "Gave up too early"));
        helper.runAfterDelay(
                605,
                () -> {
                    stage.told(bob, "obol.silence");
                    Asks.answer(alice, bob.getUUID(), true);
                });
        helper.runAfterDelay(
                610,
                () -> {
                    stayed(helper, bob, stood);
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void forgedWishesDoNothing(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 1.5, 6.5);
        ServerPlayer carl = withCoin(stage, 6.5, 6.5);
        ServerPlayer poor = stage.join(3.5, 3.5);
        Asks.ask(poor, alice.getUUID());
        stage.told(poor, "why.no_coin");
        Asks.ask(bob, bob.getUUID());
        Asks.ask(bob, UUID.randomUUID());
        stage.told(bob, "obol.nobody");
        Asks.answer(alice, bob.getUUID(), true);
        Asks.ask(bob, alice.getUUID());
        // Neither the one who asks nor a stranger can say yes.
        Asks.answer(bob, bob.getUUID(), true);
        Asks.answer(carl, bob.getUUID(), true);
        for (int i = 0; i < 100; i++) {
            Asks.ask(carl, alice.getUUID());
        }
        helper.assertTrue(Asks.askers(alice.getUUID()).size() == 2, "More than one question each");
        // Asking somebody else takes the first question back.
        ServerPlayer dora = withCoin(stage, 2.5, 2.5);
        Asks.ask(dora, alice.getUUID());
        Asks.ask(dora, poor.getUUID());
        helper.assertTrue(Asks.askers(alice.getUUID()).size() == 2, "Asks two at once");
        helper.assertTrue(Asks.askers(poor.getUUID()).size() == 1, "Doesn't ask the other");
        helper.runAfterDelay(
                10,
                () -> {
                    for (ServerPlayer one : List.of(alice, bob, carl, poor, dora)) {
                        helper.assertTrue(!Journeys.isOn(one), "Travels without a yes");
                    }
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void beingAskedCanBeTurnedOff(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 1.5, 6.5);
        ServerPlayer carl = withCoin(stage, 6.5, 6.5);
        Asks.ask(carl, alice.getUUID());
        Asks.setAskable(alice, false);
        stage.told(carl, "obol.refused");
        helper.assertTrue(state(bob, alice) == State.CLOSED, "The list doesn't say so");
        Asks.ask(bob, alice.getUUID());
        stage.told(bob, "obol.closed");
        helper.assertTrue(Asks.askers(alice.getUUID()).isEmpty(), "Asked all the same");
        stage.leave(alice);
        ServerPlayer back = stage.join(alice.getGameProfile());
        helper.assertTrue(!Asks.isAskable(back), "Forgotten");
        stage.close();
        helper.succeed();
    }

    private static void press(ServerPlayer player, ServerPlayer other) {
        player.interactOn(other, InteractionHand.MAIN_HAND);
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 300)
    public void companionsNeedNotAsk(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = withCoin(stage, 5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 4.5, 2.5);
        Companions all = Companions.of(alice.server);
        press(bob, alice);
        press(bob, alice);
        helper.assertTrue(!all.are(alice.getUUID(), bob.getUUID()), "One was enough");
        stage.told(alice, "obol.hold_yours");
        press(alice, bob);
        helper.assertTrue(all.are(bob.getUUID(), alice.getUUID()), "Aren't companions");
        // A list of those who can't be asked doesn't keep a companion out.
        Asks.setAskable(alice, false);
        stage.put(bob, 1.5, 6.5);
        Asks.ask(bob, alice.getUUID());
        helper.assertTrue(Journeys.isOn(bob), "Has to ask");
        helper.runAfterDelay(
                THERE,
                () -> {
                    arrived(helper, bob, alice);
                    // Either can end it, also while the other is away.
                    stage.leave(alice);
                    helper.assertTrue(state(bob, alice) == State.AWAY, "Not on the list");
                    Asks.part(bob, alice.getUUID());
                    helper.assertTrue(!all.are(alice.getUUID(), bob.getUUID()), "Can't be ended");
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void companionsAreSaved(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = withCoin(stage, 5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 4.5, 2.5);
        press(bob, alice);
        press(alice, bob);
        Companions all = Companions.of(alice.server);
        helper.assertTrue(all.isDirty(), "Won't be written");
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = all.save(new CompoundTag(), registries);
        helper.assertTrue(
                Companions.load(saved, registries).are(alice.getUUID(), bob.getUUID()),
                "Not saved");
        Asks.part(alice, bob.getUUID());
        stage.told(bob, "obol.parted");
        saved = all.save(new CompoundTag(), registries);
        helper.assertTrue(
                !Companions.load(saved, registries).are(alice.getUUID(), bob.getUUID()),
                "Back after a restart");
        stage.close();
        helper.succeed();
    }

    private interface Happens {
        void to(Stage stage, ServerPlayer alice, ServerPlayer bob);
    }

    /** Sets out, lets something happen, and sees that the journey ends for this reason. */
    private static void ends(GameTestHelper helper, String told, Happens what) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 1.5, 6.5);
        Vec3 stood = bob.position();
        Asks.ask(bob, alice.getUUID());
        Asks.answer(alice, bob.getUUID(), true);
        helper.runAfterDelay(
                40,
                () -> {
                    helper.assertTrue(Journeys.isOn(bob), "Doesn't travel");
                    what.to(stage, alice, bob);
                });
        helper.runAfterDelay(
                48,
                () -> {
                    stage.told(bob, told);
                    stayed(helper, bob, stood);
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void theOtherLeavingEndsIt(GameTestHelper helper) {
        ends(helper, "why.not_online", (stage, alice, bob) -> stage.leave(alice));
    }

    @GameTest(template = Stage.EMPTY)
    public void theOtherDyingEndsIt(GameTestHelper helper) {
        ends(helper, "why.not_there", (stage, alice, bob) -> alice.kill());
    }

    @GameTest(template = Stage.EMPTY)
    public void theOtherCanChangeTheirMind(GameTestHelper helper) {
        ends(
                helper,
                "why.sent_back",
                (stage, alice, bob) -> Asks.answer(alice, bob.getUUID(), false));
    }

    @GameTest(template = Stage.EMPTY)
    public void losingTheCoinEndsIt(GameTestHelper helper) {
        ends(helper, "why.no_coin", (stage, alice, bob) -> bob.getInventory().clearContent());
    }

    private static void fight(GameTestHelper helper, Fight fight) {
        Staged.FIGHTS.add(fight);
        helper.runAfterDelay(7, () -> Staged.FIGHTS.remove(fight));
    }

    @GameTest(template = Stage.EMPTY)
    public void aBossFightWithTheOtherEndsIt(GameTestHelper helper) {
        ends(
                helper,
                "why.boss_with",
                (stage, alice, bob) ->
                        fight(
                                helper,
                                new Fight(
                                        Level.OVERWORLD,
                                        new BossFights.Running(
                                                alice.position().add(0, 40, 0),
                                                1,
                                                List.of(alice)))));
    }

    @GameTest(template = Stage.EMPTY)
    public void aBossFightAroundTheTravelerEndsIt(GameTestHelper helper) {
        ends(
                helper,
                "why.boss_here",
                (stage, alice, bob) ->
                        fight(
                                helper,
                                new Fight(
                                        Level.OVERWORLD,
                                        new BossFights.Running(
                                                bob.position().add(0, 40, 0), 1, List.of(bob)))));
    }

    @GameTest(template = Stage.EMPTY)
    public void whoeverLeavesIsStillThereWithTheirCoin(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 1.5, 6.5);
        Vec3 stood = bob.position();
        Asks.ask(bob, alice.getUUID());
        Asks.answer(alice, bob.getUUID(), true);
        helper.runAfterDelay(40, () -> stage.leave(bob));
        helper.runAfterDelay(
                43,
                () -> {
                    stage.told(alice, "obol.stays");
                    ServerPlayer back = stage.join(bob.getGameProfile());
                    stayed(helper, back, stood);
                    helper.assertTrue(ObolGameTest.coins(back) == 1, "Not one coin");
                    stage.close();
                    helper.succeed();
                });
    }

    /** The other goes into another dimension meanwhile, and is found there. */
    @GameTest(template = Stage.EMPTY, timeoutTicks = 1200, batch = "slop_vigils_visit_nether")
    public void followsIntoAnotherDimension(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 1.5, 6.5);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos pos = new BlockPos(4007, 90, 4007);
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 3, 3))) {
            nether.setBlockAndUpdate(
                    near,
                    (near.getY() < pos.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState());
        }
        Asks.ask(bob, alice.getUUID());
        Asks.answer(alice, bob.getUUID(), true);
        helper.runAfterDelay(
                40,
                () -> {
                    helper.assertTrue(Journeys.isOn(bob), "Doesn't travel");
                    alice.teleportTo(nether, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
                });
        helper.onEachTick(() -> {
            // Tests race through their ticks, and land would seem to take minutes to load.
            LockSupport.parkNanos(20_000_000);
            if (bob.level() == nether) {
                arrived(helper, bob, alice);
                stage.close();
                helper.succeed();
            }
        });
    }

    /** Over lava they wait until the other stands somewhere, and give up after a while. */
    @GameTest(template = Stage.EMPTY, timeoutTicks = 900)
    public void nobodyArrivesInLavaOrInTheAir(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(5.5, 1.5);
        ServerPlayer bob = withCoin(stage, 1.5, 6.5);
        ServerPlayer carl = withCoin(stage, 6.5, 6.5);
        Vec3 stood = bob.position();
        // High above everything.
        alice.setNoGravity(true);
        alice.setPos(alice.position().add(0, 20, 0));
        for (ServerPlayer one : List.of(bob, carl)) {
            Asks.ask(one, alice.getUUID());
            Asks.answer(alice, one.getUUID(), true);
        }
        helper.runAfterDelay(
                300,
                () -> {
                    helper.assertTrue(
                            Journeys.isOn(bob) && Journeys.done(bob) < 0.9, "Doesn't wait");
                    Journeys.stop(carl, null);
                });
        helper.runAfterDelay(
                580,
                () -> {
                    stage.told(bob, "why.blocked_with");
                    stayed(helper, bob, stood);
                    // Now with firm ground, but lava around all of it.
                    for (int x = 0; x < 8; x++) {
                        for (int z = 0; z < 8; z++) {
                            helper.setBlock(x, 21, z, Blocks.STONE);
                            helper.setBlock(x, 22, z, x == 7 && z == 1 ? Blocks.AIR : Blocks.LAVA);
                        }
                    }
                    helper.setBlock(5, 22, 1, Blocks.AIR);
                    helper.setBlock(6, 22, 1, Blocks.MAGMA_BLOCK);
                    helper.setBlock(5, 22, 2, Blocks.STONE);
                    helper.setBlock(4, 22, 1, Blocks.STONE);
                    helper.setBlock(5, 22, 0, Blocks.STONE);
                    helper.setBlock(7, 22, 2, Blocks.STONE);
                    helper.setBlock(7, 22, 0, Blocks.STONE);
                    alice.setPos(helper.absoluteVec(new Vec3(5.5, 22, 1.5)));
                    Asks.ask(carl, alice.getUUID());
                    Asks.answer(alice, carl.getUUID(), true);
                });
        helper.runAfterDelay(
                760,
                () -> {
                    arrived(helper, carl, alice);
                    BlockPos feet = carl.blockPosition();
                    helper.assertTrue(
                            carl.level().getFluidState(feet).isEmpty()
                                    && !carl.level()
                                            .getBlockState(feet.below())
                                            .is(Blocks.MAGMA_BLOCK),
                            "Stands on or in something that hurts");
                    stage.close();
                    for (int x = 0; x < 8; x++) {
                        for (int z = 0; z < 8; z++) {
                            helper.setBlock(x, 22, z, Blocks.AIR);
                            helper.setBlock(x, 21, z, Blocks.AIR);
                        }
                    }
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 400)
    public void tenAtOnceEachFindAPlace(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(4.5, 4.5);
        List<ServerPlayer> ten = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ServerPlayer one = stage.join(new GameProfile(UUID.randomUUID(), "guest" + i));
            // On a floor of their own.
            helper.setBlock(i % 5, 12, i / 5, Blocks.STONE);
            one.setPos(helper.absoluteVec(new Vec3(i % 5 + 0.5, 13, i / 5 + 0.5)));
            one.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Obol.ITEM));
            Asks.ask(one, alice.getUUID());
            ten.add(one);
        }
        helper.assertTrue(Asks.askers(alice.getUUID()).size() == 10, "Not all could ask");
        ten.forEach(one -> Asks.answer(alice, one.getUUID(), true));
        helper.runAfterDelay(
                THERE,
                () -> {
                    for (ServerPlayer one : ten) {
                        arrived(helper, one, alice);
                        for (ServerPlayer other : ten) {
                            helper.assertTrue(
                                    one == other
                                            || one.position().distanceTo(other.position()) > 0.5,
                                    "Two in one place");
                        }
                    }
                    stage.close();
                    for (int i = 0; i < 10; i++) {
                        helper.setBlock(i % 5, 12, i / 5, Blocks.AIR);
                    }
                    helper.succeed();
                });
    }
}
