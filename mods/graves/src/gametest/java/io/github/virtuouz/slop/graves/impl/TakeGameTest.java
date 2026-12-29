package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.graves.api.Graves;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;

/** From a grave back to a player. */
public final class TakeGameTest implements FabricGameTest {
    private static final String HELD = "slop_graves_test_held";

    static {
        Held.when(player -> player.getTags().contains(HELD));
    }

    private static ServerPlayer dead(Party party) {
        ServerPlayer player = party.join(4, 4);
        player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
        player.getInventory().setItem(20, new ItemStack(Items.EMERALD, 10));
        player.getInventory().setItem(39, new ItemStack(Items.IRON_HELMET));
        player.giveExperienceLevels(5);
        Party.die(player);
        return party.respawn(player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everythingBackWhereItWas(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            // Its old slot is taken, so it goes elsewhere, but not where something else belongs.
            for (int i = 0; i < 20; i++) {
                player.getInventory().setItem(i, new ItemStack(Items.STICK));
            }
            GraveRecord grave = party.grave(player);
            party.use(player, grave);
            helper.assertTrue(
                    player.getInventory().getItem(20).is(Items.EMERALD)
                            && player.getInventory().getItem(39).is(Items.IRON_HELMET),
                    "Not in the old slots");
            helper.assertTrue(
                    player.getInventory().getItem(21).is(Items.DIAMOND), "Not in a free slot");
            party.is(player.totalExperience, 35, "Experience");
            party.is(party.graves(player).size(), 0, "Graves");
            helper.assertTrue(party.store().find(grave.id()) == null, "Something is left of it");
            helper.assertFalse(party.store().bodies().isShown(grave.id()), "It still stands");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatDoesntFitStays(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            for (int i = 0; i < 36; i++) {
                player.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
            }
            player.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 50));
            party.use(player, party.grave(player));
            GraveRecord grave = party.grave(player);
            party.is(Party.on(player, Items.DIAMOND), 64, "Diamonds on them");
            party.is(Party.in(grave, Items.DIAMOND), 26, "Diamonds in the grave");
            party.is(Party.in(grave, Items.EMERALD), 10, "Emeralds in the grave");
            party.is(player.totalExperience, 35, "Experience");
            party.use(player, grave);
            party.is(party.count(player, Items.DIAMOND), 90, "Diamonds after a second try");
            party.is(player.totalExperience, 35, "Experience after a second try");
            player.getInventory().clearContent();
            party.use(player, party.grave(player));
            party.is(Party.on(player, Items.DIAMOND), 26, "The rest of the diamonds");
            party.is(party.graves(player).size(), 0, "Graves");
        }
        helper.succeed();
    }

    /** The game's own way to add items destroys what doesn't fit in creative mode. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingIsDestroyedInCreative(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            player.setGameMode(GameType.CREATIVE);
            for (int i = 0; i < 36; i++) {
                player.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
            }
            party.use(player, party.grave(player));
            party.is(party.count(player, Items.DIAMOND), 40, "Diamonds");
            party.is(party.count(player, Items.EMERALD), 10, "Emeralds");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoClicksInOneTick(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            GraveRecord grave = party.grave(player);
            GraveKeeper.look(party.store(), party.level, grave.id());
            Entity place =
                    party.level
                            .getEntitiesOfClass(
                                    Bodies.Place.class, AABB.ofSize(grave.pos(), 3, 3, 3))
                            .getFirst();
            for (int i = 0; i < 2; i++) {
                player.interactOn(place, net.minecraft.world.InteractionHand.MAIN_HAND);
            }
            party.is(party.count(player, Items.DIAMOND), 40, "Diamonds");
            party.is(player.totalExperience, 35, "Experience");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyItsOwnerUnlessLootingIsAllowed(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            ServerPlayer other = party.join(5, 5);
            GraveRecord grave = party.grave(player);
            party.use(other, grave);
            party.is(Party.on(other, Items.DIAMOND), 0, "Diamonds of a stranger");
            Party.with(
                    new GravesConfig(true, 30, true, 1, MerchantRules.DEFAULT),
                    () -> {
                        // Both in one tick.
                        party.use(other, grave);
                        Graves.give(player, grave.id());
                    });
            party.is(Party.on(other, Items.DIAMOND), 40, "Diamonds of the looter");
            party.is(Party.on(player, Items.DIAMOND), 0, "Diamonds of the owner");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nobodyWhoIsHeldDeadOrWatching(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            GraveRecord grave = party.grave(player);
            player.addTag(HELD);
            party.use(player, grave);
            party.is(Party.on(player, Items.DIAMOND), 0, "Diamonds of somebody held");
            player.removeTag(HELD);
            player.setGameMode(GameType.SPECTATOR);
            party.use(player, grave);
            party.is(Party.on(player, Items.DIAMOND), 0, "Diamonds of a spectator");
            player.setGameMode(GameType.SURVIVAL);
            Party.die(player);
            Graves.give(player, grave.id());
            party.is(Party.on(player, Items.DIAMOND), 0, "Diamonds of the dead");
            party.is(Party.in(party.grave(player), Items.DIAMOND), 40, "Diamonds in the grave");
        }
        helper.succeed();
    }

    /** By a command or another mod. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whateverRemovesItFromTheWorldCostsNothing(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            GraveRecord grave = party.grave(player);
            GraveKeeper.look(party.store(), party.level, grave.id());
            AABB around = AABB.ofSize(grave.pos(), 3, 6, 3);
            List<Entity> shown =
                    party.level.getEntities(
                            (Entity) null, around, one -> !(one instanceof ServerPlayer));
            party.is(shown.size(), 2, "Entities that show it");
            helper.assertTrue(
                    shown.stream().noneMatch(Entity::shouldBeSaved), "Would be saved twice");
            shown.forEach(Entity::kill);
            helper.assertFalse(party.store().bodies().isShown(grave.id()), "Not removed");
            party.use(player, grave);
            party.is(party.count(player, Items.DIAMOND), 40, "Diamonds");
        }
        helper.succeed();
    }
}
