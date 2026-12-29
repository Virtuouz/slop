package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.impl.DealMessages.Deal;
import io.github.virtuouz.slop.graves.impl.DealMessages.Goods;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Buying graves back from Sorrow, as games with and without the mod do it. */
public final class DealGameTest implements FabricGameTest {
    private static final int PRICE = 24;

    private static Sorrow open(Party party) {
        Sorrow sorrow = Sorrow.come(party.level, party.at(4, 2, 4), 0, Deals::use);
        for (int i = 0; i < Sorrow.OPENS; i++) {
            sorrow.tick();
        }
        return sorrow;
    }

    /** Somebody with a saved grave of diamond gear, and these on them. */
    private static ServerPlayer customer(Party party, ItemStack... has) {
        ServerPlayer player = SaveGameTest.dead(party, SaveGameTest.of(SaveGameTest.DIAMOND));
        SaveGameTest.timeUp(party, player);
        // The compass of the grave, which would make way.
        player.getInventory().clearContent();
        for (int i = 0; i < has.length; i++) {
            player.getInventory().setItem(9 + i, has[i].copy());
        }
        Moves.save(player);
        party.chat(player);
        return player;
    }

    private static ItemStack emeralds(int count) {
        return new ItemStack(Items.EMERALD, count);
    }

    private static void fill(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).isEmpty()) {
                player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            }
        }
    }

    private static void says(ServerPlayer player, CustomPacketPayload message) {
        player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(message));
    }

    private static <T> T last(Party party, ServerPlayer player, Class<T> kind) {
        List<T> all = party.told(player).stream().filter(kind::isInstance).map(kind::cast).toList();
        party.helper.assertTrue(!all.isEmpty(), "No " + kind.getSimpleName() + " was sent");
        return all.getLast();
    }

    /** What to click in the chat, and what clicking it runs. */
    private static List<String> commands(List<Component> lines) {
        List<String> commands = new ArrayList<>();
        for (Component line : lines) {
            for (Component part : line.toFlatList()) {
                ClickEvent click = part.getStyle().getClickEvent();
                if (click != null && click.getAction() == ClickEvent.Action.RUN_COMMAND) {
                    String command = click.getValue().substring(1);
                    // One text can have several parts.
                    if (!commands.contains(command)) {
                        commands.add(command);
                    }
                }
            }
        }
        return commands;
    }

    private static int blocks(int emeralds) {
        return emeralds / 9;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void thePriceFollowsTheWorth(GameTestHelper helper) {
        MerchantRules rules = MerchantRules.DEFAULT;
        int[][] prices = {{100, 24}, {114, 31}, {141, 48}, {227, 124}, {900, 192}, {0, 1}};
        for (int[] price : prices) {
            int is = rules.priceOf(price[0] / 100.0);
            helper.assertTrue(is == price[1], price[0] + " % costs " + is);
        }
        helper.assertTrue(new MerchantRules(10, 10, 0, 2, 192).priceOf(5) == 0, "Not free");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void emeraldsAndBlocksPayExactly(GameTestHelper helper) {
        // Single emeralds, blocks, price, then what is left of both.
        int[][] cases = {
            {24, 0, 24, 0, 0},
            {30, 5, 24, 6, 5},
            {5, 5, 24, 8, 2},
            {0, 3, 24, 3, 0},
            {0, 4, 27, 0, 1},
            {64, 0, 1, 63, 0}
        };
        for (int[] one : cases) {
            List<ItemStack> slots = new ArrayList<>();
            slots.add(one[0] == 0 ? ItemStack.EMPTY : emeralds(one[0]));
            slots.add(one[1] == 0 ? ItemStack.EMPTY : new ItemStack(Items.EMERALD_BLOCK, one[1]));
            Purse.Plan plan = Purse.pay(slots, 2, one[2]);
            helper.assertTrue(plan.slots() != null, "Can't pay " + one[2]);
            int single = 0;
            int blocks = 0;
            for (ItemStack stack : plan.slots()) {
                single += stack.is(Items.EMERALD) ? stack.getCount() : 0;
                blocks += stack.is(Items.EMERALD_BLOCK) ? stack.getCount() : 0;
            }
            helper.assertTrue(
                    single == one[3] && blocks == one[4],
                    "Of " + one[0] + " and " + one[1] + " are left " + single + " and " + blocks);
        }
        ItemStack named = emeralds(64);
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("A"));
        helper.assertTrue(Purse.pay(List.of(named), 1, 1).poor(), "Took one that has a name");
        helper.assertTrue(Purse.pay(List.of(emeralds(23)), 1, 24).poor(), "23 are enough");
        Purse.Plan full = Purse.pay(List.of(new ItemStack(Items.EMERALD_BLOCK, 9)), 1, 24);
        helper.assertTrue(full.slots() == null && !full.poor(), "Change without room");
        helper.succeed();
    }

    /** Their messages are heard a tick later. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void gamesWithTheModBuyOnTheScreen(GameTestHelper helper) {
        Party party = new Party(helper);
        ServerPlayer first = party.watcher(4, 6);
        for (int i = 0; i < 5; i++) {
            first.getInventory().setItem(i, new ItemStack(SaveGameTest.DIAMOND[i]));
        }
        Party.die(first);
        ServerPlayer player = party.respawn(first);
        player.setPos(party.at(4, 2, 6));
        SaveGameTest.timeUp(party, player);
        player.getInventory().clearContent();
        player.getInventory().setItem(9, emeralds(PRICE + 6));
        Sorrow sorrow = open(party);
        party.told(player);
        player.interactOn(sorrow, InteractionHand.MAIN_HAND);
        Deal deal = last(party, player, Deal.class);
        party.is(deal.sorrow(), sorrow.getId(), "Its entity");
        party.is(deal.offers().size(), 1, "Offers");
        party.is(deal.offers().getFirst().price(), PRICE, "Price");
        UUID id = deal.offers().getFirst().grave();
        says(player, new DealMessages.Look(id));
        helper.startSequence()
                .thenExecuteAfter(
                        3,
                        () -> {
                            party.is(
                                    last(party, player, Goods.class).stacks().size(),
                                    5,
                                    "Stacks shown");
                            says(player, new DealMessages.Buy(id, PRICE - 1));
                        })
                .thenExecuteAfter(
                        3,
                        () -> {
                            helper.assertTrue(
                                    !last(party, player, Deal.class).says().getString().isEmpty(),
                                    "No reason");
                            party.is(
                                    Party.on(player, Items.EMERALD),
                                    PRICE + 6,
                                    "After a wrong price");
                            says(player, new DealMessages.Buy(id, PRICE));
                            // Pressed twice.
                            says(player, new DealMessages.Buy(id, PRICE));
                        })
                .thenExecuteAfter(
                        3,
                        () -> {
                            party.is(
                                    last(party, player, Deal.class).offers().size(),
                                    0,
                                    "Offers after it");
                            party.is(Party.on(player, Items.EMERALD), 6, "Emeralds left");
                            party.is(SaveGameTest.diamonds(player), 5, "Pieces");
                            says(player, new DealMessages.Done());
                        })
                .thenExecuteAfter(
                        3,
                        () -> {
                            helper.assertFalse(
                                    Deals.isCustomer(player), "It still kneels for them");
                            party.close();
                        })
                .thenSucceed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gamesWithoutTheModBuyInTheChat(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player =
                    customer(party, new ItemStack(Items.EMERALD_BLOCK, blocks(PRICE) + 1));
            Sorrow sorrow = open(party);
            player.interactOn(sorrow, InteractionHand.MAIN_HAND);
            List<String> commands = commands(party.chat(player));
            party.is(commands.size(), 1, "Things to click");
            party.level
                    .getServer()
                    .getCommands()
                    .performPrefixedCommand(player.createCommandSourceStack(), commands.getFirst());
            party.is(SaveGameTest.diamonds(player), 5, "Pieces");
            party.is(Party.on(player, Items.EMERALD_BLOCK), 0, "Blocks");
            party.is(Party.on(player, Items.EMERALD), 27 - PRICE, "Change");
            party.is(party.graves(player).size(), 0, "Graves left");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void tooLittleBuysNothing(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = customer(party, emeralds(PRICE - 1));
            open(party);
            Deals.buy(player, party.grave(player).id(), PRICE);
            party.is(Party.on(player, Items.EMERALD), PRICE - 1, "Emeralds");
            party.is(SaveGameTest.diamonds(player), 0, "Pieces");
            helper.assertFalse(party.grave(player).paid(), "Paid for");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatDoesntFitWaitsAndIsPaidFor(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            // More than the price, so that paying makes no room.
            ServerPlayer player = customer(party, emeralds(64));
            open(party);
            fill(player);
            UUID id = party.grave(player).id();
            Deals.buy(player, id, PRICE);
            party.is(Party.on(player, Items.EMERALD), 64, "Emeralds with no room at all");
            helper.assertFalse(party.grave(player).paid(), "Paid for nothing");

            player.getInventory().setItem(0, ItemStack.EMPTY);
            player.getInventory().setItem(1, ItemStack.EMPTY);
            Deals.buy(player, id, PRICE);
            party.is(Party.on(player, Items.EMERALD), 64 - PRICE, "Emeralds");
            party.is(SaveGameTest.diamonds(player), 2, "Pieces in two slots");
            party.is(party.items().size(), 0, "Things on the ground");
            helper.assertTrue(party.grave(player).paid(), "Not paid for");

            // Even after a restart, and for nothing.
            GraveStore.forget();
            Deals.forget();
            player.getInventory().clearContent();
            Deals.buy(player, id, 0);
            party.is(SaveGameTest.diamonds(player), 3, "The rest");
            party.is(party.graves(player).size(), 0, "Graves left");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void severalCustomersEachWithTheirOwn(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer one = customer(party, emeralds(64));
            ServerPlayer other = customer(party, emeralds(64));
            Sorrow sorrow = open(party);
            one.interactOn(sorrow, InteractionHand.MAIN_HAND);
            other.interactOn(sorrow, InteractionHand.MAIN_HAND);
            helper.assertTrue(Deals.isCustomer(one) && Deals.isCustomer(other), "Not both at once");
            UUID ofOne = party.grave(one).id();
            UUID ofOther = party.grave(other).id();
            helper.assertFalse(
                    commands(party.chat(one)).toString().contains(ofOther.toString()),
                    "They see another's grave");

            Deals.buy(one, ofOther, PRICE);
            party.is(Party.on(one, Items.EMERALD), 64, "Emeralds after another's grave");
            party.is(SaveGameTest.diamonds(one), 0, "Pieces of another");

            Deals.buy(one, ofOne, PRICE);
            helper.assertTrue(
                    !Deals.isCustomer(one) && Deals.isCustomer(other), "The other was cut off");
            Deals.buy(other, ofOther, PRICE);
            for (ServerPlayer player : List.of(one, other)) {
                party.is(SaveGameTest.diamonds(player), 5, "Pieces");
                party.is(Party.on(player, Items.EMERALD), 64 - PRICE, "Emeralds");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyWithSorrowThere(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = customer(party, emeralds(64));
            UUID id = party.grave(player).id();
            Runnable refused =
                    () -> {
                        Deals.buy(player, id, PRICE);
                        party.is(Party.on(player, Items.EMERALD), 64, "Emeralds");
                        party.is(SaveGameTest.diamonds(player), 0, "Pieces");
                    };
            refused.run();
            Sorrow sorrow = Sorrow.come(party.level, party.at(4, 2, 4), 0, Deals::use);
            refused.run();
            for (int i = 0; i < Sorrow.OPENS; i++) {
                sorrow.tick();
            }
            player.interactOn(sorrow, InteractionHand.MAIN_HAND);
            player.setPos(party.at(4, 2, 4 + Sorrow.NEAR + 1));
            refused.run();
            Deals.look(party.level.getServer());
            helper.assertFalse(Deals.isCustomer(player), "A customer from afar");
            player.setPos(party.at(4, 2, 6));
            sorrow.leave();
            refused.run();
        }
        helper.succeed();
    }

    /** Before and after each step, also with change. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aCrashInTheMiddle(GameTestHelper helper) {
        for (Step step :
                List.of(
                        Step.TAKE_WRITTEN,
                        Step.TAKE_ON_PLAYER,
                        Step.TAKE_PLAYER_SAVED,
                        Step.TAKE_DONE)) {
            try (Party party = new Party(helper)) {
                ServerPlayer buying = customer(party, new ItemStack(Items.EMERALD_BLOCK, 3));
                open(party);
                UUID id = party.grave(buying).id();
                ServerPlayer player = party.crash(step, buying, () -> Deals.buy(buying, id, PRICE));
                boolean sold = step == Step.TAKE_PLAYER_SAVED || step == Step.TAKE_DONE;
                party.is(emeraldsOn(player), sold ? 27 - PRICE : 27, "Emeralds after " + step);
                party.is(SaveGameTest.diamonds(player), sold ? 5 : 0, "Pieces after " + step);
                party.is(party.graves(player).size(), sold ? 0 : 1, "Graves after " + step);
                if (!sold) {
                    GraveRecord grave = party.grave(player);
                    helper.assertTrue(
                            grave.state() == State.SAVED && !grave.paid(), "Changed: " + step);
                }
            }
        }
        helper.succeed();
    }

    private static int emeraldsOn(ServerPlayer player) {
        Item block = Items.EMERALD_BLOCK;
        return Party.on(player, Items.EMERALD) + 9 * Party.on(player, block);
    }
}
