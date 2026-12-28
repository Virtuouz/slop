package io.github.virtuouz.slop.packs.impl;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/** Space can't be nested. */
public final class NestingGameTest implements FabricGameTest {
    /** Every way a hand can put something into an open pack. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void intoPacks(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            for (ItemStack box :
                    List.of(
                            Party.pack(PackKind.LEATHER),
                            new ItemStack(Items.SHULKER_BOX),
                            new ItemStack(Items.RED_SHULKER_BOX))) {
                ServerPlayer player = party.join();
                WornPacks.wear(player, Party.pack(PackKind.IRON));
                player.getInventory().setItem(1, box.copy());
                PackMenu.openWorn(player);
                int from = Party.slot(player, 1);
                Party.click(player, from, 0, ClickType.QUICK_MOVE);
                Party.click(player, 0, 1, ClickType.SWAP);
                Party.click(player, from, 0, ClickType.PICKUP);
                Party.click(player, 0, 0, ClickType.PICKUP);
                Party.click(player, 0, 1, ClickType.PICKUP);
                // Drawn over two slots.
                Party.click(player, -999, 0, ClickType.QUICK_CRAFT);
                Party.click(player, 1, 1, ClickType.QUICK_CRAFT);
                Party.click(player, 2, 1, ClickType.QUICK_CRAFT);
                Party.click(player, -999, 2, ClickType.QUICK_CRAFT);
                helper.assertTrue(
                        PackContents.of(WornPacks.worn(player)).isEmpty(), box + " is in the pack");
                party.same(party.count(box.getItem(), player), 1, "Count of " + box);
                party.leave(player);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bundles(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            BundleContents.Mutable bundle = new BundleContents.Mutable(BundleContents.EMPTY);
            party.same(bundle.tryInsert(Party.pack(PackKind.LEATHER)), 0, "Packs in a bundle");

            // A bundle with something in it may go into a pack, as into a shulker box.
            ServerPlayer player = party.join();
            WornPacks.wear(player, Party.pack(PackKind.IRON));
            bundle.tryInsert(new ItemStack(Items.APPLE, 9));
            ItemStack filled = new ItemStack(Items.BUNDLE);
            filled.set(DataComponents.BUNDLE_CONTENTS, bundle.toImmutable());
            player.getInventory().setItem(1, filled);
            PackMenu.openWorn(player);
            Party.click(player, Party.slot(player, 1), 0, ClickType.QUICK_MOVE);
            party.same(Party.count(Items.BUNDLE, WornPacks.worn(player)), 1, "Bundles");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shulkerBoxes(GameTestHelper helper) {
        BlockPos box = new BlockPos(2, 2, 2);
        helper.setBlock(box, Blocks.SHULKER_BOX);
        ShulkerBoxBlockEntity shulker = helper.getBlockEntity(box);
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            player.getInventory().setItem(1, Party.pack(PackKind.IRON));
            player.openMenu(shulker);
            Party.click(player, Party.slot(player, 1), 0, ClickType.QUICK_MOVE);
            Party.click(player, 0, 1, ClickType.SWAP);
            helper.assertTrue(shulker.isEmpty(), "By hand");
        }
        helper.succeed();
    }

    /** A pack goes through hoppers with all that is in it, but not into a shulker box. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void hoppers(GameTestHelper helper) {
        BlockPos top = new BlockPos(2, 4, 2);
        BlockPos box = new BlockPos(3, 3, 2);
        helper.setBlock(top, Blocks.HOPPER);
        helper.setBlock(
                top.below(),
                Blocks.HOPPER
                        .defaultBlockState()
                        .setValue(HopperBlock.FACING, net.minecraft.core.Direction.EAST));
        helper.setBlock(box, Blocks.SHULKER_BOX);
        HopperBlockEntity first = helper.getBlockEntity(top);
        first.setItem(0, Party.pack(PackKind.IRON, new ItemStack(Items.APPLE, 40)));
        HopperBlockEntity second = helper.getBlockEntity(top.below());
        ShulkerBoxBlockEntity shulker = helper.getBlockEntity(box);
        helper.runAfterDelay(
                60,
                () -> {
                    helper.assertTrue(first.isEmpty(), "Stuck in the first hopper");
                    helper.assertTrue(
                            Party.count(Items.APPLE, second.getItem(0)) == 40, "Not in the second");
                    helper.assertTrue(shulker.isEmpty(), "In the shulker box");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void useInAFrameOrOnTheGround(GameTestHelper helper) {
        // Sneaking or not, an open pack in a hand never gives a second one.
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join();
            player.getInventory().setItem(0, Party.pack(PackKind.IRON, new ItemStack(Items.APPLE)));
            player.getInventory().selected = 0;
            var frame =
                    new net.minecraft.world.entity.decoration.ItemFrame(
                            helper.getLevel(),
                            helper.absolutePos(new BlockPos(2, 2, 2)),
                            net.minecraft.core.Direction.UP);
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
            frame.interact(player, InteractionHand.MAIN_HAND);
            party.same(Party.count(Items.APPLE, frame.getItem()), 1, "In the frame");
            Party.click(player, 0, 0, ClickType.QUICK_MOVE);
            party.same(party.count(Items.APPLE, player), 0, "Taken from the frame");
        }
        helper.succeed();
    }
}
