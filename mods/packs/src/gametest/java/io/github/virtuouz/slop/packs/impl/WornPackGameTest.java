package io.github.virtuouz.slop.packs.impl;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;

/** The place on the back: on and off, death, and how it looks. */
public final class WornPackGameTest implements FabricGameTest {
    // Its own batch, as the rule counts for the whole world.
    private static final String KEEPING = "slopPacksKeepInventory";

    private static ItemStack apples() {
        return new ItemStack(Items.APPLE, 40);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onAndOff(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            player.getInventory().selected = 2;
            player.getInventory().setItem(2, Party.pack(PackKind.LEATHER, apples()));
            player.setShiftKeyDown(true);
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
            party.same(WornPacks.kind(player).orElseThrow(), PackKind.LEATHER, "Worn");
            helper.assertTrue(player.getMainHandItem().isEmpty(), "Still in the hand");
            helper.assertTrue(
                    player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA), "No elytra");

            // Another one takes its place, and the first is back in the hand.
            player.getInventory().setItem(2, Party.pack(PackKind.IRON));
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
            party.same(WornPacks.kind(player).orElseThrow(), PackKind.IRON, "Worn");
            party.same(Party.count(Items.APPLE, player.getMainHandItem()), 40, "In the hand");
            player.setShiftKeyDown(false);

            // With the button in the window, while something hangs on the cursor.
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
            Party.click(player, 0, 1, ClickType.PICKUP);
            helper.assertTrue(
                    player.containerMenu.clickMenuButton(player, PackMenu.WEAR), "No button");
            party.same(WornPacks.kind(player).orElseThrow(), PackKind.LEATHER, "Worn");
            PackMenu.openWorn(player);
            player.containerMenu.clickMenuButton(player, PackMenu.WEAR);
            helper.assertTrue(WornPacks.worn(player).isEmpty(), "Still worn");
            party.same(party.count(Items.APPLE, player), 40, "Apples");
            party.same(party.count(PackItems.item(PackKind.LEATHER), player), 1, "Satchels");
            party.same(party.count(PackItems.item(PackKind.IRON), player), 1, "Bundles");
        }
        helper.succeed();
    }

    /**
     * It drops together with the inventory, inside of the same call. Slop Graves catches there what
     * goes into a grave.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void death(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            WornPacks.wear(player, Party.pack(PackKind.NETHERITE, apples()));
            player.getInventory().setItem(5, new ItemStack(Items.STICK));
            PackMenu.openWorn(player);
            Party.click(player, 0, 1, ClickType.PICKUP);
            player.kill();
            helper.assertTrue(WornPacks.worn(player).isEmpty(), "Still worn");
            party.same(
                    party.dropped().stream()
                            .filter(item -> item.getItem().getItem() instanceof PackItem)
                            .mapToInt(item -> Party.count(Items.APPLE, item.getItem()))
                            .sum(),
                    20,
                    "In the dropped pack");
            // The window of a dead player gives nothing more.
            Party.click(player, 0, 0, ClickType.QUICK_MOVE);
            ServerPlayer risen = party.rise(player);
            helper.assertTrue(WornPacks.worn(risen).isEmpty(), "Worn again");
            party.same(party.count(Items.APPLE, risen), 40, "Apples");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = KEEPING)
    public void keepInventory(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        rule.set(true, server);
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            WornPacks.wear(player, Party.pack(PackKind.NETHERITE, apples()));
            WornPacks.choose(player, PackLook.SMALL);
            player.kill();
            // Leaving dead and coming back changes nothing either.
            player = party.rise(party.again(player));
            party.same(Party.count(Items.APPLE, WornPacks.worn(player)), 40, "Worn");
            party.same(WornPacks.look(player), PackLook.SMALL, "Look");
            helper.assertTrue(party.dropped().isEmpty(), "Something dropped");
        } finally {
            rule.set(false, server);
        }
        helper.succeed();
    }

    /** The way back from the End makes a new body without a death. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void backFromTheEnd(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            WornPacks.wear(player, Party.pack(PackKind.IRON, apples()));
            var list = helper.getLevel().getServer().getPlayerList();
            ServerPlayer back =
                    list.respawn(
                            player,
                            true,
                            net.minecraft.world.entity.Entity.RemovalReason.CHANGED_DIMENSION);
            party.same(Party.count(Items.APPLE, WornPacks.worn(back)), 40, "Worn");
            list.remove(back);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void looks(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            party.same(WornPacks.look(player), PackLook.FULL, "Look at first");
            WornPacks.wear(player, Party.pack(PackKind.DIAMOND));
            for (PackLook look : PackLook.values()) {
                WornPacks.choose(player, look);
                // Who comes into view later is told this. Others needn't know of a hidden pack.
                Messages.Worn told = Messages.Worn.of(player, true);
                party.same(told.look(), look, "Look");
                party.same(told.kind().isEmpty(), look == PackLook.HIDDEN, "Hidden from others");
                party.same(Messages.Worn.of(player, false).kind().isPresent(), true, "Own game");
                // Looks only: the slots stay.
                PackMenu.openWorn(player);
                party.same(player.containerMenu.slots.size(), 45 + 36, "Slots");
                player = party.again(player);
                party.same(WornPacks.look(player), look, "Look after a restart");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void notForSpectatorsOrTheDead(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            WornPacks.wear(player, Party.pack(PackKind.IRON, apples()));
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            PackMenu.openWorn(player);
            helper.assertTrue(player.containerMenu == player.inventoryMenu, "Spectator");
            WornPacks.takeOff(player);
            party.same(Party.count(Items.APPLE, WornPacks.worn(player)), 40, "Worn");
        }
        helper.succeed();
    }

    /** Whoever lies on the ground can't open it, and an open one closes. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void notWhileDown(GameTestHelper helper) {
        AtomicBoolean down = new AtomicBoolean();
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            var id = player.getUUID();
            io.github.virtuouz.slop.core.api.combat.Downed.when(
                    one -> down.get() && one.getUUID().equals(id));
            WornPacks.wear(player, Party.pack(PackKind.IRON, apples()));
            PackMenu.openWorn(player);
            down.set(true);
            Party.click(player, 0, 0, ClickType.QUICK_MOVE);
            party.same(Party.count(Items.APPLE, WornPacks.worn(player)), 40, "Worn");
            player.tick();
            helper.assertTrue(player.containerMenu == player.inventoryMenu, "Still open");
            PackMenu.openWorn(player);
            helper.assertTrue(player.containerMenu == player.inventoryMenu, "Opened");
        } finally {
            down.set(false);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void settings(GameTestHelper helper) {
        helper.assertTrue(
                PacksConfig.DEFAULT.rows().all().equals(List.of(1, 2, 3, 4, 5, 6)), "Rows");
        helper.succeed();
    }
}
