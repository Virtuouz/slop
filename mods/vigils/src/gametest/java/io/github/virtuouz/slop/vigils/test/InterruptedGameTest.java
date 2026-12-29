package io.github.virtuouz.slop.vigils.test;

import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.vigils.fire.Fire;
import io.github.virtuouz.slop.vigils.fire.Fires;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.fire.Visits;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import io.github.virtuouz.slop.vigils.test.Staged.Fight;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Everything that can come in the way of a journey. */
public final class InterruptedGameTest implements FabricGameTest {
    @GameTest(template = Stage.EMPTY)
    public void cannotSkipRestAtDeparture(GameTestHelper helper) {
        try (Stage stage = new Stage(helper)) {
            ServerPlayer alice = stage.join(1.5, 1.5);
            Fire here = stage.place(alice, 3, 3);
            ServerPlayer bob = stage.join(3.5, 5.5);
            Fire there = stage.far(bob);
            stage.travel(bob, here, there);
            helper.assertTrue(!Journeys.isOn(bob), "Left from an unknown fire");
            stage.told(bob, "why.unknown");
        }
        helper.succeed();
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 250)
    public void landingInsideABossFight(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        Fire there = stage.far(alice);
        ServerPlayer bob = stage.traveler(here, there);
        Vec3 stood = bob.position();
        // The fire itself is outside the fight, but the usual landing is inside.
        Vec3 landing = Vec3.atBottomCenterOf(there.at().pos().north(2));
        Fight fight = new Fight(Level.OVERWORLD, new BossFights.Running(landing, 1, List.of()));
        Staged.FIGHTS.add(fight);
        helper.runAfterDelay(
                170,
                () -> {
                    Staged.FIGHTS.remove(fight);
                    try (stage) {
                        helper.assertTrue(
                                bob.position().distanceTo(stood) < 0.1, "Landed inside the fight");
                        stage.told(bob, "why.boss_there");
                        helper.assertTrue(Journeys.rest(bob) == 0, "Charged for a failed trip");
                    }
                    helper.succeed();
                });
    }

