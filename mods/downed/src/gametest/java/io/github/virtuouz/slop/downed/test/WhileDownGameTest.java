package io.github.virtuouz.slop.downed.test;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.downed.impl.Downs;
import io.github.virtuouz.slop.downed.impl.Holding;
import io.github.virtuouz.slop.downed.impl.Messages;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.BlockHitResult;

/** What somebody on the ground can't do, and what goes on around them. */
public final class WhileDownGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void handsDoNothing(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 4, 2, 3);
            helper.setBlock(new BlockPos(3, 2, 4), Blocks.LEVER);
            BlockPos lever = helper.absolutePos(new BlockPos(3, 2, 4));
            ServerPlayer player = players.down(3, 3);
            Level level = player.level();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE, 2));
            helper.assertTrue(
                    AttackEntityCallback.EVENT
                                    .invoker()
                                    .interact(
                                            player, level, InteractionHand.MAIN_HAND, zombie, null)
                            == InteractionResult.FAIL,
                    "Attacks");
            helper.assertTrue(
                    AttackBlockCallback.EVENT
                                    .invoker()
                                    .interact(
                                            player,
                                            level,
                                            InteractionHand.MAIN_HAND,
                                            lever,
                                            Direction.UP)
                            == InteractionResult.FAIL,
                    "Breaks blocks");
            player.gameMode.useItem(
                    player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertFalse(player.isUsingItem(), "Eats");
            player.gameMode.useItemOn(
                    player,
                    level,
                    player.getMainHandItem(),
                    InteractionHand.MAIN_HAND,
                    new BlockHitResult(lever.getCenter(), Direction.UP, lever, false));
            helper.assertFalse(
                    level.getBlockState(lever).getValue(LeverBlock.POWERED), "Pulls a lever");
            for (Action action :
                    new Action[] {
                        Action.DROP_ITEM, Action.DROP_ALL_ITEMS, Action.SWAP_ITEM_WITH_OFFHAND
                    }) {
                player.connection.handlePlayerAction(
                        new ServerboundPlayerActionPacket(action, BlockPos.ZERO, Direction.DOWN));
                helper.assertTrue(player.getMainHandItem().getCount() == 2, "" + action);
            }
            // Only what another mod lets through.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.HONEY_BOTTLE));
            player.gameMode.useItem(
                    player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertTrue(player.isUsingItem(), "Can't drink what is let through");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void givingUpHasToBeHeld(GameTestHelper helper) {
        Holding key = new Holding();
        // Down since before the fall, such as with a finger still on it.
        key.tick(false, true, 20);
        for (int i = 0; i < 40; i++) {
            helper.assertFalse(key.tick(true, true, 20), "Held since before the fall");
        }
        key.tick(true, false, 20);
        for (int i = 0; i < 20; i++) {
            helper.assertFalse(key.tick(true, true, 20), "Too early, after " + i);
        }
        key.tick(true, false, 20);
        for (int i = 0; i < 20; i++) {
            helper.assertFalse(key.tick(true, true, 20), "Letting go didn't reset it");
        }
        helper.assertTrue(key.tick(true, true, 20), "Not after a second");
        helper.assertFalse(key.tick(true, true, 20), "Twice");
        key.tick(true, false, 0);
        helper.assertTrue(key.tick(true, true, 0), "Not at once with 0");
        helper.assertTrue(
                Messages.shared().shown().giveUpSeconds() == 1, "Players aren't told the setting");
        helper.succeed();
    }

    /** The command, for players without a key for it, doesn't wait. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theCommandGivesUpAtOnce(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = players.down(3, 3);
            player.server
                    .getCommands()
                    .performPrefixedCommand(player.createCommandSourceStack(), "downed give_up");
            helper.assertTrue(player.isDeadOrDying(), "Still alive");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theyCrawlAndNothingHealsThem(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = players.join(3, 3);
            player.getAttribute(Attributes.MAX_HEALTH)
                    .addPermanentModifier(
                            new AttributeModifier(
                                    ResourceLocation.withDefaultNamespace("test"),
                                    20,
                                    AttributeModifier.Operation.ADD_VALUE));
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 1));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 4));
            Boat boat = helper.spawn(EntityType.BOAT, 3, 2, 3);
            helper.assertTrue(player.startRiding(boat, true), "Doesn't ride");
            player.setSprinting(true);
            players.strike(player, player.damageSources().cactus());
            helper.assertTrue(Downed.is(player), "Not down");
            helper.assertFalse(player.isPassenger(), "Still rides");
            helper.assertFalse(player.startRiding(boat, true), "Rides again");
            helper.assertFalse(player.isSprinting(), "Sprints");
            helper.assertTrue(player.getPose() == Pose.SWIMMING, "" + player.getPose());
            players.near(player.getMaxHealth(), 20, 0.01, "Most health");
            Downs.tick(player);
            players.near(player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.02, 0.001, "Speed");
            float before = player.getHealth();
            player.setHealth(before - 5);
            player.heal(10);
            players.near(player.getHealth(), before - 5, 0.01, "Health after healing");
            player.jumpFromGround();
            helper.assertTrue(player.getDeltaMovement().y <= 0, "Jumps");
            Downs.giveUp(player);
            players.near(player.getMaxHealth(), 40, 0.01, "Most health in the end");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theyStayDownInAnotherDimension(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = players.down(3, 3);
            var nether = helper.getLevel().getServer().getLevel(Level.NETHER);
            player.teleportTo(nether, 0, 100, 0, 0, 0);
            helper.assertTrue(player.level() == nether && Downed.is(player), "Up in the Nether");
            players.near(player.getMaxHealth(), 20, 0.01, "Most health");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void mobsTurnToWhoeverStandsButSpareNobody(GameTestHelper helper) {
        Players players = new Players(helper);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 2, 5);
        ServerPlayer down = players.down(4, 5);
        zombie.setTarget(down);
        look(down);
        helper.assertTrue(zombie.getTarget() == down, "Spares them");
        ServerPlayer stands = players.join(2, 2);
        look(down);
        helper.assertTrue(zombie.getTarget() == stands, "Doesn't turn: " + zombie.getTarget());
        players.close();
        helper.succeed();
    }

    /** They look once a second, by the player's age, which stands still for players of a test. */
    private static void look(ServerPlayer down) {
        down.tickCount = 20;
        Downs.tick(down);
    }
}
