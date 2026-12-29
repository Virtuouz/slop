package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.GraveEvents;
import io.github.virtuouz.slop.graves.api.Graves;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** From a player into a grave. */
public final class DeathGameTest implements FabricGameTest {
    private static final List<Grave> BEGUN = new ArrayList<>();

    static {
        GraveEvents.BEGUN.register((server, grave) -> BEGUN.add(grave));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everythingGoesIntoTheGrave(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
            player.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 40));
            player.getInventory().setItem(38, new ItemStack(Items.IRON_CHESTPLATE));
            player.getInventory().setItem(40, new ItemStack(Items.SHIELD));
            player.giveExperienceLevels(5);
            Party.die(player);
            GraveRecord grave = party.grave(player);
            party.is(party.items().size(), 0, "Items in the world");
            helper.assertEntityNotPresent(EntityType.EXPERIENCE_ORB);
            helper.assertTrue(
                    grave.kept().stream()
                            .map(Kept::slot)
                            .sorted()
                            .toList()
                            .equals(List.of(3, 20, 38, 40)),
                    "Slots " + grave.kept());
            party.is(grave.xp(), 35, "Experience");
            party.is(
                    (int)
                            BEGUN.stream()
                                    .filter(one -> one.owner().equals(player.getUUID()))
                                    .count(),
                    1,
                    "Times it was told");
            Grave seen = Graves.of(party.level.getServer(), player.getUUID()).getFirst();
            helper.assertTrue(
                    seen.cause().getString().contains(player.getScoreboardName()),
                    "Cause " + seen.cause().getString());
            party.is(seen.secondsLeft(), 30 * 60, "Seconds left");
        }
        helper.succeed();
    }

    // Alone, as the rule holds for every test.
    @GameTest(template = EMPTY_STRUCTURE, batch = "graves_keep_inventory")
    public void noGraveWithKeepInventory(GameTestHelper helper) {
        var rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        rule.set(true, helper.getLevel().getServer());
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
            player.giveExperienceLevels(5);
            // Another mod that drops something all the same.
            player.addTag("slop_graves_test");
            Party.die(player);
            party.is(party.graves(player).size(), 0, "Graves");
            party.is(party.lying(Items.TOTEM_OF_UNDYING), 1, "The other mod's drops");
            player = party.respawn(player);
            party.is(Party.on(player, Items.DIAMOND), 40, "Diamonds kept");
        } finally {
            rule.set(false, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noGraveForNothing(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            ItemStack cursed = new ItemStack(Items.DIAMOND_SWORD);
            cursed.enchant(
                    party.level
                            .registryAccess()
                            .registryOrThrow(Registries.ENCHANTMENT)
                            .getHolderOrThrow(Enchantments.VANISHING_CURSE),
                    1);
            player.getInventory().setItem(0, cursed);
            Party.die(player);
            party.is(party.graves(player).size(), 0, "Graves");
            party.is(party.count(player, Items.DIAMOND_SWORD), 0, "Vanishing swords");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatIsOnTheCursorAndInTheGridGoesIn(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.inventoryMenu.setCarried(new ItemStack(Items.DIAMOND, 7));
            player.inventoryMenu.getCraftSlots().setItem(0, new ItemStack(Items.EMERALD, 9));
            Party.die(player);
            player.doCloseContainer();
            GraveRecord grave = party.grave(player);
            party.is(Party.in(grave, Items.DIAMOND), 7, "Diamonds");
            party.is(Party.in(grave, Items.EMERALD), 9, "Emeralds");
            party.is(party.items().size(), 0, "Items in the world");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void otherModsAddAndKeepBack(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.addTag("slop_graves_test");
            player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
            player.getInventory().setItem(4, new ItemStack(Items.NETHER_STAR));
            Party.die(player);
            GraveRecord grave = party.grave(player);
            party.is(Party.in(grave, Items.DIAMOND), 40, "Diamonds");
            party.is(Party.in(grave, Items.TOTEM_OF_UNDYING), 1, "From the other mod's slots");
            party.is(Party.in(grave, Items.NETHER_STAR), 0, "Kept back by the other mod");
            party.is(party.items().size(), 0, "Items in the world");
        }
        helper.succeed();
    }

    /** Such as a stack larger than the game can save. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whatCantBeSavedDrops(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 200));
            player.getInventory().setItem(4, new ItemStack(Items.EMERALD, 10));
            Party.die(player);
            GraveRecord grave = party.grave(player);
            party.is(Party.in(grave, Items.DIAMOND), 0, "Diamonds in the grave");
            party.is(party.lying(Items.DIAMOND), 200, "Diamonds on the ground");
            party.is(Party.in(grave, Items.EMERALD), 10, "Emeralds in the grave");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void switchedOffEverythingDrops(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
            Party.with(
                    new GravesConfig(false, 30, false, 1, MerchantRules.DEFAULT),
                    () -> Party.die(player));
            party.is(party.graves(player).size(), 0, "Graves");
            party.is(party.lying(Items.DIAMOND), 40, "Diamonds on the ground");
        }
        helper.succeed();
    }

    /** A stand-in of another mod has nobody who could come back for its grave. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void standInsHaveNoGrave(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            FakePlayer fake = FakePlayer.get(party.level);
            fake.setPos(party.at(4, 2, 4));
            fake.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
            Deaths.drop(fake, party.level, () -> fake.getInventory().dropAll());
            party.is(party.graves(fake).size(), 0, "Graves");
            party.is(party.lying(Items.DIAMOND), 40, "Diamonds on the ground");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSecondDeathAtTheSameSpotStandsBeside(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND));
            Party.die(player);
            player = party.respawn(player);
            player.setPos(party.at(4, 2, 4));
            player.getInventory().setItem(0, new ItemStack(Items.EMERALD));
            Party.die(player);
            List<GraveRecord> graves = party.graves(player);
            party.is(graves.size(), 2, "Graves");
            double apart = graves.get(0).pos().distanceTo(graves.get(1).pos());
            helper.assertTrue(apart >= 0.99, "Only " + apart + " apart");
            helper.assertTrue(
                    Graves.of(party.level.getServer(), player.getUUID())
                            .getFirst()
                            .items()
                            .getFirst()
                            .is(Items.EMERALD),
                    "The newest isn't first");
            player = party.respawn(player);
            for (GraveRecord grave : graves) {
                party.use(player, grave);
            }
            party.is(Party.on(player, Items.DIAMOND), 1, "Diamonds");
            party.is(Party.on(player, Items.EMERALD), 1, "Emeralds");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void deathRightAfterChangingDimension(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 40));
            Ground.look(player);
            ServerLevel nether = party.level.getServer().getLevel(Level.NETHER);
            player.teleportTo(nether, 8, 70, 8, 0, 0);
            helper.assertTrue(player.level() == nether, "Not in the Nether");
            Party.die(player);
            helper.assertTrue(player.isAlive(), "The game spares them until they have arrived");
            player.hasChangedDimension();
            Party.die(player);
            GraveRecord grave = party.grave(player);
            helper.assertTrue(grave.level() == Level.NETHER, "It is in " + grave.level());
            helper.assertTrue(
                    grave.pos().closerThan(new Vec3(8, 70, 8), 140), "It is at " + grave.pos());
            party.is(Party.in(grave, Items.DIAMOND), 40, "Diamonds");
        }
        helper.succeed();
    }

    /** As mods do that punish leaving a fight. The player's file is written before that. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void deathOnLeavingTheGame(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 40));
            party.leave(player);
            player.setHealth(0);
            player.die(player.damageSources().genericKill());
            party.is(Party.in(party.grave(player), Items.DIAMOND), 40, "Diamonds in the grave");
            player = party.join(player.getGameProfile());
            party.is(party.count(player, Items.DIAMOND), 40, "Diamonds after coming back");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingOnTheDeathScreen(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 40));
            Party.die(player);
            UUID grave = party.grave(player).id();
            party.leave(player);
            player = party.join(player.getGameProfile());
            helper.assertTrue(party.grave(player).id().equals(grave), "Another grave");
            player = party.respawn(player);
            Graves.give(player, grave);
            party.is(party.count(player, Items.DIAMOND), 40, "Diamonds");
        }
        helper.succeed();
    }
}
