package io.github.virtuouz.slop.packs.impl;

import java.nio.file.Path;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;

/** Whatever happens while a pack is open, nothing is lost and nothing is there twice. */
public final class OpenPackGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void quickMoveCannotRefillLostRows(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            ItemStack pack = Party.pack(PackKind.LEATHER);
            var items = net.minecraft.core.NonNullList.withSize(10, ItemStack.EMPTY);
            items.set(9, apples());
            pack.set(PackItems.CONTENTS, PackContents.of(items, java.util.Map.of()));
            WornPacks.wear(player, pack);
            player.getInventory().setItem(9, new ItemStack(Items.APPLE, 10));
            PackMenu.openWorn(player);
            Party.click(player, Party.slot(player, 9), 0, ClickType.QUICK_MOVE);
            party.same(PackContents.of(pack).copyOf(9).getCount(), 40, "In the lost row");
            party.same(PackContents.of(pack).copyOf(0).getCount(), 10, "In the open row");
        }
        helper.succeed();
    }

    private static ItemStack apples() {
        return new ItemStack(Items.APPLE, 40);
    }

    /** A player who holds an open pack with 40 apples in its first slot. */
    private static ServerPlayer holding(Party party, PackKind kind) {
        ServerPlayer player = party.join();
        player.getInventory().setItem(0, Party.pack(kind, apples()));
        player.getInventory().selected = 0;
        player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        party.helper.assertTrue(player.containerMenu instanceof PackMenu, "Didn't open");
        return player;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void rows(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            for (PackKind kind : PackKind.ALL) {
                ServerPlayer player = holding(party, kind);
                party.same(
                        player.containerMenu.slots.size(),
                        (kind.ordinal() + 1) * 9 + 36,
                        "Slots of " + kind);
                // The last slot as well.
                int last = kind.ordinal() * 9 + 8;
                Party.click(player, 0, 0, ClickType.PICKUP);
                Party.click(player, last, 0, ClickType.PICKUP);
                party.same(
                        PackContents.of(player.getMainHandItem()).copyOf(last).getCount(),
                        40,
                        "In the last slot");
                // Closing changes nothing, as all is written already.
                player.closeContainer();
                party.same(party.count(Items.APPLE, player), 40, "Apples");
                party.leave(player);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theOpenPackStays(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = holding(party, PackKind.IRON);
            player.getInventory().setItem(9, new ItemStack(Items.STICK));
            ItemStack pack = player.getMainHandItem();
            int own = Party.slot(player, 0);
            for (ClickType type : ClickType.values()) {
                for (int button : new int[] {0, 1, 8, 40}) {
                    Party.click(player, own, button, type);
                }
            }
            // The number key of its slot, over any other one.
            for (int slot = 0; slot < player.containerMenu.slots.size(); slot++) {
                Party.click(player, slot, 0, ClickType.SWAP);
            }
            helper.assertTrue(player.getMainHandItem() == pack, "The pack was moved");
            helper.assertTrue(player.containerMenu instanceof PackMenu, "Closed");
            party.same(party.count(Items.APPLE, player), 40, "Apples");
            party.same(party.count(PackItems.item(PackKind.IRON), player), 1, "Packs");
        }
        helper.succeed();
    }

    /** The end of the issue: two players and one dropped pack. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void droppedWhileOpen(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer first = holding(party, PackKind.IRON);
            ServerPlayer second = party.join();
            // Half of the apples hang on the cursor. No honest game drops now, but it could be
            // asked.
            Party.click(first, 0, 1, ClickType.PICKUP);
            Party.drop(first);
            party.same(party.dropped().size(), 1, "Dropped packs");

            var item = party.dropped().getFirst();
            item.setNoPickUpDelay();
            item.playerTouch(second);
            // The game asks this before the first one, who is just as near, touches it as well.
            helper.assertTrue(item.isRemoved(), "There for two");
            helper.assertTrue(party.dropped().isEmpty(), "Not picked up");
            ItemStack pack = second.getInventory().getItem(0);
            party.same(Party.count(Items.APPLE, pack), 20, "In the pack");

            // The first one's window is still there. It takes and gives nothing.
            for (int slot = 0; slot < 27; slot++) {
                Party.click(first, slot, 0, ClickType.QUICK_MOVE);
                Party.click(first, slot, 0, ClickType.PICKUP);
                Party.click(first, slot, 1, ClickType.THROW);
            }
            second.getInventory().selected = 0;
            pack.use(second.level(), second, InteractionHand.MAIN_HAND);
            Party.click(second, 0, 0, ClickType.QUICK_MOVE);
            party.same(Party.count(Items.APPLE, pack), 0, "Left in the pack");
            first.closeContainer();
            party.same(party.count(Items.APPLE, first), 20, "With the first");
            party.same(party.count(Items.APPLE, second), 20, "With the second");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void closesOnceThePackIsElsewhere(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = holding(party, PackKind.IRON);
            player.connection.handlePlayerAction(
                    new ServerboundPlayerActionPacket(
                            ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,
                            net.minecraft.core.BlockPos.ZERO,
                            net.minecraft.core.Direction.DOWN));
            Party.click(player, 0, 0, ClickType.QUICK_MOVE);
            party.same(Party.count(Items.APPLE, player.getOffhandItem()), 40, "In the pack");
            player.tick();
            helper.assertTrue(player.containerMenu == player.inventoryMenu, "Still open");

            // In the other hand it opens as well, and its key doesn't take it either.
            player.getOffhandItem().use(player.level(), player, InteractionHand.OFF_HAND);
            helper.assertTrue(player.containerMenu instanceof PackMenu, "Didn't open");
            Party.click(player, 0, Inventory.SLOT_OFFHAND, ClickType.SWAP);
            party.same(Party.count(Items.APPLE, player.getOffhandItem()), 40, "In the pack");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoWindows(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            WornPacks.wear(player, Party.pack(PackKind.COPPER, apples()));
            PackMenu.openWorn(player);
            var first = player.containerMenu;
            Party.click(player, 0, 0, ClickType.PICKUP);
            PackMenu.openWorn(player);
            helper.assertTrue(player.containerMenu != first, "The same window");
            // What hung on the cursor went back, and the new window knows.
            party.same(party.count(Items.APPLE, player), 40, "Apples");
            Party.click(player, 0, 0, ClickType.QUICK_MOVE);
            party.same(party.count(Items.APPLE, player), 40, "Apples");
            // Another pack from the hand, while the worn one is open.
            player.getInventory().setItem(3, Party.pack(PackKind.LEATHER, apples()));
            player.getInventory().selected = 3;
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
            Party.click(player, 0, 0, ClickType.QUICK_MOVE);
            party.same(party.count(Items.APPLE, player), 80, "Apples in both");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingWhileOpen(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            WornPacks.wear(player, Party.pack(PackKind.STEEL, apples()));
            PackMenu.openWorn(player);
            Party.click(player, 0, 1, ClickType.PICKUP);
            Party.click(player, 30, 0, ClickType.PICKUP);
            Party.click(player, 0, 1, ClickType.PICKUP);
            // 20 in slot 30, 10 in slot 0, 10 on the cursor, which the game drops.
            player = party.again(player);
            PackContents contents = PackContents.of(WornPacks.worn(player));
            party.same(contents.copyOf(30).getCount(), 20, "In slot 30");
            party.same(contents.copyOf(0).getCount(), 10, "In slot 0");
            party.same(party.count(Items.APPLE, player), 40, "Apples");
        }
        helper.succeed();
    }

    /** A killed server goes on from the last save, whatever was open then. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void savedWhileOpen(GameTestHelper helper) throws Exception {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            WornPacks.wear(player, Party.pack(PackKind.COPPER, apples()));
            PackMenu.openWorn(player);
            Party.click(player, 0, 0, ClickType.QUICK_MOVE);
            player.getInventory().setItem(20, new ItemStack(Items.STICK, 7));
            Party.click(player, Party.slot(player, 20), 0, ClickType.QUICK_MOVE);
            var server = helper.getLevel().getServer();
            server.getPlayerList().saveAll();
            Path file =
                    server.getWorldPath(LevelResource.PLAYER_DATA_DIR)
                            .resolve(player.getStringUUID() + ".dat");
            var saved = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            ServerPlayer loaded =
                    new ServerPlayer(
                            server,
                            helper.getLevel(),
                            player.getGameProfile(),
                            player.clientInformation());
            loaded.load(saved);
            party.same(party.count(Items.APPLE, loaded), 40, "Apples in the file");
            party.same(party.count(Items.STICK, loaded), 7, "Sticks in the file");
            party.same(Party.count(Items.STICK, WornPacks.worn(loaded)), 7, "In the pack");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fullInventory(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            for (GameType mode : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE}) {
                ServerPlayer player = party.join();
                player.setGameMode(mode);
                for (int i = 0; i < 36; i++) {
                    player.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
                }
                WornPacks.wear(player, Party.pack(PackKind.LEATHER, apples()));
                PackMenu.openWorn(player);
                Party.click(player, 0, 0, ClickType.QUICK_MOVE);
                party.same(party.count(Items.APPLE, player), 40, "Apples in " + mode);
                // Neither does the pack come off then.
                player.containerMenu.clickMenuButton(player, PackMenu.WEAR);
                party.same(Party.count(Items.APPLE, WornPacks.worn(player)), 40, "Worn");
                party.same(party.count(Items.STICK, player), 36 * 64, "Sticks");
                party.leave(player);
            }
        }
        helper.succeed();
    }

    /** A creative player's game sets slots itself, also that of the open pack. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void creative(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = holding(party, PackKind.IRON);
            player.setGameMode(GameType.CREATIVE);
            player.connection.handleSetCreativeModeSlot(
                    new ServerboundSetCreativeModeSlotPacket(36, new ItemStack(Items.STONE)));
            Party.click(player, 0, 0, ClickType.QUICK_MOVE);
            party.same(party.count(Items.APPLE, player), 0, "Apples of a pack that is gone");
        }
        helper.succeed();
    }

    /** An item of a mod that is missing stays, and so does everything around it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void unknownItems(GameTestHelper helper) throws Exception {
        var ops =
                helper.getLevel()
                        .registryAccess()
                        .createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var saved =
                net.minecraft.nbt.TagParser.parseTag(
                        "{id:\"slop_packs:iron_pack\",count:1,components:{\"slop_packs:contents\":["
                                + "{slot:0,item:{id:\"minecraft:apple\",count:40}},"
                                + "{slot:4,item:{id:\"gone:thing\",count:3}}]}}");
        ItemStack pack = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            WornPacks.wear(player, pack);
            player.getInventory().setItem(9, new ItemStack(Items.STICK));
            PackMenu.openWorn(player);
            Party.click(player, 0, 0, ClickType.QUICK_MOVE);
            Party.click(player, Party.slot(player, 9), 0, ClickType.PICKUP);
            Party.click(player, 4, 0, ClickType.PICKUP);
            party.same(player.containerMenu.getCarried().getCount(), 1, "Refused sticks");
            Party.click(player, 5, 0, ClickType.PICKUP);
            player = party.again(player);
            helper.assertTrue(
                    ItemStack.CODEC
                            .encodeStart(ops, WornPacks.worn(player))
                            .getOrThrow()
                            .toString()
                            .contains("gone:thing"),
                    "The unknown item is lost");
            party.same(Party.count(Items.STICK, WornPacks.worn(player)), 1, "Sticks");
            party.same(party.count(Items.APPLE, player), 40, "Apples");
        }
        helper.succeed();
    }

    /** After an operator made packs smaller, what is in the lost rows can still be taken out. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void smallerThanItWas(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            ItemStack pack = new ItemStack(PackItems.item(PackKind.LEATHER));
            var items = net.minecraft.core.NonNullList.withSize(21, ItemStack.EMPTY);
            items.set(20, apples());
            pack.set(PackItems.CONTENTS, PackContents.of(items, java.util.Map.of()));
            WornPacks.wear(player, pack);
            player.getInventory().setItem(9, new ItemStack(Items.STICK));
            PackMenu.openWorn(player);
            party.same(player.containerMenu.slots.size(), 27 + 36, "Slots");
            Party.click(player, Party.slot(player, 9), 0, ClickType.PICKUP);
            Party.click(player, 15, 0, ClickType.PICKUP);
            party.same(player.containerMenu.getCarried().getCount(), 1, "Refused sticks");
            Party.click(player, 3, 0, ClickType.PICKUP);
            Party.click(player, 20, 0, ClickType.QUICK_MOVE);
            party.same(party.count(Items.APPLE, player), 40, "Apples");
            helper.assertTrue(
                    PackContents.of(WornPacks.worn(player)).copyOf(20).isEmpty(), "Not taken");
        }
        helper.succeed();
    }
}
