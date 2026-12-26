package io.github.virtuouz.slop.downed.test;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.downed.SlopDowned;
import io.github.virtuouz.slop.downed.api.GettingUp;
import io.github.virtuouz.slop.downed.impl.DownedConfig;
import io.github.virtuouz.slop.downed.impl.Downs;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;

/** Going down, bleeding out and what kills at once. */
public final class BleedingGameTest implements FabricGameTest {
    private static int deaths(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void whoeverIsAloneGoesDownAndDiesOnceOfWhatBroughtThemDown(GameTestHelper helper) {
        Players players = new Players(helper);
        ServerPlayer player = players.join(3, 3);
        player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 6, 2, 6);
        zombie.setCustomName(Component.literal("Gerold"));
        players.strike(player, player.damageSources().mobAttack(zombie));

        helper.assertTrue(player.isAlive() && Downed.is(player), "Not down");
        helper.assertTrue(Held.is(player), "Not held");
        players.near(player.getHealth(), 20, 0.01, "Health");
        helper.assertTrue(deaths(player) == 0, "Counted as a death already");
        helper.assertTrue(TestWays.of(TestWays.DEATHS, player).isEmpty(), "Death event");
        helper.assertTrue(TestWays.of(TestWays.DOWNS, player).size() == 1, "No down event");
        helper.runAfterDelay(
                300,
                () -> {
                    players.near(player.getHealth(), 10, 0.8, "Health after half the time");
                    players.near(GettingUp.secondsLeft(player), 15, 1.1, "Time left");
                });
        helper.runAfterDelay(570, () -> helper.assertTrue(player.isAlive(), "Dead too early"));
        helper.runAfterDelay(
                625,
                () -> {
                    helper.assertTrue(player.isDeadOrDying(), "Still alive");
                    helper.assertFalse(Downed.is(player), "Dead and down");
                    var deaths = TestWays.of(TestWays.DEATHS, player);
                    helper.assertTrue(
                            deaths.size() == 1 && deaths.getFirst().getEntity() == zombie,
                            "Deaths: " + deaths);
                    helper.assertTrue(deaths(player) == 1, "Deaths counted: " + deaths(player));
                    helper.assertTrue(
                            player.getStats()
                                            .getValue(Stats.ENTITY_KILLED_BY.get(EntityType.ZOMBIE))
                                    == 1,
                            "Not killed by the zombie");
                    String message = player.getCombatTracker().getDeathMessage().getString();
                    helper.assertTrue(
                            message.contains("p0") && message.contains("Gerold"),
                            "Message: " + message);
                    int dropped =
                            helper
                                    .getLevel()
                                    .getEntitiesOfClass(
                                            ItemEntity.class, player.getBoundingBox().inflate(6))
                                    .stream()
                                    .map(ItemEntity::getItem)
                                    .filter(stack -> stack.is(Items.DIAMOND))
                                    .mapToInt(ItemStack::getCount)
                                    .sum();
                    helper.assertTrue(
                            dropped == 3,
                            "Dropped "
                                    + dropped
                                    + ", kept "
                                    + player.getInventory().countItem(Items.DIAMOND));
                    players.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aHitTakesMoreAndCanFinishThem(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 6, 2, 6);
            ServerPlayer player = players.join(3, 3);
            players.strike(player, player.damageSources().mobAttack(zombie));
            player.invulnerableTime = 0;
            helper.assertTrue(player.hurt(player.damageSources().cactus(), 5), "No damage");
            players.near(player.getHealth(), 15, 0.01, "Health");
            players.strike(player, player.damageSources().cactus());
            helper.assertTrue(player.isDeadOrDying(), "Alive");
            var deaths = TestWays.of(TestWays.DEATHS, player);
            helper.assertTrue(
                    deaths.size() == 1 && deaths.getFirst().getEntity() == zombie,
                    "Died of " + deaths);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTotemHelpsBeforeButNotAfter(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = players.join(3, 3);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            players.strike(player, player.damageSources().cactus());
            helper.assertTrue(player.isAlive() && !Downed.is(player), "The totem didn't help");
            helper.assertTrue(player.getOffhandItem().isEmpty(), "Still has it");
            players.near(player.getHealth(), 1, 0.01, "Health");

            player.removeAllEffects();
            players.strike(player, player.damageSources().cactus());
            helper.assertTrue(Downed.is(player), "Not down without one");
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            players.strike(player, player.damageSources().cactus());
            helper.assertTrue(player.isDeadOrDying(), "Saved on the ground");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatKillsForGoodDoes(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer killed = players.join(2, 2);
            killed.kill();
            helper.assertTrue(killed.isDeadOrDying(), "/kill only brought them down");
            ServerPlayer lost = players.join(3, 2);
            players.strike(lost, lost.damageSources().fellOutOfWorld());
            helper.assertTrue(lost.isDeadOrDying(), "The void only brought them down");
            ServerPlayer refused = players.join(4, 2);
            TestWays.NEVER_DOWN.add(refused.getUUID());
            players.strike(refused, refused.damageSources().cactus());
            helper.assertTrue(refused.isDeadOrDying(), "The event's no didn't count");
            helper.assertTrue(
                    TestWays.of(TestWays.DOWNS, killed).isEmpty()
                            && TestWays.of(TestWays.DOWNS, lost).isEmpty(),
                    "Down first");

            // Already down, it is the void that they die of.
            ServerPlayer falls = players.down(5, 2);
            players.strike(falls, falls.damageSources().fellOutOfWorld());
            String message = falls.getCombatTracker().getDeathMessage().getString();
            helper.assertTrue(
                    falls.isDeadOrDying() && !message.contains("pricked"), "Message: " + message);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void goingDownAgainIsTwiceAsFastAndADeathForgetsIt(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = players.join(3, 3);
            double[] seconds = {30, 15, 7.5};
            for (double expected : seconds) {
                players.strike(player, player.damageSources().cactus());
                players.near(GettingUp.secondsLeft(player), expected, 0.1, "Time left");
                helper.assertTrue(
                        GettingUp.now(player, TestWays.POTION, player, 1), "Doesn't get up");
            }
            players.strike(player, player.damageSources().cactus());
            Downs.giveUp(player);
            helper.assertTrue(player.isDeadOrDying(), "Didn't give up");
            ServerPlayer again =
                    helper.getLevel()
                            .getServer()
                            .getPlayerList()
                            .respawn(player, false, Entity.RemovalReason.KILLED);
            helper.assertTrue(
                    again.isAlive() && !Downed.is(again) && again.getMaxHealth() == 20,
                    "Respawned down");
            for (int i = 0; i < 61; i++) {
                again.tick();
            }
            players.strike(again, again.damageSources().cactus());
            players.near(GettingUp.secondsLeft(again), 30, 0.1, "Time left after a death");
            helper.getLevel().getServer().getPlayerList().remove(again);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void leavingIsNoWayOut(GameTestHelper helper) {
        Players players = new Players(helper);
        ServerPlayer leaves = players.join(3, 3);
        ServerPlayer staysAway = players.join(5, 3);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 6, 2, 6);
        players.strike(leaves, leaves.damageSources().mobAttack(zombie));
        leaves.invulnerableTime = 0;
        leaves.hurt(leaves.damageSources().cactus(), 4);
        players.strike(staysAway, staysAway.damageSources().mobAttack(zombie));
        players.leave(leaves);
        players.leave(staysAway);
        helper.runAfterDelay(
                100,
                () -> {
                    ServerPlayer back = players.join(leaves.getGameProfile());
                    helper.assertTrue(Downed.is(back) && Held.is(back), "Up after leaving");
                    players.near(back.getMaxHealth(), 20, 0.01, "Most health");
                });
        // The time away counts all at once, at the next look.
        helper.runAfterDelay(
                130,
                () -> {
                    ServerPlayer back =
                            helper.getLevel()
                                    .getServer()
                                    .getPlayerList()
                                    .getPlayer(leaves.getUUID());
                    players.near(back.getHealth(), 16 - 130 / 30.0, 1.1, "Health");
                    Downs.giveUp(back);
                    helper.assertTrue(back.isDeadOrDying(), "Can't give up");
                    helper.assertTrue(
                            TestWays.of(TestWays.DEATHS, back).getFirst().getEntity() == zombie,
                            "The killer was forgotten");
                    helper.assertTrue(
                            back.getCombatTracker()
                                    .getDeathMessage()
                                    .getString()
                                    .contains("Zombie"),
                            "The message was forgotten");
                });
        helper.runAfterDelay(650, () -> players.join(staysAway.getGameProfile()));
        helper.runAfterDelay(
                655,
                () -> {
                    helper.assertTrue(
                            TestWays.of(TestWays.DEATHS, staysAway).size() == 1,
                            "Whoever stays away too long doesn't die");
                    players.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theKillerGetsTheCreditOnlyAtTheEnd(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            helper.getLevel().getServer().setPvpAllowed(true);
            ServerPlayer killer = players.join(2, 2);
            ServerPlayer player = players.join(4, 2);
            players.strike(player, player.damageSources().playerAttack(killer));
            helper.assertTrue(Downed.is(player), "Not down");
            helper.assertTrue(
                    killer.getStats().getValue(Stats.CUSTOM.get(Stats.PLAYER_KILLS)) == 0,
                    "Credit for bringing down");
            // As the game does five seconds after a blow.
            player.setLastHurtByPlayer(null);
            Downs.giveUp(player);
            helper.assertTrue(
                    killer.getStats().getValue(Stats.CUSTOM.get(Stats.PLAYER_KILLS)) == 1,
                    "No credit for the kill");
            helper.assertTrue(player.getKillCredit() == killer, "" + player.getKillCredit());
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "keep_inventory")
    public void theRuleToKeepEverythingHolds(GameTestHelper helper) {
        var rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        rule.set(true, helper.getLevel().getServer());
        try (Players players = new Players(helper)) {
            ServerPlayer player = players.join(3, 3);
            player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
            players.strike(player, player.damageSources().cactus());
            Downs.giveUp(player);
            helper.assertTrue(player.isDeadOrDying(), "Alive");
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 3, "Dropped");
        } finally {
            rule.set(false, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "downed_config")
    public void switchedOffItIsAsWithoutTheMod(GameTestHelper helper) {
        DownedConfig d = DownedConfig.DEFAULT;
        try (Players players = new Players(helper)) {
            ServerPlayer down = players.down(3, 3);
            SlopDowned.CONFIG.save(new DownedConfig(false, 20, 30, 4, 30, 5, 2, 20, 1));
            ServerPlayer player = players.join(5, 3);
            players.strike(player, player.damageSources().cactus());
            helper.assertTrue(player.isDeadOrDying(), "Down instead of dead");
            Downs.tick(down);
            helper.assertTrue(!Downed.is(down) && down.isAlive(), "Left lying");

            SlopDowned.CONFIG.save(new DownedConfig(true, 40, 10, 4, 30, 5, 2, 20, 1));
            ServerPlayer tough = players.down(3, 5);
            players.near(tough.getHealth(), 40, 0.01, "Health");
            players.near(GettingUp.secondsLeft(tough), 10, 0.1, "Time left");
        } finally {
            SlopDowned.CONFIG.save(d);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void creativeAndSpectatingPlayersAreNeverDown(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = players.join(3, 3);
            player.setGameMode(GameType.CREATIVE);
            players.strike(player, player.damageSources().cactus());
            helper.assertTrue(player.isAlive() && !Downed.is(player), "Hurt in creative");
            ServerPlayer down = players.down(5, 3);
            down.setGameMode(GameType.CREATIVE);
            Downs.tick(down);
            helper.assertTrue(!Downed.is(down) && down.getMaxHealth() == 20, "Still down");
        }
        helper.succeed();
    }
}
