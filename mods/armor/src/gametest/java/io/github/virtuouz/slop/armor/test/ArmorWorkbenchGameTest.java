package io.github.virtuouz.slop.armor.test;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.ArmorWorkbench;
import io.github.virtuouz.slop.armor.impl.gem.GemItem;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.core.impl.gear.ReworkPayload;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The armor workbench, without Slop Weapons. */
public final class ArmorWorkbenchGameTest implements FabricGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final Item PLATE = Items.NETHERITE_CHESTPLATE;
    private static final int HOTBAR = BenchMenu.OWN_SLOTS + 27;

    @GameTest(template = EMPTY_STRUCTURE)
    public void gemsAreSetAndReplacedAndNothingElseChanges(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    ItemStack before = laden(helper);
                    menu.getSlot(BenchMenu.ITEM).set(before.copy());
                    ItemStack gems = TestGems.gem("first").copyWithCount(3);
                    menu.getSlot(BenchMenu.PART).set(gems);
                    press(player, menu, 0);
                    onlyGems(helper, before, menu, "first");
                    helper.assertTrue(gems.getCount() == 2, "One used, not " + gems);
                    // The same again, beside it: refused, and nothing taken.
                    press(player, menu, 1);
                    onlyGems(helper, before, menu, "first");
                    helper.assertTrue(gems.getCount() == 2, "Taken");

                    menu.getSlot(BenchMenu.PART).set(TestGems.gem("second"));
                    press(player, menu, 0);
                    onlyGems(helper, before, menu, "second");
                    helper.assertFalse(menu.getSlot(BenchMenu.PART).hasItem(), "Not used");
                    count(helper, player, menu, Items.QUARTZ, 0);

                    menu.getSlot(BenchMenu.PART).set(TestGems.gem("first"));
                    press(player, menu, 1);
                    onlyGems(helper, before, menu, "second", "first");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aGemChangesOnlyItsShareOfTheScore(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    ItemStack found =
                            TestArmor.rolled(
                                    PLATE,
                                    "{rarity:'slop_armor:legendary',base:{score:3.15d,factor:1.05d}}");
                    menu.getSlot(BenchMenu.ITEM).set(found.copy());
                    menu.getSlot(BenchMenu.PART).set(TestGems.gem("first"));
                    press(player, menu, 0);
                    onlyGems(helper, found, menu, "first");
                    ItemStack set = menu.getSlot(BenchMenu.ITEM).getItem();
                    TestArmor.near(
                            helper,
                            Armor.score(set).orElseThrow() - Armor.score(found).orElseThrow(),
                            4,
                            "One gem");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachOfOurGemsGoesInAndMakesRoomForTheNext(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    menu.getSlot(BenchMenu.ITEM).set(rolled("legendary"));
                    List<ResourceLocation> gems =
                            helper
                                    .getLevel()
                                    .registryAccess()
                                    .registryOrThrow(ArmorRegistries.GEMS)
                                    .keySet()
                                    .stream()
                                    .filter(id -> id.getNamespace().equals(SlopArmor.MOD_ID))
                                    .toList();
                    helper.assertTrue(gems.size() == 8, "" + gems);
                    for (ResourceLocation gem : gems) {
                        helper.assertTrue(
                                menu.getSlot(BenchMenu.PART).mayPlace(GemItem.of(gem)),
                                "Not taken: " + gem);
                        menu.getSlot(BenchMenu.PART).set(GemItem.of(gem));
                        press(player, menu, 0);
                        ArmorRoll now =
                                ArmorRoll.read(menu.getSlot(BenchMenu.ITEM).getItem())
                                        .orElseThrow();
                        helper.assertTrue(now.gems().equals(List.of(gem)), gem + ": " + now);
                        helper.assertFalse(
                                menu.getSlot(BenchMenu.PART).hasItem(), "Not used: " + gem);
                    }
                    count(helper, player, menu, GemItem.ITEM, 0);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatDoesNotFitIsRefusedWithAReason(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    ItemStack gem = TestGems.gem("first");
                    refused(helper, menu, rolled("legendary"), gem, "2", "no_slot");
                    refused(helper, menu, rolled("legendary"), gem, "-1", "no_slot");
                    refused(helper, menu, rolled("legendary"), gem, "one", "no_slot");
                    refused(helper, menu, rolled("rare"), gem, "0", "no_gem_slot");
                    refused(helper, menu, rolled("legendary"), ItemStack.EMPTY, "0", "missing");
                    refused(
                            helper,
                            menu,
                            rolled("legendary"),
                            TestGems.gem("boots_only"),
                            "0",
                            "wrong_slot.armor");
                    refused(
                            helper,
                            menu,
                            rolled("legendary"),
                            TestGems.gem("no_file"),
                            "0",
                            "unknown");
                    // A roll that can't be read is left as it is.
                    refused(
                            helper,
                            menu,
                            TestArmor.rolled(PLATE, "{rarity:3}"),
                            gem,
                            "0",
                            "no_gem_slot");

                    // The slots take only what belongs there.
                    for (ItemStack stack :
                            List.of(
                                    new ItemStack(PLATE),
                                    new ItemStack(Items.ELYTRA),
                                    new ItemStack(Items.DIAMOND_SWORD),
                                    gem)) {
                        helper.assertFalse(
                                menu.getSlot(BenchMenu.ITEM).mayPlace(stack), "Item " + stack);
                    }
                    helper.assertFalse(
                            menu.getSlot(BenchMenu.PART).mayPlace(new ItemStack(Items.QUARTZ)),
                            "Plain quartz");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shiftClicksNeverCopy(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    menu.getSlot(HOTBAR).set(rolled("legendary"));
                    menu.getSlot(HOTBAR + 1).set(rolled("epic"));
                    menu.getSlot(HOTBAR + 2).set(TestGems.gem("first").copyWithCount(40));
                    menu.getSlot(HOTBAR + 3).set(TestGems.gem("first").copyWithCount(40));
                    for (int i = 0; i < 4; i++) {
                        menu.clicked(HOTBAR + i, 0, ClickType.QUICK_MOVE, player);
                    }
                    helper.assertTrue(menu.getSlot(BenchMenu.ITEM).hasItem(), "No armor");
                    helper.assertTrue(
                            menu.getSlot(BenchMenu.PART).getItem().getCount() == 64, "Gems");
                    count(helper, player, menu, PLATE, 2);
                    count(helper, player, menu, Items.QUARTZ, 80);
                    fill(player);
                    menu.clicked(BenchMenu.ITEM, 0, ClickType.QUICK_MOVE, player);
                    helper.assertTrue(menu.getSlot(BenchMenu.ITEM).hasItem(), "Gone");
                    count(helper, player, menu, PLATE, 2);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void closingGivesEverythingBack(GameTestHelper helper) {
        withBench(
                helper,
                (player, menu) -> {
                    lay(menu);
                    player.doCloseContainer();
                    all(helper, player, menu);
                    helper.assertTrue(dropped(player).isEmpty(), "Dropped");

                    player.getInventory().clearContent();
                    BenchMenu second = open(helper, player);
                    lay(second);
                    fill(player);
                    player.doCloseContainer();
                    all(helper, player, second);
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
                    press(player, menu, 1);
                    player.tick();
                    helper.assertTrue(player.containerMenu == player.inventoryMenu, "Still open");
                    all(helper, player, menu);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingPutsEverythingInTheInventory(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        BenchMenu menu = open(helper, player);
        lay(menu);
        player.connection.onDisconnect(new DisconnectionDetails(Component.literal("gone")));
        all(helper, player, menu);
        helper.assertTrue(
                dropped(player).isEmpty() && player.getInventory().countItem(PLATE) == 1,
                "Not in the inventory");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBrokenOrExchangedBenchGivesEverythingBack(GameTestHelper helper) {
        for (Block instead : List.of(Blocks.AIR, Blocks.STONE)) {
            ServerPlayer player = join(helper);
            try {
                BenchMenu menu = open(helper, player);
                lay(menu);
                helper.setBlock(AT, instead);
                press(player, menu, 0);
                helper.assertTrue(
                        menu.getSlot(BenchMenu.PART).getItem().getCount() == 9, "It still worked");
                player.tick();
                helper.assertTrue(player.containerMenu == player.inventoryMenu, "Still open");
                all(helper, player, menu);
            } finally {
                helper.getLevel().getServer().getPlayerList().remove(player);
            }
        }
        helper.succeed();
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
                        helper.assertFalse(other.getSlot(BenchMenu.ITEM).hasItem(), "Shared");
                        press(second, other, 0);
                        other.clicked(BenchMenu.ITEM, 0, ClickType.PICKUP, second);
                        second.doCloseContainer();
                        helper.assertTrue(second.getInventory().isEmpty(), "Got something");
                        all(helper, first, menu);
                        // The other one's closing doesn't close this one.
                        press(first, menu, 0);
                        helper.assertTrue(
                                menu.getSlot(BenchMenu.PART).getItem().getCount() == 8, "Closed");
                    } finally {
                        helper.getLevel().getServer().getPlayerList().remove(second);
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theBlockCanBeCraftedAndMined(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.setBlock(AT, ArmorWorkbench.BLOCK);
        helper.assertTrue(
                helper.getBlockState(AT).is(BlockTags.MINEABLE_WITH_PICKAXE), "Not by pickaxes");
        List<ItemStack> drops =
                Block.getDrops(helper.getBlockState(AT), level, helper.absolutePos(AT), null);
        helper.assertTrue(
                drops.size() == 1 && drops.getFirst().is(ArmorWorkbench.ITEM), "Drops " + drops);
        ItemStack i = new ItemStack(Items.IRON_INGOT);
        ItemStack s = new ItemStack(Items.COBBLED_DEEPSLATE);
        CraftingInput grid =
                CraftingInput.of(
                        3,
                        3,
                        List.of(
                                i,
                                new ItemStack(Items.LEATHER),
                                i,
                                s,
                                s,
                                s,
                                s,
                                ItemStack.EMPTY,
                                s));
        helper.assertTrue(
                level.getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, grid, level)
                        .map(recipe -> recipe.value().assemble(grid, level.registryAccess()))
                        .filter(made -> made.is(ArmorWorkbench.ITEM))
                        .isPresent(),
                "Not crafted");
        helper.succeed();
    }

    private static ItemStack rolled(String rarity) {
        return TestArmor.rolled(
                PLATE,
                "{tier:5,rarity:'slop_armor:"
                        + rarity
                        + "',"
                        + "effects:[{id:'slop_armor:rib_burst',share:0.03d}]}");
    }

    /** All that other mods, players and the game itself may have put on a piece of armor. */
    private static ItemStack laden(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        ItemStack stack = rolled("legendary");
        stack.setDamageValue(37);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Old Plate"));
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("It hums"))));
        stack.set(DataComponents.REPAIR_COST, 7);
        stack.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(5));
        stack.set(
                DataComponents.TRIM,
                new ArmorTrim(
                        registries
                                .lookupOrThrow(Registries.TRIM_MATERIAL)
                                .getOrThrow(TrimMaterials.GOLD),
                        registries
                                .lookupOrThrow(Registries.TRIM_PATTERN)
                                .getOrThrow(TrimPatterns.VEX)));
        stack.enchant(
                registries
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.PROTECTION),
                4);
        CustomData.update(
                DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("other_mod:soul", "Ann"));
        return stack;
    }

    private static void onlyGems(
            GameTestHelper helper, ItemStack before, BenchMenu menu, String... gems) {
        ItemStack after = menu.getSlot(BenchMenu.ITEM).getItem();
        ArmorRoll old = ArmorRoll.read(before).orElseThrow();
        List<ResourceLocation> ids = Stream.of(gems).map(TestArmor::id).toList();
        ItemStack wanted = before.copy();
        new ArmorRoll(old.tier(), old.rarity(), old.effects(), ids, old.base()).write(wanted);
        Set<DataComponentType<?>> all = new HashSet<>(wanted.getComponents().keySet());
        all.addAll(after.getComponents().keySet());
        helper.assertTrue(after.is(PLATE) && after.getCount() == 1, "" + after);
        for (DataComponentType<?> type : all) {
            helper.assertTrue(
                    Objects.equals(wanted.get(type), after.get(type)),
                    type + ": " + after.get(type) + " instead of " + wanted.get(type));
        }
    }

    private static void refused(
            GameTestHelper helper,
            BenchMenu menu,
            ItemStack armor,
            ItemStack gem,
            String row,
            String reason) {
        menu.getSlot(BenchMenu.ITEM).set(armor.copy());
        menu.getSlot(BenchMenu.PART).set(gem.copy());
        BenchOffer offer = BenchTabs.all().get(ArmorWorkbench.GEM_TAB).offer(menu.view(), row);
        String key =
                offer instanceof BenchOffer.Refused refused
                        ? ((TranslatableContents) refused.why().getContents()).getKey()
                        : "" + offer;
        helper.assertTrue(key.equals("workbench.slop_weapons.gem." + reason), row + ": " + key);
        helper.assertFalse(
                menu.rework(ArmorWorkbench.GEM_TAB, row, Optional.empty()), "Done: " + reason);
        helper.assertTrue(
                ItemStack.matches(armor, menu.getSlot(BenchMenu.ITEM).getItem())
                        && ItemStack.matches(gem, menu.getSlot(BenchMenu.PART).getItem()),
                "Changed although refused: " + reason);
    }

    /** Presses the button as the screen does, through the packet's way. */
    private static void press(ServerPlayer player, BenchMenu menu, int slot) {
        BenchOffer offer =
                BenchTabs.all()
                        .get(ArmorWorkbench.GEM_TAB)
                        .offer(menu.view(), Integer.toString(slot));
        BenchTabs.receive(
                player,
                new ReworkPayload(
                        menu.containerId,
                        ArmorWorkbench.GEM_TAB,
                        Integer.toString(slot),
                        offer instanceof BenchOffer.Change change
                                ? change.breaks()
                                : Optional.empty()));
    }

    private static void lay(BenchMenu menu) {
        menu.getSlot(BenchMenu.ITEM).set(rolled("legendary"));
        menu.getSlot(BenchMenu.PART).set(TestGems.gem("first").copyWithCount(9));
    }

    private static void all(GameTestHelper helper, ServerPlayer player, BenchMenu menu) {
        count(helper, player, menu, PLATE, 1);
        count(helper, player, menu, Items.QUARTZ, 9);
    }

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

    private static BenchMenu open(GameTestHelper helper, ServerPlayer player) {
        helper.setBlock(AT, ArmorWorkbench.BLOCK);
        BlockPos pos = helper.absolutePos(AT);
        helper.getBlockState(AT)
                .useWithoutItem(
                        helper.getLevel(),
                        player,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(
                player.containerMenu instanceof BenchMenu menu
                        && menu.getType() == ArmorWorkbench.MENU
                        && menu.stillValid(player),
                "No screen opened");
        return (BenchMenu) player.containerMenu;
    }

    private static void fill(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            if (player.getInventory().getItem(i).isEmpty()) {
                player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
            }
        }
    }

    private static List<ItemEntity> dropped(ServerPlayer player) {
        return player.serverLevel()
                .getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(6));
    }

    /** Every one there is: inventory, cursor, the bench's slots and the ground. */
    private static void count(
            GameTestHelper helper, ServerPlayer player, BenchMenu menu, Item item, int wanted) {
        int found = menu.getCarried().is(item) ? menu.getCarried().getCount() : 0;
        found += player.getInventory().countItem(item);
        for (int i = 0; i < BenchMenu.OWN_SLOTS; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            found += stack.is(item) ? stack.getCount() : 0;
        }
        for (ItemEntity entity : dropped(player)) {
            found +=
                    entity.isAlive() && entity.getItem().is(item) ? entity.getItem().getCount() : 0;
        }
        helper.assertTrue(found == wanted, item + ": " + found + " instead of " + wanted);
    }
}
