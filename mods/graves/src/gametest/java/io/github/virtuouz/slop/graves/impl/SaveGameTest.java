package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.graves.api.Graves.Given;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Which graves are saved when their time is up, and how one is bought back. */
public final class SaveGameTest implements FabricGameTest {
    private static final Item[] IRON = {
        Items.IRON_SWORD,
        Items.IRON_HELMET,
        Items.IRON_CHESTPLATE,
        Items.IRON_LEGGINGS,
        Items.IRON_BOOTS
    };
    static final Item[] DIAMOND = {
        Items.DIAMOND_SWORD,
        Items.DIAMOND_HELMET,
        Items.DIAMOND_CHESTPLATE,
        Items.DIAMOND_LEGGINGS,
        Items.DIAMOND_BOOTS
    };

    static ItemStack[] of(Item... items) {
        ItemStack[] stacks = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) {
            stacks[i] = new ItemStack(items[i]);
        }
        return stacks;
    }

    /** Back at once, with a grave that holds these. */
    static ServerPlayer dead(Party party, ItemStack... items) {
        ServerPlayer player = party.join(4, 4);
        for (int i = 0; i < items.length; i++) {
            player.getInventory().setItem(i, items[i].copy());
        }
        Party.die(player);
        ServerPlayer fresh = party.respawn(player);
        fresh.setPos(party.at(4, 2, 4));
        return fresh;
    }

    /** The grave's time runs out now. */
    static GraveRecord timeUp(Party party, ServerPlayer player) {
        GraveRecord grave = party.grave(player);
        party.store().clocks().set(grave.id(), 1);
        GraveKeeper.run(party.store(), grave);
        return party.store().find(grave.id());
    }

    private static void ends(
            GameTestHelper helper, Party party, State state, String what, ItemStack... items) {
        ServerPlayer player = dead(party, items);
        State is = timeUp(party, player).state();
        helper.assertTrue(is == state, what + ": " + is);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fromCraftedDiamondOnItIsSaved(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ends(helper, party, State.SAVED, "Diamond", of(DIAMOND));
            ends(helper, party, State.DUE, "Iron", of(IRON));
            ends(
                    helper,
                    party,
                    State.DUE,
                    "Diamond without boots",
                    of(DIAMOND[0], DIAMOND[1], DIAMOND[2], DIAMOND[3]));
            ends(
                    helper,
                    party,
                    State.DUE,
                    "Only armor",
                    of(DIAMOND[1], DIAMOND[2], DIAMOND[3], DIAMOND[4]));
            ItemStack[] enchanted = of(IRON);
            var all = party.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            enchanted[0].enchant(all.getOrThrow(Enchantments.SHARPNESS), 5);
            for (int i = 1; i < 5; i++) {
                enchanted[i].enchant(all.getOrThrow(Enchantments.PROTECTION), 4);
            }
            ends(helper, party, State.DUE, "Enchanted iron", enchanted);
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(
                    DataComponents.CONTAINER,
                    ItemContainerContents.fromItems(List.of(of(DIAMOND))));
            ends(helper, party, State.SAVED, "Diamond in a box", box);
            ends(helper, party, State.DUE, "Diamonds", new ItemStack(Items.DIAMOND, 64));
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatIsInItThenCounts(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party, of(DIAMOND));
            // All slots full but four: the sword is the first to find none of its own.
            for (int i = 1; i < player.getInventory().getContainerSize(); i++) {
                player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            }
            player.getInventory().setItem(0, ItemStack.EMPTY);
            Graves.give(player, party.grave(player).id());
            party.is(party.grave(player).kept().size(), 4, "Left in the grave");
            State is = timeUp(party, player).state();
            helper.assertTrue(is == State.DUE, "Half a set: " + is);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherJudgeFromADataPack(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ends(
                    helper,
                    party,
                    State.SAVED,
                    "Four pearls",
                    new ItemStack(Items.HEART_OF_THE_SEA, 4));
            ends(helper, party, State.DUE, "Three", new ItemStack(Items.HEART_OF_THE_SEA, 3));
            ends(
                    helper,
                    party,
                    State.SAVED,
                    "A tag",
                    new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE, 8));
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "graves_save_mark")
    public void theMarkIsASetting(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            Party.with(
                    new GravesConfig(true, 30, false, 0.8, MerchantRules.DEFAULT),
                    () -> ends(helper, party, State.SAVED, "Iron at 0.8", of(IRON)));
            Party.with(
                    new GravesConfig(true, 30, false, 1.2, MerchantRules.DEFAULT),
                    () -> ends(helper, party, State.DUE, "Diamond at 1.2", of(DIAMOND)));
        }
        helper.succeed();
    }

    /** The Nether of the test server has no players and nothing loaded far out. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void farAwayItIsSavedOnTimeAndComesBackAsItWas(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ItemStack[] items = of(DIAMOND);
            items[0].setDamageValue(17);
            ServerPlayer player = dead(party, items);
            ServerLevel nether = party.level.getServer().getLevel(Level.NETHER);
            GraveRecord grave = party.grave(player);
            party.store()
                    .put(
                            new GraveRecord(
                                    grave.id(),
                                    grave.owner(),
                                    grave.ownerName(),
                                    grave.born(),
                                    Level.NETHER,
                                    new Vec3(60_000.5, 70, 60_000.5),
                                    grave.cause(),
                                    grave.diedAt(),
                                    grave.whole(),
                                    grave.state(),
                                    grave.kept(),
                                    grave.xp(),
                                    grave.handovers(),
                                    0,
                                    false,
                                    false));
            GraveRecord saved = timeUp(party, player);
            helper.assertTrue(saved.state() == State.SAVED, "It is " + saved.state());
            helper.assertFalse(saved.untold(), "Not told, though they are here");
            helper.assertFalse(nether.hasChunk(3750, 3750), "It loaded the area");
            GraveStore.forget();
            Grave back = Graves.saved(party.level.getServer(), player.getUUID()).getFirst();
            helper.assertTrue(back.worth() >= 1, "Worth " + back.worth());
            party.is(back.items().size(), 5, "Stacks after a restart");
            helper.assertTrue(
                    back.items().stream().anyMatch(one -> one.getDamageValue() == 17),
                    "Not as it was");
            party.is(party.items().size(), 0, "Items in the world");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theOwnerWhoIsAwayHearsOnTheirNextVisit(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party, of(DIAMOND));
            GraveRecord grave = party.grave(player);
            var profile = player.getGameProfile();
            party.leave(player);
            Popping.timeUp(party.store(), grave);
            helper.assertTrue(party.store().find(grave.id()).untold(), "Forgotten already");
            party.join(profile);
            helper.assertFalse(party.store().find(grave.id()).untold(), "Never told");
        }
        helper.succeed();
    }

    /** Eight emeralds, from the slot they are in. */
    private static Runnable price(ServerPlayer player) {
        return () -> player.getInventory().getItem(9).shrink(8);
    }

    private static ServerPlayer saved(Party party) {
        ServerPlayer player = dead(party, of(DIAMOND));
        timeUp(party, player);
        player.getInventory().setItem(9, new ItemStack(Items.EMERALD, 8));
        Moves.save(player);
        return player;
    }

    static int diamonds(ServerPlayer player) {
        int count = 0;
        for (Item item : DIAMOND) {
            count += Party.on(player, item);
        }
        return count;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itIsBoughtBackByItsOwnerOnly(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = saved(party);
            ServerPlayer other = party.join(2, 2);
            UUID id = party.grave(player).id();
            Given given = Graves.redeem(other, id, () -> helper.fail("They paid"));
            helper.assertTrue(given == Given.NOT_POSSIBLE, "Sold to another: " + given);
            given =
                    Graves.redeem(
                            player,
                            id,
                            () -> {
                                price(player).run();
                                throw new IllegalStateException("A mistake, for a test");
                            });
            helper.assertTrue(given == Given.NOT_POSSIBLE, "Given " + given);
            party.is(Party.on(player, Items.EMERALD), 8, "Emeralds after a failed payment");

            // The emeralds' slot is one that a piece from the grave can then have.
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (i != 9) {
                    player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
                }
            }
            given = Graves.redeem(player, id, price(player));
            helper.assertTrue(given == Given.PART, "Given " + given);
            party.is(Party.on(player, Items.EMERALD), 0, "Emeralds after paying");
            party.is(diamonds(player), 1, "Pieces in the only free slot");
            helper.assertTrue(
                    Graves.get(party.level.getServer(), id).orElseThrow().paid(), "Unpaid");

            given = Graves.redeem(player, id, () -> helper.fail("Paid twice"));
            helper.assertTrue(given == Given.NOTHING, "With no room: " + given);
            player.getInventory().clearContent();
            given = Graves.redeem(player, id, () -> helper.fail("Paid twice"));
            helper.assertTrue(given == Given.ALL, "The rest: " + given);
            party.is(diamonds(player), 4, "The other pieces");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withNoRoomNothingIsPaid(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = saved(party);
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            }
            player.getInventory().setItem(9, new ItemStack(Items.EMERALD, 64));
            UUID id = party.grave(player).id();
            Given given = Graves.redeem(player, id, price(player));
            helper.assertTrue(given == Given.NOTHING, "Given " + given);
            party.is(Party.on(player, Items.EMERALD), 64, "Emeralds");
            helper.assertFalse(party.grave(player).paid(), "Paid");
        }
        helper.succeed();
    }

    /** Before and after each step: the payment and the items never both, never neither. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aCrashWhileBuyingBack(GameTestHelper helper) {
        for (Step step :
                List.of(
                        Step.TAKE_WRITTEN,
                        Step.TAKE_ON_PLAYER,
                        Step.TAKE_PLAYER_SAVED,
                        Step.TAKE_DONE)) {
            try (Party party = new Party(helper)) {
                ServerPlayer player = saved(party);
                UUID id = party.grave(player).id();
                ServerPlayer buying = player;
                player = party.crash(step, player, () -> Graves.redeem(buying, id, price(buying)));
                boolean sold = step == Step.TAKE_PLAYER_SAVED || step == Step.TAKE_DONE;
                party.is(Party.on(player, Items.EMERALD), sold ? 0 : 8, "Emeralds after " + step);
                party.is(diamonds(player), sold ? 5 : 0, "Pieces after " + step);
                party.is(party.graves(player).size(), sold ? 0 : 1, "Graves after " + step);
                if (!sold) {
                    GraveRecord grave = party.grave(player);
                    helper.assertTrue(
                            grave.state() == State.SAVED && !grave.paid(),
                            "Not as before: " + step);
                    party.is(grave.kept().size(), 5, "Stacks after " + step);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCrashAsItIsSaved(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party, of(DIAMOND));
            Moves.save(player);
            ServerPlayer playing = player;
            player = party.crash(Step.SAVE_WRITTEN, player, () -> timeUp(party, playing));
            GraveRecord grave = party.grave(player);
            helper.assertTrue(grave.state() == State.SAVED, "It is " + grave.state());
            helper.assertFalse(grave.untold(), "Not told on joining again");
            party.is(grave.kept().size(), 5, "Stacks");
            party.is(diamonds(player), 0, "On the player too");
        }
        helper.succeed();
    }
}