    /** Something happens after two seconds; the player has to stay, and be told why. */
    private static void ends(
            GameTestHelper helper, String told, BiConsumer<Stage, ServerPlayer> what) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        Fire there = stage.far(alice);
        ServerPlayer bob = stage.traveler(here, there);
        helper.assertTrue(Journeys.isOn(bob), "Doesn't travel");
        helper.assertTrue(speed(bob) == 0, "Can walk");
        helper.runAfterDelay(
                40,
                () -> {
                    helper.assertTrue(Journeys.isOn(bob), "Ended by itself");
                    what.accept(stage, bob);
                });
        helper.runAfterDelay(
                48,
                () -> {
                    helper.assertTrue(!Journeys.isOn(bob), "Goes on");
                    if (told != null) {
                        stage.told(bob, told);
                    }
                    helper.assertTrue(speed(bob) > 0, "Still rooted");
                    helper.assertTrue(Journeys.rest(bob) == 0, "Has to rest for nothing");
                    stage.close();
                    helper.succeed();
                });
    }

    private static double speed(ServerPlayer player) {
        return player.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    @GameTest(template = Stage.EMPTY)
    public void sneakingLetsGo(GameTestHelper helper) {
        ends(helper, "why.let_go", (stage, bob) -> bob.setShiftKeyDown(true));
    }

    @GameTest(template = Stage.EMPTY)
    public void usingAnItemLetsGo(GameTestHelper helper) {
        ends(
                helper,
                "why.let_go",
                (stage, bob) -> {
                    ItemStack bread = new ItemStack(Items.BREAD);
                    bob.setItemInHand(InteractionHand.MAIN_HAND, bread);
                    bob.gameMode.useItem(bob, bob.serverLevel(), bread, InteractionHand.MAIN_HAND);
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void dyingEndsIt(GameTestHelper helper) {
        ends(helper, "why.not_alive", (stage, bob) -> bob.kill());
    }

    @GameTest(template = Stage.EMPTY)
    public void becomingASpectatorEndsIt(GameTestHelper helper) {
        ends(helper, "why.not_alive", (stage, bob) -> bob.setGameMode(GameType.SPECTATOR));
    }

    @GameTest(template = Stage.EMPTY)
    public void ridingEndsIt(GameTestHelper helper) {
        ends(
                helper,
                "why.riding",
                (stage, bob) ->
                        bob.startRiding(
                                stage.helper.spawnWithNoFreeWill(
                                        EntityType.PIG, new BlockPos(5, 2, 5)),
                                true));
    }

    @GameTest(template = Stage.EMPTY)
    public void sleepingEndsIt(GameTestHelper helper) {
        ends(helper, "why.asleep", (stage, bob) -> bob.startSleeping(bob.blockPosition()));
    }

    @GameTest(template = Stage.EMPTY)
    public void beingPushedAwayEndsIt(GameTestHelper helper) {
        ends(helper, "why.driven_away", (stage, bob) -> bob.setPos(bob.position().add(3.5, 0, 0)));
    }

    @GameTest(template = Stage.EMPTY)
    public void anotherDimensionEndsIt(GameTestHelper helper) {
        ends(
                helper,
                "why.driven_away",
                (stage, bob) -> bob.teleportTo(bob.server.getLevel(Level.END), 500, 80, 500, 0, 0));
    }

    @GameTest(template = Stage.EMPTY)
    public void theOwnFireTakenEndsIt(GameTestHelper helper) {
        ends(helper, "why.gone_here", (stage, bob) -> stage.helper.setBlock(3, 2, 3, Blocks.AIR));
    }

    @GameTest(template = Stage.EMPTY)
    public void theOtherFireTakenEndsIt(GameTestHelper helper) {
        ends(
                helper,
                "why.gone",
                (stage, bob) -> {
                    stage.helper.setBlock(4, 6, 4, Blocks.AIR);
                    // Bob knew it, and hears that too.
                    stage.told(bob, "lost");
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void theOtherFireMadePrivateEndsIt(GameTestHelper helper) {
        ends(
                helper,
                "why.private",
                (stage, bob) -> {
                    Fire there =
                            stage.at(
                                    stage.helper.getLevel(),
                                    stage.helper.absolutePos(new BlockPos(4, 6, 4)));
                    ServerPlayer alice = bob.server.getPlayerList().getPlayer(there.owner());
                    alice.setPos(Vec3.atBottomCenterOf(there.at().pos()).add(1, 0, 1));
                    Visits.change(alice, there.id(), "Mine", false);
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void aBossThereEndsIt(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(4, 6, 4));
        Fight fight =
                new Fight(
                        Level.OVERWORLD,
                        new BossFights.Running(Vec3.atCenterOf(pos), 3, List.of()));
        ends(
                helper,
                "why.boss_there",
                (stage, bob) -> {
                    Staged.FIGHTS.add(fight);
                    stage.helper.runAfterDelay(7, () -> Staged.FIGHTS.remove(fight));
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void nobodyLeavesTheFightOfABoss(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(4, 40, 4));
        ends(
                helper,
                "why.boss_here",
                (stage, bob) -> {
                    Fight fight =
                            new Fight(
                                    Level.OVERWORLD,
                                    new BossFights.Running(Vec3.atCenterOf(pos), 1, List.of(bob)));
                    Staged.FIGHTS.add(fight);
                    stage.helper.runAfterDelay(7, () -> Staged.FIGHTS.remove(fight));
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void whoeverLeavesTheGameIsStillThere(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        Fire there = stage.far(alice);
        ServerPlayer bob = stage.traveler(here, there);
        Vec3 stood = bob.position();
        helper.runAfterDelay(40, () -> stage.leave(bob));
        helper.runAfterDelay(
                42,
                () -> {
                    helper.assertTrue(!Journeys.isOn(bob), "Goes on without them");
                    ServerPlayer back = stage.join(bob.getGameProfile());
                    helper.assertTrue(back.position().distanceTo(stood) < 0.1, "Somewhere else");
                    helper.assertTrue(speed(back) > 0, "Rooted for good");
                    helper.assertTrue(!Journeys.isOn(back), "Goes on");
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 300)
    public void withoutSafeGroundNobodyArrives(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        Fire there = stage.far(alice);
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                if (x != 4 || z != 4) {
                    helper.setBlock(x, 5, z, Blocks.MAGMA_BLOCK);
                    helper.setBlock(x, 6, z, x % 2 == 0 ? Blocks.LAVA : Blocks.STONE);
                    helper.setBlock(x, 7, z, Blocks.STONE);
                    helper.setBlock(x, 8, z, Blocks.STONE);
                }
            }
        }
        ServerPlayer bob = stage.traveler(here, there);
        Vec3 stood = bob.position();
        helper.runAfterDelay(
                170,
                () -> {
                    stage.told(bob, "why.blocked");
                    helper.assertTrue(bob.position().distanceTo(stood) < 0.1, "Went somewhere");
                    helper.assertTrue(Journeys.rest(bob) == 0, "Has to rest for nothing");
                    stage.close();
                    for (int x = 0; x < 8; x++) {
                        for (int z = 0; z < 8; z++) {
                            helper.setBlock(x, 6, z, Blocks.AIR);
                        }
                    }
                    helper.succeed();
                });
    }

    /** As after a crash: the list knows a fire that the world doesn't. */
    @GameTest(template = Stage.EMPTY, timeoutTicks = 260)
    public void aFireMissingFromTheWorldIsStruck(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        Fire there = stage.far(alice);
        ServerPlayer bob = stage.traveler(here, there);
        Vec3 stood = bob.position();
        helper.getLevel().removeBlockEntity(there.at().pos());
        helper.getLevel().setBlockAndUpdate(there.at().pos(), Blocks.AIR.defaultBlockState());
        Fires fires = Fires.of(bob.server);
        helper.assertTrue(fires.get(there.id()) != null, "Struck before anybody looked");
        helper.runAfterDelay(
                170,
                () -> {
                    stage.told(bob, "why.gone");
                    helper.assertTrue(bob.position().distanceTo(stood) < 0.1, "Went somewhere");
                    helper.assertTrue(fires.get(there.id()) == null, "Still on the list");
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void forgedAndRepeatedWishesDoNothing(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        Fire there = stage.far(alice);
        Visits.change(alice, here.id(), "Home", true);

        ServerPlayer far = stage.join(3.5, 5.5);
        far.setPos(far.position().add(0, 0, 30));
        stage.travel(far, here, there);
        stage.told(far, "why.not_at_fire");
        Visits.change(far, here.id(), "Stolen", false);
        Visits.travel(far, here.id(), UUID.randomUUID());

        ServerPlayer bob = stage.join(3.5, 5.5);
        Visits.change(bob, here.id(), "Stolen", false);
        stage.told(bob, "not_yours");
        Visits.travel(bob, here.id(), here.id());
        stage.told(bob, "why.same");
        Fire now = stage.at(helper.getLevel(), here.at().pos());
        helper.assertTrue(now.name().equals("Home") && now.open(), "Changed by a stranger");

        ServerPlayer carl = stage.traveler(here, there);
        for (int i = 0; i < 100; i++) {
            stage.travel(carl, here, there);
        }
        helper.runAfterDelay(
                20,
                () -> {
                    helper.assertTrue(
                            Journeys.isOn(carl) && Journeys.done(carl) < 0.15,
                            "Faster by asking often");
                    helper.assertTrue(
                            !Journeys.isOn(far) && !Journeys.isOn(bob),
                            "Somebody travels who can't");
                    helper.assertBlockPresent(Vigil.BLOCK, new BlockPos(3, 2, 3));
                    stage.close();
                    helper.succeed();
                });
    }
}
