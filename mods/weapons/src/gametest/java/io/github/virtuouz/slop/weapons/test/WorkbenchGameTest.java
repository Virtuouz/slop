package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.core.impl.gear.ReworkPayload;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class WorkbenchGameTest implements FabricGameTest {
    private static final double CLOSE = 1e-6;
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final int WEAPON = BenchMenu.ITEM;
    private static final int MATERIAL = BenchMenu.MATERIAL;
    // The first slot of the inventory's main rows, and of the hotbar.
    private static final int MAIN = BenchMenu.OWN_SLOTS;
    private static final int HOTBAR = MAIN + 27;

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCraftedBaseStaysExactWhenFittingACoulter(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    WeaponData plain = hammer().withBase(Base.CRAFTED);
                    ItemStack hammer = weapon(WeaponItems.HAMMER, plain);
                    Weapons.refresh(hammer, player.registryAccess());
                    menu.getSlot(WEAPON).set(hammer);
                    menu.getSlot(MATERIAL).set(new ItemStack(Items.DIAMOND, 4));
                    helper.assertTrue(press(helper, player, "coulter"), "No Coulter");
                    ItemStack result = menu.getSlot(WEAPON).getItem();
                    helper.assertTrue(result.is(WeaponItems.ULTRA_GREATSWORD), "Wrong kind");
                    WeaponData data = Weapons.data(result);
                    helper.assertTrue(
                            data.base().orElseThrow().equals(Base.CRAFTED), "Changed base");
                    helper.assertTrue(data.blade().orElseThrow().equals(id("coulter")), "Variant");
                    helper.assertTrue(data.material().orElseThrow().equals(id("diamond")), "Blade");
                    helper.assertTrue(
                            data.handleMaterial().orElseThrow().equals(id("bone")), "Handle");
                    helper.assertTrue(menu.getSlot(MATERIAL).getItem().isEmpty(), "Cost");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCoulterFitsBothHammerHandles(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    for (String handle : List.of("long_handle", "short_haft")) {
                        WeaponData before = with(hammer(), null, handle);
                        ItemStack hammer = weapon(WeaponItems.HAMMER, before);
                        Weapons.refresh(hammer, player.registryAccess());
                        hammer.setDamageValue(123);
                        menu.getSlot(WEAPON).set(hammer.copy());
                        menu.getSlot(MATERIAL).set(new ItemStack(Items.BONE, 7));
                        helper.assertFalse(press(helper, player, "coulter"), "Underpaid");
                        helper.assertTrue(
                                menu.getSlot(MATERIAL).getItem().getCount() == 7,
                                "Paid on refusal");
                        menu.getSlot(MATERIAL).set(new ItemStack(Items.BONE, 16));
                        for (String variant : List.of("ploughshare", "tine")) {
                            helper.assertFalse(press(helper, player, variant), "Made " + variant);
                        }
                        helper.assertTrue(press(helper, player, "coulter"), "No Coulter");
                        for (String variant : List.of("ploughshare", "tine")) {
                            helper.assertFalse(
                                    press(helper, player, variant), "Swapped to " + variant);
                        }
                        helper.assertTrue(
                                menu.getSlot(MATERIAL).getItem().getCount() == 8, "Blade cost");
                        ItemStack made = menu.getSlot(WEAPON).getItem();
                        helper.assertTrue(made.is(WeaponItems.ULTRA_GREATSWORD), "Made " + made);
                        helper.assertTrue(
                                Weapons.data(made).equals(with(before, "coulter", null)),
                                "Lost roll");
                        helper.assertTrue(made.getDamageValue() == 123, "Lost wear");
                        near(helper, 0.8 - 4, sum(made, Attributes.ATTACK_SPEED), "Speed");
                        menu.getSlot(MATERIAL).set(new ItemStack(Items.BONE, 4));
                        helper.assertTrue(press(helper, player, "maul_head"), "No hammer");
                        helper.assertTrue(
                                ItemStack.matches(hammer, menu.getSlot(WEAPON).getItem()),
                                "Changed");
                        helper.assertTrue(menu.getSlot(MATERIAL).getItem().isEmpty(), "Cost");
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSwapKeepsWhatWasRolledAndRecalculates(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    ItemStack hammer = weapon(WeaponItems.HAMMER, hammer());
                    Weapons.refresh(hammer, player.registryAccess());
                    hammer.setDamageValue(123);
                    menu.getSlot(WEAPON).set(hammer);
                    menu.getSlot(MATERIAL).set(new ItemStack(Items.BONE, 10));

                    // 6% for the handle, 12% for Bleeding, and what is left a tenth less in bone.
                    double budget = 16.32 * 0.9;
                    near(helper, budget * 0.82 * 1.1 / 0.8, damage(hammer), "Before");

                    helper.assertTrue(press(helper, player, "short_haft"), "Refused");
                    ItemStack after = menu.getSlot(WEAPON).getItem();
                    helper.assertTrue(
                            Weapons.data(after).equals(with(hammer(), null, "short_haft")),
                            "Only the handle changes: " + Weapons.data(after));
                    near(helper, budget * 0.88 * 1.1 / 0.8, damage(after), "No handle to pay");
                    near(helper, 0, sum(after, Attributes.ENTITY_INTERACTION_RANGE), "Reach");
                    helper.assertTrue(after.getDamageValue() == 123, "Wear stays");
                    helper.assertTrue(menu.getSlot(MATERIAL).getItem().getCount() == 6, "Cost 4");

                    // A slower head: fewer hits that each do more.
                    helper.assertTrue(press(helper, player, "grave_slab"), "Refused");
                    after = menu.getSlot(WEAPON).getItem();
                    helper.assertTrue(
                            Weapons.data(after).equals(with(hammer(), "grave_slab", "short_haft")),
                            "Only the blade changes: " + Weapons.data(after));
                    near(helper, budget * 0.88 * 1.1 / 0.72, damage(after), "Slower hits");
                    near(helper, 0.72 - 4, sum(after, Attributes.ATTACK_SPEED), "Speed");
                    helper.assertTrue(menu.getSlot(MATERIAL).getItem().getCount() == 2, "Cost 4");

                    // The same numbers as anywhere else.
                    ItemStack again = after.copy();
                    Weapons.refresh(again, player.registryAccess());
                    helper.assertTrue(ItemStack.matches(again, after), "Not refreshed");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatDoesNotFitIsRefusedWithAReason(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    ItemStack bones = new ItemStack(Items.BONE, 10);
                    ItemStack hammer = weapon(WeaponItems.HAMMER, hammer());
                    refused(helper, player, hammer, bones, "hook_blade", "does_not_fit");
                    refused(helper, player, hammer, bones, "long_grip", "does_not_fit");
                    refused(helper, player, hammer, bones, "gone", "unknown_part");
                    refused(helper, player, hammer, bones, "long_handle", "already_fitted");
                    refused(
                            helper,
                            player,
                            hammer,
                            new ItemStack(Items.DIRT, 10),
                            "short_haft",
                            "wrong_material");
                    refused(
                            helper,
                            player,
                            hammer,
                            new ItemStack(Items.BONE, 3),
                            "short_haft",
                            "needs_material");
                    refused(
                            helper,
                            player,
                            hammer,
                            ItemStack.EMPTY,
                            "short_haft",
                            "needs_material");
                    refused(
                            helper,
                            player,
                            new ItemStack(WeaponItems.HAMMER),
                            bones,
                            "short_haft",
                            "no_material");

                    CompoundTag saved = (CompoundTag) hammer.save(player.registryAccess());
                    saved.getCompound("components")
                            .getCompound("slop_weapons:weapon")
                            .putDouble("score", 7);
                    ItemStack damaged =
                            ItemStack.parse(player.registryAccess(), saved).orElseThrow();
                    refused(helper, player, damaged, bones, "short_haft", "damaged");

                    // A part that costs more than parts may at all.
                    ItemStack sword = weapon(WeaponItems.SWORD, sword());
                    WeaponConfig before = WeaponConfig.file().get();
                    try {
                        WeaponConfig.file().save(new WeaponConfig(before.powerScale(), 0.01));
                        refused(helper, player, sword, bones, "long_grip", "too_costly");
                    } finally {
                        WeaponConfig.file().save(before);
                    }

                    // What no screen would send.
                    menu.getSlot(WEAPON).set(sword);
                    menu.getSlot(MATERIAL).set(bones);
                    for (String row : new String[] {"-1", "100000", "", "A b", "x".repeat(256)}) {
                        for (String tab : new String[] {"blade", "handle", "gems", "gone"}) {
                            helper.assertFalse(
                                    menu.rework(id(tab), row, Optional.empty()), tab + row);
                        }
                    }
                    // A handle on the tab of blades, and another old part than there is.
                    helper.assertFalse(
                            menu.rework(id("blade"), id("long_grip").toString(), Optional.empty()),
                            "Wrong tab");
                    helper.assertFalse(
                            menu.rework(
                                    id("handle"),
                                    id("long_grip").toString(),
                                    Optional.of(id("long_grip"))),
                            "Not what the player saw");
                    helper.assertTrue(bones.getCount() == 10, "Paid for nothing");

                    // The slots take only what belongs there.
                    helper.assertFalse(
                            menu.getSlot(WEAPON).mayPlace(new ItemStack(Items.IRON_SWORD)),
                            "Vanilla sword");
                    helper.assertFalse(
                            menu.getSlot(WEAPON)
                                    .mayPlace(new ItemStack(Items.NETHERITE_CHESTPLATE)),
                            "Armor without Slop Armor");
                    helper.assertFalse(
                            menu.getSlot(MATERIAL).mayPlace(new ItemStack(Items.DIRT)), "Dirt");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shiftClickingMovesAndNeverCopies(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    menu.getSlot(HOTBAR).set(weapon(WeaponItems.HAMMER, hammer()));
                    menu.getSlot(HOTBAR + 1).set(weapon(WeaponItems.SWORD, sword()));
                    menu.getSlot(HOTBAR + 2).set(new ItemStack(Items.BONE, 60));
                    menu.getSlot(HOTBAR + 3).set(new ItemStack(Items.BONE, 10));
                    menu.getSlot(HOTBAR + 4).set(new ItemStack(Items.DIRT, 5));
                    for (int i = 0; i < 5; i++) {
                        shift(menu, player, HOTBAR + i);
                    }
                    helper.assertTrue(
                            menu.getSlot(WEAPON).getItem().is(WeaponItems.HAMMER), "First weapon");
                    helper.assertTrue(
                            menu.getSlot(MATERIAL).getItem().getCount() == 64, "Material");
                    count(helper, player, menu, WeaponItems.HAMMER, 1);
                    count(helper, player, menu, WeaponItems.SWORD, 1);
                    count(helper, player, menu, Items.BONE, 70);
                    count(helper, player, menu, Items.DIRT, 5);

                    // Out of the workbench with no room left: they stay where they are.
                    fill(player);
                    shift(menu, player, WEAPON);
                    shift(menu, player, MATERIAL);
                    helper.assertTrue(
                            menu.getSlot(WEAPON).hasItem() && menu.getSlot(MATERIAL).hasItem(),
                            "Gone from a full inventory");
                    count(helper, player, menu, WeaponItems.HAMMER, 1);
                    count(helper, player, menu, Items.BONE, 70);

                    // With room again, everything comes out.
                    for (int i = 0; i < player.getInventory().items.size(); i++) {
                        if (player.getInventory().getItem(i).is(Items.STONE)) {
                            player.getInventory().setItem(i, ItemStack.EMPTY);
                        }
                    }
                    shift(menu, player, WEAPON);
                    shift(menu, player, MATERIAL);
                    helper.assertTrue(
                            !menu.getSlot(WEAPON).hasItem() && !menu.getSlot(MATERIAL).hasItem(),
                            "Still in the workbench");
                    count(helper, player, menu, WeaponItems.HAMMER, 1);
                    count(helper, player, menu, Items.BONE, 70);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void keysDraggingAndDoubleClicksNeverCopy(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    player.getInventory().setItem(0, weapon(WeaponItems.HAMMER, hammer()));
                    player.getInventory().setItem(1, new ItemStack(Items.BONE, 20));
                    player.getInventory().setItem(40, new ItemStack(Items.BONE, 3));

                    // Number keys, and F for the off hand.
                    menu.clicked(WEAPON, 1, ClickType.SWAP, player);
                    helper.assertFalse(menu.getSlot(WEAPON).hasItem(), "Bones as a weapon");
                    menu.clicked(WEAPON, 0, ClickType.SWAP, player);
                    menu.clicked(MATERIAL, 1, ClickType.SWAP, player);
                    helper.assertTrue(menu.getSlot(WEAPON).hasItem(), "Key 1");
                    menu.clicked(MATERIAL, 40, ClickType.SWAP, player);
                    menu.clicked(MATERIAL, 40, ClickType.SWAP, player);
                    count(helper, player, menu, WeaponItems.HAMMER, 1);
                    count(helper, player, menu, Items.BONE, 23);

                    // Double click gathers the same item from all slots.
                    menu.clicked(MATERIAL, 0, ClickType.PICKUP, player);
                    menu.clicked(MATERIAL, 0, ClickType.PICKUP_ALL, player);
                    count(helper, player, menu, Items.BONE, 23);

                    // Dragging over both of the workbench's slots and an empty one.
                    menu.clicked(-999, 0, ClickType.QUICK_CRAFT, player);
                    for (int slot : new int[] {WEAPON, MATERIAL, MAIN}) {
                        menu.clicked(slot, 1, ClickType.QUICK_CRAFT, player);
                    }
                    menu.clicked(-999, 2, ClickType.QUICK_CRAFT, player);
                    helper.assertTrue(
                            menu.getSlot(WEAPON).getItem().is(WeaponItems.HAMMER), "Dragged over");
                    count(helper, player, menu, WeaponItems.HAMMER, 1);
                    count(helper, player, menu, Items.BONE, 23);

                    // Thrown out of the slot.
                    menu.clicked(WEAPON, 0, ClickType.THROW, player);
                    count(helper, player, menu, WeaponItems.HAMMER, 1);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void closingGivesEverythingBack(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    lay(menu);
                    menu.setCarried(new ItemStack(Items.DIRT, 2));
                    player.doCloseContainer();
                    helper.assertTrue(player.containerMenu == player.inventoryMenu, "Still open");
                    count(helper, player, menu, WeaponItems.HAMMER, 1);
                    count(helper, player, menu, Items.BONE, 9);
                    count(helper, player, menu, Items.DIRT, 2);
                    helper.assertTrue(dropped(player).isEmpty(), "Dropped");

                    // Into a full inventory: onto the ground, once.
                    player.getInventory().clearContent();
                    BenchMenu second = open(helper, player);
                    lay(second);
                    fill(player);
                    player.doCloseContainer();
                    count(helper, player, second, WeaponItems.HAMMER, 1);
                    count(helper, player, second, Items.BONE, 9);
                    helper.assertTrue(dropped(player).size() == 2, "Not on the ground");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void dyingDropsEverythingOnce(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    lay(menu);
                    player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
                    helper.assertTrue(player.isDeadOrDying(), "Alive");
                    player.tick();
                    helper.assertTrue(player.containerMenu == player.inventoryMenu, "Still open");
                    helper.assertFalse(menu.getSlot(WEAPON).hasItem(), "Left behind");
                    count(helper, player, menu, WeaponItems.HAMMER, 1);
                    count(helper, player, menu, Items.BONE, 9);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingPutsEverythingInTheInventory(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        BenchMenu menu = open(helper, player);
        lay(menu);
        player.connection.onDisconnect(new DisconnectionDetails(Component.literal("gone")));
        helper.assertTrue(
                helper.getLevel().getServer().getPlayerList().getPlayer(player.getUUID()) == null,
                "Still there");
        // The inventory, as it was when the player was saved.
        count(helper, player, menu, WeaponItems.HAMMER, 1);
        count(helper, player, menu, Items.BONE, 9);
        helper.assertTrue(dropped(player).isEmpty(), "Dropped");
        helper.assertTrue(
                player.getInventory().contains(new ItemStack(Items.BONE)), "Not in the inventory");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBrokenWorkbenchGivesEverythingBack(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    lay(menu);
                    helper.getLevel().destroyBlock(helper.absolutePos(AT), true);
                    // A click that was already on its way does nothing.
                    helper.assertFalse(menu.stillValid(player), "Valid without a block");
                    BenchTabs.receive(
                            player,
                            new ReworkPayload(
                                    menu.containerId,
                                    id("handle"),
                                    id("short_haft").toString(),
                                    Optional.of(id("long_handle"))));
                    helper.assertTrue(
                            menu.getSlot(MATERIAL).getItem().getCount() == 9, "It still worked");
                    player.tick();
                    helper.assertTrue(player.containerMenu == player.inventoryMenu, "Still open");
                    count(helper, player, menu, WeaponItems.HAMMER, 1);
                    count(helper, player, menu, Items.BONE, 9);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoPlayersDoNotShareSlots(GameTestHelper helper) {
        withBench(
                helper,
                (first, menu) -> {
                    ServerPlayer second = join(helper);
                    try {
                        BenchMenu other = open(helper, second);
                        lay(menu);
                        helper.assertFalse(
                                other.getSlot(WEAPON).hasItem()
                                        || other.getSlot(MATERIAL).hasItem(),
                                "Sees the other's items");
                        helper.assertFalse(
                                BenchPresses.swap(other, id("short_haft")),
                                "Reworked the other's weapon");
                        shift(other, second, WEAPON);
                        other.clicked(WEAPON, 0, ClickType.PICKUP, second);
                        helper.assertTrue(other.getCarried().isEmpty(), "Took it");
                        second.doCloseContainer();
                        helper.assertTrue(second.getInventory().isEmpty(), "Got something");
                        helper.assertTrue(
                                menu.getSlot(WEAPON).hasItem()
                                        && menu.getSlot(MATERIAL).getItem().getCount() == 9,
                                "The first one's items are gone");
                    } finally {
                        helper.getLevel().getServer().getPlayerList().remove(second);
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theBlockCanBeCraftedAndMined(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.setBlock(AT, Workbench.BLOCK);
        helper.assertTrue(
                helper.getBlockState(AT).is(BlockTags.MINEABLE_WITH_AXE), "Not mined by axes");
        List<ItemStack> drops =
                Block.getDrops(helper.getBlockState(AT), level, helper.absolutePos(AT), null);
        helper.assertTrue(
                drops.size() == 1 && drops.getFirst().is(Workbench.ITEM), "Drops " + drops);
        helper.assertTrue(
                level.getRecipeManager()
                        .byKey(id("weapon_workbench"))
                        .map(recipe ->
                                recipe.value()
                                        .getResultItem(level.registryAccess())
                                        .is(Workbench.ITEM))
                        .orElse(false),
                "No recipe");
        helper.assertTrue(
                level.registryAccess()
                        .registryOrThrow(Registries.BLOCK)
                        .containsKey(ResourceKey.create(Registries.BLOCK, id("weapon_workbench"))),
                "Not registered");
        helper.succeed();
    }

    private static void refused(
            GameTestHelper helper,
            ServerPlayer player,
            ItemStack weapon,
            ItemStack payment,
            String part,
            String reason) {
        ItemStack weaponBefore = weapon.copy();
        ItemStack paymentBefore = payment.copy();
        Optional<Component> said =
                BenchPresses.swap(player.registryAccess(), weapon, payment, id(part));
        helper.assertTrue(said.isPresent(), part + " was accepted, not " + reason);
        String key = ((TranslatableContents) said.get().getContents()).getKey();
        helper.assertTrue(
                key.equals("workbench.slop_weapons." + reason), part + ": " + key + " " + reason);
        helper.assertTrue(
                ItemStack.matches(weapon, weaponBefore)
                        && ItemStack.matches(payment, paymentBefore),
                "Changed although refused: " + reason);
    }

    /** A player with the workbench open, who is removed again. */
    private static void withBench(GameTestHelper helper, BiConsumer<ServerPlayer, BenchMenu> test) {
        ServerPlayer player = join(helper);
        try {
            test.accept(player, open(helper, player));
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    private static ServerPlayer join(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 beside = helper.absoluteVec(new Vec3(1.5, 2, 2.5));
        player.teleportTo(beside.x, beside.y, beside.z);
        // Tests stand close together, so what lies around already isn't this one's.
        dropped(player).forEach(ItemEntity::discard);
        return player;
    }

    /** Right-clicks the workbench, placing it first. */
    private static BenchMenu open(GameTestHelper helper, ServerPlayer player) {
        helper.setBlock(AT, Workbench.BLOCK);
        BlockPos pos = helper.absolutePos(AT);
        helper.getBlockState(AT)
                .useWithoutItem(
                        helper.getLevel(),
                        player,
                        new BlockHitResult(
                                Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
        helper.assertTrue(player.containerMenu instanceof BenchMenu, "No screen opened");
        helper.assertTrue(player.containerMenu.stillValid(player), "Too far away");
        return (BenchMenu) player.containerMenu;
    }

    private static void lay(BenchMenu menu) {
        menu.getSlot(WEAPON).set(weapon(WeaponItems.HAMMER, hammer()));
        menu.getSlot(MATERIAL).set(new ItemStack(Items.BONE, 9));
    }

    private static void fill(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            if (player.getInventory().getItem(i).isEmpty()) {
                player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
            }
        }
    }

    private static void shift(AbstractContainerMenu menu, ServerPlayer player, int slot) {
        menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
    }

    private static boolean press(GameTestHelper helper, ServerPlayer player, String part) {
        return BenchPresses.swap((BenchMenu) player.containerMenu, id(part));
    }

    private static List<ItemEntity> dropped(ServerPlayer player) {
        return player.serverLevel()
                .getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(6));
    }

    /** Every one there is: inventory, cursor, the workbench's slots and the ground. */
    private static void count(
            GameTestHelper helper,
            ServerPlayer player,
            AbstractContainerMenu menu,
            Item item,
            int wanted) {
        int found = menu.getCarried().is(item) ? menu.getCarried().getCount() : 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            found += stack.is(item) ? stack.getCount() : 0;
        }
        for (int i = 0; i < BenchMenu.OWN_SLOTS; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            found += stack.is(item) ? stack.getCount() : 0;
        }
        for (ItemEntity entity : dropped(player)) {
            ItemStack stack = entity.getItem();
            found += entity.isAlive() && stack.is(item) ? stack.getCount() : 0;
        }
        helper.assertTrue(found == wanted, item + ": " + found + " instead of " + wanted);
    }

    private static WeaponData hammer() {
        return new WeaponData(
                0.72,
                Optional.of(id("rare")),
                Optional.of(id("bone")),
                Optional.of(id("maul_head")),
                Optional.of(id("long_handle")),
                List.of(new RolledEffect(id("bleeding"), 0.12)),
                List.of(id("a_gem")),
                Optional.empty(),
                1);
    }

    private static WeaponData sword() {
        return new WeaponData(
                0.5,
                Optional.empty(),
                Optional.of(id("bone")),
                Optional.of(id("straight_blade")),
                Optional.of(id("short_grip")),
                List.of(),
                List.of(),
                Optional.empty(),
                1);
    }

    private static WeaponData with(WeaponData data, String blade, String handle) {
        return new WeaponData(
                data.score().orElseThrow(),
                data.rarity(),
                data.material(),
                blade == null ? data.blade() : Optional.of(id(blade)),
                handle == null ? data.handle() : Optional.of(id(handle)),
                data.effects(),
                data.gems(),
                data.named(),
                data.version());
    }

    private static ItemStack weapon(Item item, WeaponData data) {
        ItemStack stack = new ItemStack(item);
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        return stack;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static double damage(ItemStack stack) {
        return 1 + sum(stack, Attributes.ATTACK_DAMAGE);
    }

    private static double sum(
            ItemStack stack,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>
                    attribute) {
        return stack
                .getOrDefault(
                        DataComponents.ATTRIBUTE_MODIFIERS,
                        net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
                .modifiers()
                .stream()
                .filter(entry -> entry.attribute().equals(attribute))
                .mapToDouble(entry -> entry.modifier().amount())
                .sum();
    }

    private static void near(GameTestHelper helper, double want, double got, String what) {
        helper.assertTrue(
                Math.abs(want - got) < CLOSE, what + ": expected " + want + ", got " + got);
    }
}
