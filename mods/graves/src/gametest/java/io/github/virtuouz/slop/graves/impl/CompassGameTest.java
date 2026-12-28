package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.api.GraveEvents;
import io.github.virtuouz.slop.graves.api.Graves;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The compass back to a grave: one for each, and it ends with it. */
public final class CompassGameTest implements FabricGameTest {
    private static ServerPlayer dead(Party party) {
        ServerPlayer player = party.join(4, 4);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
        player.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 7));
        Party.die(player);
        return back(party, player);
    }

    /** Respawned in the middle of the test, where what they drop is counted. */
    private static ServerPlayer back(Party party, ServerPlayer player) {
        ServerPlayer fresh = party.respawn(player);
        fresh.setPos(party.at(4, 2, 4));
        return fresh;
    }

    /** All compasses to graves in a player's inventory and on their cursor. */
    private static List<ItemStack> compasses(ServerPlayer player) {
        List<ItemStack> found = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (CompassItem.is(inventory.getItem(i))) {
                found.add(inventory.getItem(i));
            }
        }
        if (CompassItem.is(player.containerMenu.getCarried())) {
            found.add(player.containerMenu.getCarried());
        }
        return found;
    }

    /** What happens within half a second of play. */
    private static void look(ServerPlayer player) {
        Compasses.clean(player);
        Compasses.hand(player);
    }

    private static ItemStack compass(GameTestHelper helper, ServerPlayer player) {
        List<ItemStack> found = compasses(player);
        helper.assertTrue(found.size() == 1, found.size() + " compasses instead of one");
        return found.getFirst();
    }

    private static int slotOf(ServerPlayer player, ItemStack stack) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i) == stack) {
                return i;
            }
        }
        return -1;
    }

    /** Takes the only compass off the player. */
    private static ItemStack lift(GameTestHelper helper, ServerPlayer player) {
        ItemStack stack = compass(helper, player);
        player.getInventory().setItem(slotOf(player, stack), ItemStack.EMPTY);
        return stack;
    }

    private static SimpleContainer open(ServerPlayer player, SimpleContainer chest) {
        player.openMenu(
                new SimpleMenuProvider(
                        (id, inventory, who) -> ChestMenu.threeRows(id, inventory, chest),
                        net.minecraft.network.chat.Component.literal("chest")));
        return chest;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void inAnotherDimensionItSaysWhereToGo(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            ItemStack stack = compass(helper, player);
            player.getInventory().selected = slotOf(player, stack);
            helper.assertTrue(Compasses.elsewhere(player) == null, "Said next to the grave");
            LodestoneTracker to = stack.get(DataComponents.LODESTONE_TRACKER);

            Vec3 there = player.position();
            ServerLevel nether = party.level.getServer().getLevel(Level.NETHER);
            player.teleportTo(nether, 0.5, 80, 0.5, 0, 0);
            look(player);
            stack = compass(helper, player);
            player.getInventory().selected = slotOf(player, stack);
            helper.assertTrue(
                    to.equals(stack.get(DataComponents.LODESTONE_TRACKER)), "Points elsewhere");
            String said = String.valueOf(Compasses.elsewhere(player));
            helper.assertTrue(said.contains("the Overworld"), "Said: " + said);

            player.teleportTo(party.level, there.x, there.y, there.z, 0, 0);
            helper.assertTrue(Compasses.elsewhere(player) == null, "Said back again");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aHopperCarriesItButNeverMakesASecond(GameTestHelper helper) {
        Party party = new Party(helper);
        ServerPlayer player = dead(party);
        helper.setBlock(1, 2, 1, Blocks.HOPPER);
        helper.setBlock(1, 3, 1, Blocks.CHEST);
        ((ChestBlockEntity) helper.getBlockEntity(new BlockPos(1, 3, 1)))
                .setItem(0, lift(helper, player));
        HopperBlockEntity hopper = (HopperBlockEntity) helper.getBlockEntity(new BlockPos(1, 2, 1));
        helper.runAfterDelay(
                30,
                () -> {
                    try (party) {
                        helper.assertTrue(CompassItem.is(hopper.getItem(0)), "Not moved");
                        look(player);
                        helper.assertTrue(compasses(player).isEmpty(), "A second one");
                        Graves.give(player, party.grave(player).id());
                        player.openMenu(hopper);
                        look(player);
                        helper.assertTrue(hopper.getItem(0).isEmpty(), "Still in the hopper");
                        player.closeContainer();
                    }
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aMinecartWithAChestLosesItToo(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            MinecartChest cart = helper.spawn(EntityType.CHEST_MINECART, new BlockPos(2, 2, 2));
            cart.setItem(0, lift(helper, player));
            // Broken open it can't lie there, and the owner gets one again.
            cart.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(cart.isRemoved(), "Not broken");
            look(player);
            helper.assertTrue(
                    party.items().stream().noneMatch(one -> CompassItem.is(one.getItem())),
                    "On the ground");

            cart = helper.spawn(EntityType.CHEST_MINECART, new BlockPos(2, 2, 2));
            cart.setItem(0, lift(helper, player));
            look(player);
            helper.assertTrue(compasses(player).isEmpty(), "A second one");
            Graves.give(player, party.grave(player).id());
            player.openMenu(cart);
            look(player);
            helper.assertTrue(cart.getItem(0).isEmpty(), "Still in the cart");
            player.closeContainer();
            cart.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void afterRespawnItPointsAtTheGrave(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            ItemStack stack = compass(helper, player);
            GraveRecord grave = party.grave(player);
            LodestoneTracker to = stack.get(DataComponents.LODESTONE_TRACKER);
            helper.assertTrue(
                    !to.tracked()
                            && to.target()
                                    .orElseThrow()
                                    .pos()
                                    .equals(BlockPos.containing(grave.pos()))
                            && to.target().orElseThrow().dimension() == grave.level(),
                    "Points at " + to);
            helper.assertTrue(stack.hasFoil(), "No glint");
            helper.assertTrue(stack.getHoverName().getString().contains("the Overworld"), "Name");
            helper.assertTrue(
                    stack.get(DataComponents.LORE)
                            .lines()
                            .get(1)
                            .getString()
                            .equals(grave.cause().getString()),
                    "What killed them isn't said");
            // It moves with the grave.
            party.store().put(grave.at(grave.pos().add(2, 0, 0)));
            look(player);
            helper.assertTrue(
                    compass(helper, player)
                            .get(DataComponents.LODESTONE_TRACKER)
                            .target()
                            .orElseThrow()
                            .pos()
                            .equals(BlockPos.containing(grave.pos()).east(2)),
                    "It didn't follow");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachGraveHasOneAndDyingAgainKeepsThem(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            player.getInventory().setItem(8, new ItemStack(Items.STICK));
            Party.die(player);
            party.is(
                    (int)
                            party.graves(player).stream()
                                    .flatMap(one -> one.kept().stream())
                                    .filter(one -> CompassItem.is(one.stack()))
                                    .count(),
                    0,
                    "Compasses in graves");
            party.is(party.lying(Items.COMPASS), 0, "Compasses on the ground");
            player = back(party, player);
            look(player);
            party.is(compasses(player).size(), 2, "Compasses");
            party.is(
                    (int)
                            compasses(player).stream()
                                    .map(one -> CompassItem.read(one).grave())
                                    .distinct()
                                    .count(),
                    2,
                    "Graves they are for");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itIsNeverDropped(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            ItemStack stack = compass(helper, player);
            player.getInventory().selected = slotOf(player, stack);
            player.drop(true);
            party.is(party.lying(Items.COMPASS), 0, "Compasses on the ground");
            look(player);
            compass(helper, player);
            // From the cursor, outside the inventory screen, and in creative mode.
            for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                player.setGameMode(mode);
                player.inventoryMenu.setCarried(lift(helper, player));
                player.inventoryMenu.clicked(-999, 0, ClickType.PICKUP, player);
                party.is(party.lying(Items.COMPASS), 0, "Compasses on the ground");
                look(player);
                compass(helper, player);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itNeverGoesIntoAGraveInsideSomething(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(
                    DataComponents.CONTAINER,
                    ItemContainerContents.fromItems(
                            List.of(new ItemStack(Items.APPLE), lift(helper, player))));
            player.getInventory().setItem(1, box);
            Party.die(player);
            GraveRecord second =
                    party.graves(player).stream()
                            .filter(one -> Party.in(one, Items.SHULKER_BOX) == 1)
                            .findFirst()
                            .orElseThrow();
            ItemStack saved = second.kept().getFirst().stack();
            helper.assertTrue(
                    saved.get(DataComponents.CONTAINER).stream().noneMatch(CompassItem::is),
                    "A compass is in the grave");
            helper.assertTrue(
                    saved.get(DataComponents.CONTAINER).stream()
                            .anyMatch(one -> one.is(Items.APPLE)),
                    "The apple went too");
            player = back(party, player);
            look(player);
            party.is(compasses(player).size(), 2, "Compasses");
            // And a bundle that is thrown.
            ItemStack bundle = new ItemStack(Items.BUNDLE);
            ItemStack one = compasses(player).getFirst();
            bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(one.copy())));
            player.getInventory().setItem(slotOf(player, one), ItemStack.EMPTY);
            player.drop(bundle, false);
            party.is(
                    (int)
                            party.items().stream()
                                    .filter(item -> item.getItem().is(Items.BUNDLE))
                                    .filter(item ->
                                            item.getItem()
                                                    .get(DataComponents.BUNDLE_CONTENTS)
                                                    .isEmpty())
                                    .count(),
                    1,
                    "Empty bundles on the ground");
            look(player);
            party.is(compasses(player).size(), 2, "Compasses after the bundle");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fromABrokenChestItComesBack(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            helper.setBlock(1, 2, 1, Blocks.CHEST);
            ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(1, 2, 1));
            chest.setItem(0, lift(helper, player));
            look(player);
            party.is(compasses(player).size(), 0, "Compasses while it is put away");
            helper.destroyBlock(new BlockPos(1, 2, 1));
            party.is(party.lying(Items.COMPASS), 0, "Compasses on the ground");
            look(player);
            compass(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCopyOrAnOldOneGoes(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            UUID grave = party.grave(player).id();
            ItemStack stack = compass(helper, player);
            player.getInventory().setItem(9, stack.copy());
            look(player);
            compass(helper, player);
            // A second one in a chest, as after a crash.
            SimpleContainer chest = new SimpleContainer(27);
            chest.setItem(0, compass(helper, player).copy());
            open(player, chest);
            helper.assertTrue(chest.getItem(0).isEmpty(), "The copy stayed in the chest");
            player.closeContainer();
            compass(helper, player);
            // Asked for again, the one before no longer works, wherever it is.
            chest.setItem(0, lift(helper, player));
            helper.assertTrue(Graves.compass(player, grave), "Not given again");
            compass(helper, player);
            open(player, chest);
            helper.assertTrue(chest.getItem(0).isEmpty(), "The old one still works");
            player.closeContainer();
            compass(helper, player);
            helper.assertFalse(Graves.compass(party.join(2, 2), grave), "Somebody else's");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void putAwayItStaysAndSomebodyElseMayCarryIt(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            SimpleContainer chest = new SimpleContainer(27);
            chest.setItem(0, lift(helper, player));
            look(player);
            party.is(compasses(player).size(), 0, "Compasses of the owner");
            open(player, chest);
            helper.assertTrue(CompassItem.is(chest.getItem(0)), "It left the chest");
            player.closeContainer();
            ServerPlayer friend = party.join(2, 2);
            friend.getInventory().setItem(0, chest.removeItemNoUpdate(0));
            look(friend);
            compass(helper, friend);
            // Whoever dies with it loses nothing of the owner's.
            Party.die(friend);
            party.is(party.lying(Items.COMPASS), 0, "Compasses on the ground");
            look(player);
            compass(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itVanishesWhenItsGraveEnds(GameTestHelper helper) {
        for (GraveEvents.Ending how : GraveEvents.Ending.values()) {
            try (Party party = new Party(helper)) {
                ServerPlayer player = dead(party);
                GraveRecord grave = party.grave(player);
                ItemStack stack = compass(helper, player);
                // One in a chest that nobody looks at, one in a shulker box in there.
                SimpleContainer chest = new SimpleContainer(27);
                chest.setItem(0, stack.copy());
                ItemStack box = new ItemStack(Items.SHULKER_BOX);
                box.set(
                        DataComponents.CONTAINER,
                        ItemContainerContents.fromItems(List.of(stack.copy())));
                chest.setItem(1, box);
                switch (how) {
                    case EMPTIED -> party.use(player, grave);
                    case POPPED -> Popping.pop(party.store(), party.level, grave);
                    case SAVED -> party.store().put(grave.with(GraveRecord.State.SAVED));
                }
                look(player);
                party.is(compasses(player).size(), 0, "Compasses after " + how);
                open(player, chest);
                helper.assertTrue(chest.getItem(0).isEmpty(), "Still in the chest: " + how);
                helper.assertTrue(
                        chest.getItem(1).get(DataComponents.CONTAINER).stream()
                                .noneMatch(CompassItem::is),
                        "Still in the box: " + how);
                player.closeContainer();
                party.items().forEach(item -> item.discard());
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void framesAndStandsLoseItToo(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            GraveRecord grave = party.grave(player);
            ItemStack stack = lift(helper, player);
            ItemFrame frame =
                    new ItemFrame(
                            party.level,
                            helper.absolutePos(new BlockPos(2, 2, 2)),
                            net.minecraft.core.Direction.UP);
            frame.setItem(stack.copy());
            party.level.addFreshEntity(frame);
            ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 2, 3));
            stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, stack.copy());
            party.use(player, grave);
            // The server looks after its tick.
            Compasses.tick(party.level.getServer());
            helper.assertTrue(frame.getItem().isEmpty(), "Still in the frame");
            helper.assertTrue(stand.getMainHandItem().isEmpty(), "Still on the stand");
            frame.discard();
            stand.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withAFullInventoryItWaits(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            UUID grave = party.grave(player).id();
            lift(helper, player);
            for (int i = 0; i < 36; i++) {
                player.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
            }
            helper.assertTrue(Graves.compass(player, grave), "Not owed");
            party.is(compasses(player).size(), 0, "Compasses with no room");
            party.is(party.lying(Items.COMPASS), 0, "Compasses on the ground");
            player.getInventory().setItem(7, ItemStack.EMPTY);
            look(player);
            helper.assertTrue(CompassItem.is(player.getInventory().getItem(7)), "It didn't come");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itGivesItsSlotBackToWhatWasThere(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            helper.assertTrue(
                    CompassItem.is(player.getInventory().getItem(0)), "Not in the first slot");
            for (int i = 1; i < 36; i++) {
                if (i != 5) {
                    player.getInventory().setItem(i, new ItemStack(Items.STICK, 64));
                }
            }
            party.use(player, party.grave(player));
            helper.assertTrue(
                    player.getInventory().getItem(0).is(Items.DIAMOND_SWORD)
                            && player.getInventory().getItem(5).is(Items.DIAMOND),
                    "Not where they were");
            look(player);
            party.is(compasses(player).size(), 0, "Compasses");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingAndComingBackKeepsOne(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            party.leave(player);
            player = party.join(player.getGameProfile());
            look(player);
            compass(helper, player);
            // With it on the cursor, which the game doesn't save.
            player.inventoryMenu.setCarried(lift(helper, player));
            party.leave(player);
            party.is(party.lying(Items.COMPASS), 0, "Compasses on the ground");
            player = party.join(player.getGameProfile());
            look(player);
            compass(helper, player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCrashLeavesOne(GameTestHelper helper) {
        for (Step step : List.of(Step.DEATH_WRITTEN, Step.DEATH_ON_PLAYER, Step.DEATH_DONE)) {
            try (Party party = new Party(helper)) {
                ServerPlayer player = dead(party);
                player.getInventory().setItem(8, new ItemStack(Items.STICK));
                Moves.save(player);
                ServerPlayer again = player;
                player = party.crash(step, player, () -> Party.die(again));
                if (!player.isAlive()) {
                    player = back(party, player);
                }
                look(player);
                int graves = party.graves(player).size();
                party.is(compasses(player).size(), graves, "Compasses after a crash at " + step);
            }
        }
        for (Step step : List.of(Step.TAKE_WRITTEN, Step.TAKE_ON_PLAYER, Step.TAKE_DONE)) {
            try (Party party = new Party(helper)) {
                ServerPlayer player = dead(party);
                Moves.save(player);
                GraveRecord grave = party.grave(player);
                ServerPlayer again = player;
                player = party.crash(step, player, () -> Graves.give(again, grave.id()));
                look(player);
                int graves = party.graves(player).size();
                party.is(compasses(player).size(), graves, "Compasses after a crash at " + step);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noLodestoneAndNoRecipeChangesIt(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            ItemStack stack = compass(helper, player);
            helper.assertFalse(Ingredient.of(Items.COMPASS).test(stack), "A recipe takes it");
            helper.assertTrue(
                    Ingredient.of(Items.COMPASS).test(new ItemStack(Items.COMPASS)),
                    "Recipes take no compass");
            helper.setBlock(1, 2, 1, Blocks.LODESTONE);
            player.setItemInHand(InteractionHand.MAIN_HAND, lift(helper, player));
            BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
            var hit =
                    new BlockHitResult(
                            Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false);
            InteractionResult result =
                    player.gameMode.useItemOn(
                            player,
                            party.level,
                            player.getMainHandItem(),
                            InteractionHand.MAIN_HAND,
                            hit);
            helper.assertTrue(result == InteractionResult.FAIL, "Used on a lodestone: " + result);
            party.is(compasses(player).size(), 1, "Compasses");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "graves_keep_inventory")
    public void keptWithTheInventoryItStays(GameTestHelper helper) {
        var rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            rule.set(true, helper.getLevel().getServer());
            Party.die(player);
            player = back(party, player);
            look(player);
            compass(helper, player);
            party.is(party.lying(Items.COMPASS), 0, "Compasses on the ground");
        } finally {
            rule.set(false, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theCountIsSavedWithThePlayer(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            CompoundTag saved = player.saveWithoutId(new CompoundTag());
            helper.assertTrue(
                    saved.toString().contains("slop_graves:compasses"), "Not saved: " + saved);
        }
        helper.succeed();
    }
}
