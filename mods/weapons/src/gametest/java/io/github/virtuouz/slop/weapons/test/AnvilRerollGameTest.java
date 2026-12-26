package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public final class AnvilRerollGameTest implements FabricGameTest {
    private static final BlockPos ANVIL = new BlockPos(1, 2, 1);
    private static final int RESULT = AnvilMenu.RESULT_SLOT;

    @GameTest(template = EMPTY_STRUCTURE)
    public void theResultIsUnknownUntilTaken(GameTestHelper helper) {
        withPlayer(
                helper,
                (player, menu) -> {
                    ItemStack hammer = hammer(player);
                    hammer.setDamageValue(7);
                    put(menu, hammer, shards(20));
                    ItemStack preview = menu.getSlot(RESULT).getItem();
                    helper.assertTrue(preview.has(WeaponComponent.PREVIEW), "No offer");
                    WeaponData shown = Weapons.data(preview);
                    helper.assertTrue(
                            shown.rarity().isEmpty() && shown.effects().isEmpty(),
                            "The preview reveals: " + shown);
                    helper.assertTrue(
                            preview.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().isEmpty(),
                            "The preview shows numbers");
                    helper.assertTrue(menu.getCost() == 10, "Cost " + menu.getCost());
                    helper.assertTrue(tooltip(player, preview).contains("reroll"), "No ???");

                    // Out and back in: the same stand-in, and nothing was paid or rolled.
                    ItemStack first = preview.copy();
                    for (int i = 0; i < 20; i++) {
                        menu.clicked(0, 0, ClickType.PICKUP, player);
                        helper.assertTrue(menu.getSlot(RESULT).getItem().isEmpty(), "Stays");
                        menu.clicked(0, 0, ClickType.PICKUP, player);
                        helper.assertTrue(
                                ItemStack.matches(first, menu.getSlot(RESULT).getItem()),
                                "A different preview");
                    }
                    helper.assertTrue(
                            ItemStack.matches(hammer, menu.getSlot(0).getItem()), "Input changed");

                    menu.clicked(RESULT, 0, ClickType.PICKUP, player);
                    ItemStack rolled = menu.getCarried();
                    check(helper, player, hammer, rolled);
                    helper.assertTrue(rolled.getDamageValue() == 7, "Damage changed");
                    helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "Weapon copied");
                    helper.assertTrue(menu.getSlot(1).getItem().getCount() == 12, "Shards");
                    helper.assertTrue(player.experienceLevel == 90, "Levels");
                    helper.assertTrue(menu.getSlot(RESULT).getItem().isEmpty(), "A second one");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void thePriceNeverRisesAndTheRollFollowsTheData(GameTestHelper helper) {
        withPlayer(
                helper,
                (player, menu) -> {
                    ItemStack weapon = hammer(player);
                    // As left by repairs before this rule, far beyond "Too Expensive".
                    weapon.set(DataComponents.REPAIR_COST, 1000);
                    Set<ResourceLocation> rarities = new HashSet<>();
                    var registries = player.registryAccess();
                    for (int i = 0; i < 200; i++) {
                        player.experienceLevel = 100;
                        put(menu, weapon, shards(8));
                        helper.assertTrue(menu.getCost() == 10, "Cost " + menu.getCost());
                        menu.clicked(RESULT, 0, ClickType.PICKUP, player);
                        ItemStack rolled = menu.getCarried().copy();
                        menu.setCarried(ItemStack.EMPTY);
                        check(helper, player, weapon, rolled);
                        helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "Shards left");
                        helper.assertTrue(player.experienceLevel == 90, "Levels");
                        helper.assertTrue(
                                rolled.getOrDefault(DataComponents.REPAIR_COST, 0) == 0,
                                "Repair cost");
                        WeaponData data = Weapons.data(rolled);
                        ResourceLocation rarity = data.rarity().orElseThrow();
                        rarities.add(rarity);
                        int effects =
                                WeaponRegistries.get(registries, WeaponRegistries.RARITIES, rarity)
                                        .orElseThrow()
                                        .effects();
                        helper.assertTrue(
                                data.effects().size() == effects,
                                rarity + " with " + data.effects());
                        double shares =
                                0.06
                                        + data.effects().stream()
                                                .mapToDouble(RolledEffect::share)
                                                .sum();
                        helper.assertTrue(shares <= 0.4 + 1e-9, "Shares " + shares);
                        weapon = rolled;
                    }
                    helper.assertTrue(rarities.size() >= 4, "Rarities " + rarities);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shiftClickRollsOnlyWhenTheWeaponMoves(GameTestHelper helper) {
        withPlayer(
                helper,
                (player, menu) -> {
                    ItemStack hammer = hammer(player);
                    put(menu, hammer, shards(9));
                    var inventory = player.getInventory();
                    for (int i = 0; i < 36; i++) {
                        inventory.setItem(i, new ItemStack(Items.DIRT, 64));
                    }
                    ItemStack preview = menu.getSlot(RESULT).getItem().copy();
                    menu.clicked(RESULT, 0, ClickType.QUICK_MOVE, player);
                    // Without the check before mayPickup, too.
                    menu.quickMoveStack(player, RESULT);
                    helper.assertTrue(
                            ItemStack.matches(preview, menu.getSlot(RESULT).getItem()),
                            "A full inventory let the preview be rolled");
                    helper.assertTrue(player.experienceLevel == 100, "Paid without a weapon");
                    helper.assertTrue(menu.getSlot(1).getItem().getCount() == 9, "Shards");

                    inventory.setItem(20, ItemStack.EMPTY);
                    menu.clicked(RESULT, 0, ClickType.QUICK_MOVE, player);
                    check(helper, player, hammer, inventory.getItem(20));
                    helper.assertTrue(count(player, WeaponItems.HAMMER) == 1, "Copied or lost");
                    helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "Weapon still there");
                    helper.assertTrue(menu.getSlot(1).getItem().getCount() == 1, "Shards");
                    helper.assertTrue(player.experienceLevel == 90, "Levels");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hotbarKeyAndDropKeyRollToo(GameTestHelper helper) {
        withPlayer(
                helper,
                (player, menu) -> {
                    ItemStack hammer = hammer(player);
                    put(menu, hammer, shards(16));
                    menu.clicked(RESULT, 3, ClickType.SWAP, player);
                    check(helper, player, hammer, player.getInventory().getItem(3));
                    helper.assertTrue(menu.getSlot(1).getItem().getCount() == 8, "Shards");

                    menu.getSlot(0).set(hammer.copy());
                    menu.clicked(RESULT, 0, ClickType.THROW, player);
                    List<ItemStack> dropped = dropped(player);
                    helper.assertTrue(dropped.size() == 1, "Dropped " + dropped);
                    check(helper, player, hammer, dropped.getFirst());
                    helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "Shards left");
                    helper.assertTrue(player.experienceLevel == 80, "Levels");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void refusals(GameTestHelper helper) {
        withPlayer(
                helper,
                (player, menu) -> {
                    ItemStack hammer = hammer(player);
                    put(menu, hammer, shards(7));
                    helper.assertTrue(menu.getSlot(RESULT).getItem().isEmpty(), "Too few");
                    put(menu, hammer, new ItemStack(Items.DIAMOND, 8));
                    helper.assertTrue(menu.getSlot(RESULT).getItem().isEmpty(), "Diamonds");
                    // A vanilla sword gets its first roll here, a tool none.
                    put(menu, new ItemStack(Items.DIAMOND_PICKAXE), shards(8));
                    helper.assertTrue(menu.getSlot(RESULT).getItem().isEmpty(), "A tool");

                    ItemStack named = hammer.copy();
                    WeaponData data = Weapons.data(named);
                    named.set(
                            WeaponComponent.TYPE,
                            WeaponComponent.of(
                                    new WeaponData(
                                            data.score().orElseThrow(),
                                            data.rarity(),
                                            data.material(),
                                            data.blade(),
                                            data.handle(),
                                            data.effects(),
                                            data.gems(),
                                            Optional.of(id("gravemaker")),
                                            data.version())));
                    put(menu, named, shards(8));
                    helper.assertTrue(menu.getSlot(RESULT).getItem().isEmpty(), "Named");

                    put(menu, hammer, shards(8));
                    player.experienceLevel = 9;
                    for (ClickType type :
                            List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.THROW)) {
                        menu.clicked(RESULT, 0, type, player);
                    }
                    menu.quickMoveStack(player, RESULT);
                    helper.assertTrue(
                            menu.getSlot(RESULT).getItem().has(WeaponComponent.PREVIEW)
                                    && menu.getCarried().isEmpty()
                                    && menu.getSlot(1).getItem().getCount() == 8
                                    && player.experienceLevel == 9,
                            "Taken without the levels");

                    WeaponConfig before = WeaponConfig.file().get();
                    try {
                        WeaponConfig.file().save(new WeaponConfig(1, 0.4, 3, 0));
                        player.experienceLevel = 0;
                        put(menu, hammer, shards(8));
                        menu.clicked(RESULT, 0, ClickType.PICKUP, player);
                        check(helper, player, hammer, menu.getCarried());
                        helper.assertTrue(menu.getSlot(1).getItem().getCount() == 5, "Price");
                    } finally {
                        WeaponConfig.file().save(before);
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void closingAndABrokenAnvilGiveEverythingBack(GameTestHelper helper) {
        withPlayer(
                helper,
                (player, menu) -> {
                    ItemStack hammer = hammer(player);
                    put(menu, hammer, shards(8));
                    // A second player at the same anvil has their own slots.
                    ServerPlayer other = mock(helper);
                    try {
                        AnvilMenu second = menu(helper, other);
                        ItemStack sword = new ItemStack(WeaponItems.SWORD);
                        put(second, sword, shards(8));
                        second.clicked(RESULT, 0, ClickType.PICKUP, other);
                        helper.assertTrue(
                                second.getCarried().is(WeaponItems.SWORD), "Their own result");
                        helper.assertTrue(
                                ItemStack.matches(hammer, menu.getSlot(0).getItem())
                                        && menu.getSlot(1).getItem().getCount() == 8,
                                "The other player's take changed this one's");
                        second.removed(other);
                        helper.assertTrue(count(other, WeaponItems.SWORD) == 1, "Carried sword");
                    } finally {
                        leave(helper, other);
                    }

                    helper.setBlock(ANVIL, Blocks.AIR);
                    helper.assertFalse(menu.stillValid(player), "Anvil gone, menu open");
                    menu.removed(player);
                    helper.assertTrue(
                            count(player, WeaponItems.HAMMER) == 1
                                    && count(player, Items.AMETHYST_SHARD) == 8,
                            "Lost on closing");
                    helper.assertTrue(
                            player.getInventory().items.stream()
                                    .anyMatch(stack -> ItemStack.matches(stack, hammer)),
                            "Changed without paying");

                    player.getInventory().clearContent();
                    for (int i = 0; i < 36; i++) {
                        player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
                    }
                    helper.setBlock(ANVIL, Blocks.ANVIL);
                    AnvilMenu again = menu(helper, player);
                    put(again, hammer, shards(8));
                    again.removed(player);
                    List<ItemStack> dropped = dropped(player);
                    helper.assertTrue(
                            dropped.stream().anyMatch(stack -> ItemStack.matches(stack, hammer))
                                    && dropped.stream()
                                            .anyMatch(stack -> stack.is(Items.AMETHYST_SHARD)),
                            "A full inventory: " + dropped);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void renamingAndRepairsStillWork(GameTestHelper helper) {
        withPlayer(
                helper,
                (player, menu) -> {
                    ItemStack hammer = hammer(player);
                    put(menu, hammer, shards(8));
                    menu.setItemName("Skull Knocker");
                    helper.assertTrue(menu.getCost() == 11, "Cost " + menu.getCost());
                    menu.clicked(RESULT, 0, ClickType.PICKUP, player);
                    ItemStack rolled = menu.getCarried().copy();
                    menu.setCarried(ItemStack.EMPTY);
                    helper.assertTrue(
                            rolled.getHoverName().getString().equals("Skull Knocker")
                                    && Weapons.data(rolled).rarity().isPresent(),
                            "Rename with re-roll: " + rolled);
                    helper.assertTrue(player.experienceLevel == 89, "Levels");

                    // Renaming alone, and repairing, cost the same every time.
                    for (int i = 0; i < 8; i++) {
                        rolled.setDamageValue(100);
                        put(menu, rolled, new ItemStack(Items.BONE, 2));
                        menu.setItemName("Name " + i);
                        helper.assertTrue(menu.getCost() == 2, "Repair cost " + menu.getCost());
                        ItemStack repaired = menu.getSlot(RESULT).getItem();
                        helper.assertTrue(
                                repaired.getDamageValue() == 0
                                        && Weapons.data(repaired).equals(Weapons.data(rolled)),
                                "Repair: " + repaired);
                        menu.clicked(RESULT, 0, ClickType.PICKUP, player);
                        rolled = menu.getCarried().copy();
                        menu.setCarried(ItemStack.EMPTY);
                    }
                    put(menu, rolled, ItemStack.EMPTY);
                    menu.setItemName("Alone");
                    helper.assertTrue(menu.getCost() == 1, "Rename " + menu.getCost());

                    // Vanilla items keep vanilla's rules.
                    ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
                    pickaxe.setDamageValue(100);
                    pickaxe.set(DataComponents.REPAIR_COST, 7);
                    put(menu, pickaxe, new ItemStack(Items.IRON_INGOT, 2));
                    helper.assertTrue(menu.getCost() >= 9, "Vanilla cost " + menu.getCost());
                    helper.assertTrue(
                            menu.getSlot(RESULT).getItem().get(DataComponents.REPAIR_COST) == 15,
                            "Vanilla's rising cost");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gemsThatDoNotFitAreAnnouncedAndBreak(GameTestHelper helper) {
        withPlayer(
                helper,
                (player, menu) -> {
                    ItemStack hammer = hammer(player);
                    WeaponData data = Weapons.data(hammer);
                    hammer.set(
                            WeaponComponent.TYPE,
                            WeaponComponent.of(
                                    new WeaponData(
                                            data.score().orElseThrow(),
                                            Optional.of(id("legendary")),
                                            data.material(),
                                            data.blade(),
                                            data.handle(),
                                            List.of(),
                                            List.of(id("first"), id("second")),
                                            Optional.empty(),
                                            data.version())));
                    var registries = player.registryAccess();
                    for (int i = 0; i < 200; i++) {
                        player.experienceLevel = 100;
                        put(menu, hammer, shards(8));
                        String lines = tooltip(player, menu.getSlot(RESULT).getItem());
                        helper.assertTrue(
                                lines.contains("reroll.gems") && lines.contains("second"),
                                "No warning: " + lines);
                        menu.clicked(RESULT, 0, ClickType.PICKUP, player);
                        WeaponData rolled = Weapons.data(menu.getCarried());
                        menu.setCarried(ItemStack.EMPTY);
                        int slots =
                                WeaponRegistries.get(
                                                registries,
                                                WeaponRegistries.RARITIES,
                                                rolled.rarity().orElseThrow())
                                        .orElseThrow()
                                        .gems();
                        helper.assertTrue(
                                rolled.gems()
                                        .equals(
                                                List.of(id("first"), id("second"))
                                                        .subList(0, Math.min(2, slots))),
                                "Gems " + rolled.gems() + " in " + slots);
                    }
                });
    }

    /** Tier, score, type, parts and material stayed, and it was rolled. */
    private static void check(
            GameTestHelper helper, ServerPlayer player, ItemStack before, ItemStack after) {
        WeaponData old = Weapons.data(before);
        WeaponData data = Weapons.data(after);
        helper.assertTrue(
                after.is(before.getItem())
                        && after.getCount() == 1
                        && !after.has(WeaponComponent.PREVIEW)
                        && data.score().equals(old.score())
                        && data.base().equals(old.base())
                        && data.rarity().isPresent()
                        && data.blade().equals(old.blade())
                        && data.handle().equals(old.handle())
                        && data.material().equals(old.material()),
                "Re-rolled " + old + " into " + data);
        // Its numbers are those of any weapon with this data.
        ItemStack fresh = after.copy();
        fresh.remove(DataComponents.ATTRIBUTE_MODIFIERS);
        Weapons.refresh(fresh, player.registryAccess());
        helper.assertTrue(ItemStack.matches(fresh, after), "Numbers aren't up to date");
    }

    private static ItemStack hammer(ServerPlayer player) {
        ItemStack hammer = new ItemStack(WeaponItems.HAMMER);
        hammer.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.72,
                                Optional.of(id("common")),
                                Optional.of(id("bone")),
                                Optional.of(id("maul_head")),
                                Optional.of(id("long_handle")),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                1)));
        Weapons.refresh(hammer, player.registryAccess());
        return hammer;
    }

    private static ItemStack shards(int count) {
        return new ItemStack(Items.AMETHYST_SHARD, count);
    }

    private static void put(AnvilMenu menu, ItemStack left, ItemStack right) {
        menu.getSlot(1).set(ItemStack.EMPTY);
        menu.getSlot(0).set(left.copy());
        menu.getSlot(1).set(right.copy());
    }

    private static String tooltip(ServerPlayer player, ItemStack stack) {
        return stack.getTooltipLines(
                        Item.TooltipContext.of(player.level()), player, TooltipFlag.NORMAL)
                .toString();
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static List<ItemStack> dropped(ServerPlayer player) {
        return player
                .level()
                .getEntitiesOfClass(ItemEntity.class, new AABB(player.blockPosition()).inflate(4))
                .stream()
                .map(ItemEntity::getItem)
                .toList();
    }

    @SuppressWarnings("removal")
    private static ServerPlayer mock(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.experienceLevel = 100;
        BlockPos at = helper.absolutePos(ANVIL.above());
        player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return player;
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static AnvilMenu menu(GameTestHelper helper, ServerPlayer player) {
        return new AnvilMenu(
                1,
                player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(ANVIL)));
    }

    /** A survival player at an anvil, removed again with what they dropped. */
    private static void withPlayer(
            GameTestHelper helper, BiConsumer<ServerPlayer, AnvilMenu> test) {
        helper.setBlock(ANVIL.below(), Blocks.STONE);
        helper.setBlock(ANVIL, Blocks.ANVIL);
        ServerPlayer player = mock(helper);
        try {
            test.accept(player, menu(helper, player));
        } finally {
            helper.getLevel()
                    .getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4))
                    .forEach(ItemEntity::discard);
            leave(helper, player);
        }
        helper.succeed();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }
}
