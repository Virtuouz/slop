package io.github.virtuouz.slop.vigils.test;

import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.fire.Fire;
import io.github.virtuouz.slop.vigils.fire.Known;
import io.github.virtuouz.slop.vigils.obol.Obol;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Where a coin comes from. */
public final class ObolGameTest implements FabricGameTest {
    @GameTest(template = Stage.EMPTY)
    public void alreadyHasACoinAtFirstRest(GameTestHelper helper) {
        try (Stage stage = new Stage(helper)) {
            ServerPlayer alice = stage.join(1.5, 1.5);
            alice.getInventory().add(new ItemStack(Obol.ITEM));
            Obol.giveFirst(alice);
            helper.assertTrue(coins(alice) == 1, "Received a second coin");
        }
        helper.succeed();
    }

    static int coins(ServerPlayer player) {
        return player.getInventory().countItem(Obol.ITEM);
    }

    private static void use(ServerPlayer player, Fire fire) {
        player.gameMode.useItemOn(
                player,
                player.serverLevel(),
                ItemStack.EMPTY,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(
                        Vec3.atCenterOf(fire.at().pos()), Direction.UP, fire.at().pos(), false));
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 200)
    public void theFirstRestGivesOneCoin(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        ServerPlayer bob = stage.join(3.5, 5.5);
        use(bob, here);
        helper.assertTrue(coins(bob) == 0, "Has a coin before resting");
        helper.runAfterDelay(
                65,
                () -> {
                    helper.assertTrue(Known.knows(bob, here.id()), "Didn't rest");
                    helper.assertTrue(coins(bob) == 1, "Has " + coins(bob) + " coins");
                    use(bob, here);
                    helper.assertTrue(coins(bob) == 1, "Another for looking again");
                    bob.getInventory().clearContent();
                    stage.leave(bob);
                    ServerPlayer back = stage.join(bob.getGameProfile());
                    stage.put(back, 3.5, 5.5);
                    use(back, here);
                    helper.assertTrue(coins(back) == 0, "Another after coming back without it");
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void withFullHandsItLiesAtTheirFeet(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        for (int i = 0; i < alice.getInventory().getContainerSize(); i++) {
            alice.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        }
        Obol.giveFirst(alice);
        Obol.giveFirst(alice);
        helper.assertTrue(coins(alice) == 0, "Pushed something out");
        helper.assertItemEntityCountIs(Obol.ITEM, new BlockPos(1, 2, 1), 4, 1);
        stage.close();
        helper.killAllEntities();
        helper.succeed();
    }

    /** Without a mod that has silver it is gold, as for the campfire. */
    @GameTest(template = Stage.EMPTY)
    public void anAnvilMakesOneForWhoeverHasNone(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        AnvilMenu anvil = open(helper, alice);
        int price = SlopVigils.CONFIG.get().coin().ingots();
        helper.assertTrue(price == 4, "Costs " + price);

        put(anvil, new ItemStack(Items.GOLD_INGOT, 3), new ItemStack(Items.ENDER_PEARL));
        helper.assertTrue(anvil.getSlot(2).getItem().isEmpty(), "Offered for too little");
        put(anvil, new ItemStack(Items.IRON_INGOT, 4), new ItemStack(Items.ENDER_PEARL));
        helper.assertTrue(anvil.getSlot(2).getItem().isEmpty(), "Offered for iron");

        put(anvil, new ItemStack(Items.GOLD_INGOT, 9), new ItemStack(Items.ENDER_PEARL, 3));
        helper.assertTrue(anvil.getSlot(2).getItem().is(Obol.ITEM), "Not offered");
        anvil.clicked(2, 0, ClickType.QUICK_MOVE, alice);
        helper.assertTrue(coins(alice) == 1, "Got " + coins(alice));
        helper.assertTrue(
                anvil.getSlot(0).getItem().getCount() == 5
                        && anvil.getSlot(1).getItem().getCount() == 2,
                "Paid the wrong price");
        helper.assertTrue(anvil.getSlot(2).getItem().isEmpty(), "Offers a second");

        // Hidden in a bundle it still counts, also if that happened while the offer lay there.
        alice.getInventory().clearContent();
        put(anvil, new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.GOLD_INGOT, 4));
        helper.assertTrue(anvil.getSlot(2).getItem().is(Obol.ITEM), "Not the other way around");
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        var inside = new BundleContents.Mutable(BundleContents.EMPTY);
        inside.tryInsert(new ItemStack(Obol.ITEM));
        bundle.set(DataComponents.BUNDLE_CONTENTS, inside.toImmutable());
        alice.getInventory().add(bundle);
        anvil.clicked(2, 0, ClickType.PICKUP, alice);
        helper.assertTrue(anvil.getCarried().isEmpty(), "Has two now");
        helper.assertTrue(anvil.getSlot(1).getItem().getCount() == 4, "Paid for nothing");
        put(anvil, ItemStack.EMPTY, ItemStack.EMPTY);
        stage.close();
        helper.succeed();
    }

    private static AnvilMenu open(GameTestHelper helper, ServerPlayer player) {
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        AnvilMenu anvil =
                new AnvilMenu(
                        7,
                        player.getInventory(),
                        ContainerLevelAccess.create(helper.getLevel(), pos));
        player.containerMenu = anvil;
        return anvil;
    }

    private static void put(AnvilMenu anvil, ItemStack one, ItemStack other) {
        anvil.getSlot(0).set(one);
        anvil.getSlot(1).set(other);
    }
}
