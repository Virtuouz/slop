package io.github.virtuouz.slop.downed.test;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.downed.api.GettingUp;
import io.github.virtuouz.slop.downed.impl.Hands;
import io.github.virtuouz.slop.downed.impl.Ways;
import java.util.List;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** A friend's hand, and the ways that other mods and data packs can add. */
public final class GettingUpGameTest implements FabricGameTest {
    /** Holds the use key as a player's game does: again every four ticks. */
    private static void hold(GameTestHelper helper, int from, int to, Runnable use) {
        for (int tick = from; tick <= to; tick += 4) {
            // The game keeps only one time for each object.
            helper.runAfterDelay(tick, () -> use.run());
        }
    }

    private static InteractionResult use(ServerPlayer helper, ServerPlayer down) {
        return UseEntityCallback.EVENT
                .invoker()
                .interact(helper, helper.level(), InteractionHand.MAIN_HAND, down, null);
    }

    private static void use(ServerPlayer player) {
        UseItemCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFriendsHandTakesFourSeconds(GameTestHelper helper) {
        Players players = new Players(helper);
        ServerPlayer down = players.down(3, 3);
        ServerPlayer friend = players.join(4, 3);
        hold(
                helper,
                1,
                100,
                () -> {
                    if (Downed.is(down)) {
                        helper.assertTrue(
                                use(friend, down) == InteractionResult.SUCCESS, "Refused");
                    }
                });
        helper.runAfterDelay(78, () -> helper.assertTrue(Downed.is(down), "Up too early"));
        helper.runAfterDelay(
                85,
                () -> {
                    helper.assertFalse(Downed.is(down), "Still down");
                    players.near(down.getHealth(), 6, 0.01, "Health");
                    players.near(down.getMaxHealth(), 20, 0.01, "Most health");
                    helper.assertTrue(
                            TestWays.of(TestWays.UPS, down).equals(List.of(Ways.HAND)), "Event");
                    helper.assertTrue(TestWays.of(TestWays.DEATHS, down).isEmpty(), "A death");
                    players.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void lettingGoOrAHitOnEitherBeginsAgain(GameTestHelper helper) {
        Players players = new Players(helper);
        ServerPlayer letGo = players.down(2, 2);
        ServerPlayer hit = players.down(2, 4);
        ServerPlayer helperHit = players.down(2, 6);
        ServerPlayer first = players.join(3, 2);
        ServerPlayer second = players.join(3, 4);
        ServerPlayer third = players.join(3, 6);
        hold(helper, 1, 41, () -> use(first, letGo));
        hold(helper, 65, 120, () -> use(first, letGo));
        hold(helper, 1, 120, () -> use(second, hit));
        hold(helper, 1, 120, () -> use(third, helperHit));
        helper.runAfterDelay(
                50,
                () -> {
                    hit.invulnerableTime = 0;
                    hit.hurt(hit.damageSources().cactus(), 1);
                    third.invulnerableTime = 0;
                    third.hurt(third.damageSources().cactus(), 1);
                });
        helper.runAfterDelay(
                120,
                () -> {
                    helper.assertTrue(Downed.is(letGo), "Up although the key was let go");
                    helper.assertTrue(Downed.is(hit), "Up although they were hit");
                    helper.assertTrue(Downed.is(helperHit), "Up although the helper was hit");
                    players.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aRescueBegunInTheLastSecondsSucceedsUnlessSomebodyIsHit(GameTestHelper helper) {
        Players players = new Players(helper);
        ServerPlayer late = players.down(2, 2);
        ServerPlayer hit = players.down(2, 6);
        ServerPlayer nobodys = players.down(6, 6);
        ServerPlayer first = players.join(3, 2);
        ServerPlayer second = players.join(2, 3);
        ServerPlayer third = players.join(3, 6);
        // A second and a half.
        for (ServerPlayer player : List.of(late, hit, nobodys)) {
            player.setHealth(1);
        }
        hold(helper, 1, 100, () -> use(first, late));
        hold(helper, 3, 100, () -> use(second, late));
        hold(helper, 1, 100, () -> use(third, hit));
        double[] left = new double[1];
        helper.runAfterDelay(10, () -> left[0] = GettingUp.secondsLeft(late));
        helper.runAfterDelay(
                50,
                () -> {
                    players.near(GettingUp.secondsLeft(late), left[0], 0.001, "Time left");
                    helper.assertTrue(nobodys.isDeadOrDying(), "Alive without help");
                    helper.assertTrue(Downed.is(hit), "Bled out while being helped");
                    hit.invulnerableTime = 0;
                    hit.hurt(hit.damageSources().cactus(), 2);
                    helper.assertTrue(hit.isDeadOrDying(), "Helping kept a hit off");
                });
        helper.runAfterDelay(
                85,
                () -> {
                    helper.assertTrue(late.isAlive() && !Downed.is(late), "Not up in time");
                    players.near(late.getHealth(), 6, 0.01, "Health");
                    players.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theBleedingStandsStillOnlyWhileSomebodyReallyHelps(GameTestHelper helper) {
        Players players = new Players(helper);
        ServerPlayer alone = players.down(2, 2);
        ServerPlayer hit = players.down(2, 4);
        ServerPlayer tapped = players.down(2, 6);
        ServerPlayer left = players.down(6, 2);
        ServerPlayer helpsHit = players.join(3, 4);
        ServerPlayer taps = players.join(3, 6);
        ServerPlayer leaves = players.join(6, 3);
        hold(helper, 1, 41, () -> use(helpsHit, hit));
        hold(helper, 1, 41, () -> use(leaves, left));
        // Again and again, but never long enough to be a held key.
        for (int tick = 1; tick < 105; tick += 14) {
            helper.runAfterDelay(tick, () -> use(taps, tapped));
        }
        helper.runAfterDelay(
                20,
                () -> {
                    hit.invulnerableTime = 0;
                    hit.hurt(hit.damageSources().cactus(), 2);
                    players.near(hit.getHealth(), 18, 0.01, "Health after a hit in the pause");
                });
        helper.runAfterDelay(42, () -> players.leave(leaves));
        helper.runAfterDelay(
                120,
                () -> {
                    double without = GettingUp.secondsLeft(alone);
                    players.near(without, 24, 0.11, "Without help");
                    players.near(GettingUp.secondsLeft(tapped), without, 0.11, "Tapping");
                    // Two seconds of help, and 2 points are 3 seconds.
                    players.near(GettingUp.secondsLeft(left), without + 2, 0.11, "Helper left");
                    double after = GettingUp.secondsLeft(hit) - without + 3;
                    helper.assertTrue(
                            after > 1.6 && after < 2.05, "A hit in between spared " + after + " s");
                    players.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void notEverybodyCanHelp(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer down = players.down(2, 2);
            ServerPlayer alsoDown = players.down(3, 2);
            ServerPlayer looksOn = players.join(3, 3);
            looksOn.setGameMode(GameType.SPECTATOR);
            ServerPlayer far = players.join(2, 2);
            far.setPos(down.position().add(9, 0, 0));
            helper.assertFalse(
                    GettingUp.goOn(down, Ways.HAND, down, ItemStack.EMPTY), "By themselves");
            helper.assertFalse(
                    GettingUp.goOn(down, Ways.HAND, alsoDown, ItemStack.EMPTY), "Also down");
            helper.assertFalse(
                    GettingUp.goOn(down, Ways.HAND, looksOn, ItemStack.EMPTY), "Spectating");
            helper.assertFalse(GettingUp.goOn(down, Ways.HAND, far, ItemStack.EMPTY), "Far away");
            far.setPos(down.position().add(2, 0, 0));
            helper.assertTrue(GettingUp.goOn(down, Ways.HAND, far, ItemStack.EMPTY), "Near");
            helper.assertFalse(
                    GettingUp.goOn(far, Ways.HAND, down, ItemStack.EMPTY), "Who isn't down");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherModGetsThemUpWithThePublicClassesAlone(GameTestHelper helper) {
        Players players = new Players(helper);
        ServerPlayer player = players.down(3, 3);
        TestWays.STAYS_DOWN.add(player.getUUID());
        helper.assertFalse(GettingUp.now(player, TestWays.POTION, player, 0.5F), "The event's no");
        TestWays.STAYS_DOWN.remove(player.getUUID());
        helper.assertTrue(GettingUp.now(player, TestWays.POTION, player, 0.5F), "Not up");
        players.near(player.getHealth(), 10, 0.01, "Health");
        helper.assertTrue(
                TestWays.of(TestWays.UPS, player).equals(List.of(TestWays.POTION)), "Event");
        helper.assertFalse(GettingUp.now(player, TestWays.POTION, player, 1), "Up twice");

        // A way that costs a level and that no hit breaks off.
        ServerPlayer poor = players.down(5, 3);
        ServerPlayer rich = players.down(5, 5);
        rich.giveExperienceLevels(2);
        hold(
                helper,
                1,
                20,
                () -> {
                    GettingUp.goOn(poor, TestWays.RITUAL, poor, ItemStack.EMPTY);
                    GettingUp.goOn(rich, TestWays.RITUAL, rich, ItemStack.EMPTY);
                });
        helper.runAfterDelay(
                6,
                () -> {
                    rich.invulnerableTime = 0;
                    rich.hurt(rich.damageSources().cactus(), 1);
                });
        helper.runAfterDelay(
                15,
                () -> {
                    helper.assertTrue(Downed.is(poor), "Up without paying");
                    helper.assertFalse(Downed.is(rich), "Still down");
                    helper.assertTrue(rich.experienceLevel == 1, "Levels " + rich.experienceLevel);
                    players.near(rich.getHealth(), 2, 0.01, "Health");
                    players.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void dataPacksAddWaysToUseAndDropAnItem(GameTestHelper helper) {
        Players players = new Players(helper);
        ServerPlayer uses = players.down(2, 2);
        uses.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SUGAR, 2));
        ServerPlayer drops = players.down(4, 2);
        drops.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLOWSTONE_DUST, 2));
        Hands.drops(drops);
        helper.assertFalse(Downed.is(drops), "Dropping didn't help");
        players.near(drops.getHealth(), 8, 0.01, "Health");
        helper.assertTrue(drops.getMainHandItem().getCount() == 1, "Not used up");

        // One is wrong as a whole, the other in a value that may be left out.
        ServerPlayer broken = players.down(6, 2);
        for (Item item : List.of(Items.DIRT, Items.GRAVEL)) {
            broken.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            Hands.drops(broken);
            helper.assertTrue(
                    Downed.is(broken) && broken.getMainHandItem().getCount() == 1,
                    "A broken file of " + item);
        }

        ServerPlayer bandaged = players.down(2, 5);
        ServerPlayer friend = players.join(3, 5);
        friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER));
        hold(
                helper,
                1,
                30,
                () -> {
                    use(uses);
                    use(friend, bandaged);
                });
        helper.runAfterDelay(
                26,
                () -> {
                    helper.assertFalse(Downed.is(uses), "Using didn't help");
                    players.near(uses.getHealth(), 10, 0.01, "Health");
                    helper.assertTrue(uses.getMainHandItem().getCount() == 1, "Not used up");
                    helper.assertFalse(Downed.is(bandaged), "The bandage didn't help");
                    players.near(bandaged.getHealth(), 20, 0.01, "Health");
                    helper.assertTrue(friend.getMainHandItem().getCount() == 1, "Used up");
                    players.close();
                    helper.succeed();
                });
    }
}
