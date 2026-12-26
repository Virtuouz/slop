package io.github.virtuouz.slop.weapons.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.weapons.impl.OtherKinds;
import io.github.virtuouz.slop.weapons.impl.OtherWeapons;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Vanilla's weapons roll where they are made, once, and nothing else of them changes. */
// The mock server player is what menus need.
@SuppressWarnings("removal")
public final class OtherWeaponGameTest implements FabricGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyMeleeWeaponsCanRoll(GameTestHelper helper) {
        for (var item : List.of(Items.WOODEN_SWORD, Items.DIAMOND_AXE, Items.MACE)) {
            helper.assertTrue(OtherKinds.canRoll(new ItemStack(item)), "No roll: " + item);
        }
        for (var item :
                List.of(
                        Items.DIAMOND_PICKAXE,
                        Items.IRON_SHOVEL,
                        Items.IRON_HOE,
                        Items.BOW,
                        Items.CROSSBOW,
                        Items.TRIDENT,
                        Items.STICK,
                        WeaponItems.SWORD)) {
            helper.assertFalse(OtherKinds.canRoll(new ItemStack(item)), "Rolls: " + item);
        }
        // What another mod's weapon looks like to us: one of a kind, with attack damage.
        ItemStack club = new ItemStack(Items.STICK);
        club.set(DataComponents.MAX_STACK_SIZE, 1);
        club.set(
                DataComponents.ATTRIBUTE_MODIFIERS,
                Items.DIAMOND_SWORD.components().get(DataComponents.ATTRIBUTE_MODIFIERS));
        helper.assertTrue(OtherKinds.canRoll(club), "A club of another mod");

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        for (String left : List.of("minecraft", "minecraft:iron_sword")) {
            helper.assertFalse(OtherKinds.canRoll(sword, List.of(left)), "Not left out: " + left);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aChestDrawsOnceAndChangesNothingElse(GameTestHelper helper) {
        with(
                1,
                () -> {
                    ItemStack found = chest(helper, "vanilla_chest");
                    helper.assertTrue(Weapons.isRolled(found), "No roll: " + found);
                    ItemStack rest = found.copy();
                    rest.remove(DataComponents.CUSTOM_DATA);
                    helper.assertTrue(
                            ItemStack.matches(rest, new ItemStack(Items.DIAMOND_SWORD)),
                            "Something else changed: " + found.getComponentsPatch());
                    // Moving and saving it draws nothing.
                    ItemStack saved =
                            ItemStack.parseOptional(
                                    helper.getLevel().registryAccess(),
                                    (net.minecraft.nbt.CompoundTag)
                                            found.save(helper.getLevel().registryAccess()));
                    helper.assertTrue(ItemStack.matches(found, saved), "Saving changed it");
                    for (ItemStack block : table(helper, "vanilla_block", null)) {
                        helper.assertFalse(Weapons.isRolled(block), "A block's drop rolled");
                    }
                });
        with(
                0,
                () ->
                        helper.assertTrue(
                                ItemStack.matches(
                                        chest(helper, "vanilla_chest"),
                                        new ItemStack(Items.DIAMOND_SWORD)),
                                "A miss left a mark"));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void craftingDrawsOnlyWhenTakenAndAtMostRare(GameTestHelper helper) {
        with(
                1,
                () ->
                        withPlayer(
                                helper,
                                player -> {
                                    CraftingMenu menu = grid(helper, player);
                                    ItemStack plain = new ItemStack(Items.WOODEN_SWORD);
                                    for (int i = 0; i < 40; i++) {
                                        sword(menu);
                                        helper.assertTrue(
                                                ItemStack.matches(plain, menu.getSlot(0).getItem()),
                                                "Marked in the grid");
                                        ClickType click =
                                                i % 2 == 0
                                                        ? ClickType.PICKUP
                                                        : ClickType.QUICK_MOVE;
                                        menu.clicked(0, 0, click, player);
                                        ItemStack taken =
                                                i % 2 == 0
                                                        ? menu.getCarried()
                                                        : find(player, Items.WOODEN_SWORD);
                                        helper.assertTrue(Weapons.isRolled(taken), "No roll " + i);
                                        String rarity =
                                                Weapons.data(taken)
                                                        .rarity()
                                                        .orElseThrow()
                                                        .getPath();
                                        helper.assertTrue(
                                                List.of("common", "uncommon", "rare")
                                                        .contains(rarity),
                                                "Crafted " + rarity);
                                        menu.setCarried(ItemStack.EMPTY);
                                        player.getInventory().clearContent();
                                    }

                                    // No room: it stays where it is and nothing is drawn.
                                    for (int i = 0; i < 36; i++) {
                                        player.getInventory()
                                                .setItem(i, new ItemStack(Items.DIRT, 64));
                                    }
                                    sword(menu);
                                    menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
                                    helper.assertTrue(
                                            ItemStack.matches(plain, menu.getSlot(0).getItem()),
                                            "Drawn without being taken");
                                    player.getInventory().clearContent();

                                    // A repair makes nothing new, and keeps a roll from being lost.
                                    clear(menu);
                                    menu.getSlot(1).set(new ItemStack(Items.WOODEN_SWORD));
                                    menu.getSlot(2).set(new ItemStack(Items.WOODEN_SWORD));
                                    menu.clicked(0, 0, ClickType.PICKUP, player);
                                    helper.assertTrue(
                                            menu.getCarried().is(Items.WOODEN_SWORD)
                                                    && !Weapons.isRolled(menu.getCarried()),
                                            "A repair drew");
                                    menu.setCarried(ItemStack.EMPTY);
                                    clear(menu);
                                    menu.getSlot(1).set(chest(helper, "vanilla_chest"));
                                    menu.getSlot(2).set(new ItemStack(Items.DIAMOND_SWORD));
                                    helper.assertTrue(
                                            menu.getSlot(0).getItem().isEmpty(),
                                            "A rolled sword is combined away");
                                    clear(menu);
                                }));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCrafterDrawsAsItEjects(GameTestHelper helper) {
        helper.setBlock(
                AT,
                Blocks.CRAFTER
                        .defaultBlockState()
                        .setValue(
                                net.minecraft.world.level.block.state.properties
                                        .BlockStateProperties.ORIENTATION,
                                net.minecraft.core.FrontAndTop.fromFrontAndTop(
                                        Direction.EAST, Direction.UP)));
        helper.setBlock(AT.east(), Blocks.CHEST);
        CrafterBlockEntity crafter = helper.getBlockEntity(AT);
        crafter.setItem(0, new ItemStack(Items.IRON_INGOT));
        crafter.setItem(3, new ItemStack(Items.IRON_INGOT));
        crafter.setItem(6, new ItemStack(Items.STICK));
        with(
                1,
                () -> {
                    BlockPos at = helper.absolutePos(AT);
                    helper.getLevel()
                            .getBlockState(at)
                            .tick(helper.getLevel(), at, helper.getLevel().getRandom());
                });
        ChestBlockEntity chest = helper.getBlockEntity(AT.east());
        ItemStack made = chest.getItem(0);
        helper.assertTrue(made.is(Items.IRON_SWORD) && Weapons.isRolled(made), "Made " + made);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTradeDrawsAsItIsMade(GameTestHelper helper) {
        Mob villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, AT);
        var merchant = (net.minecraft.world.entity.npc.Villager) villager;
        merchant.getOffers().clear();
        merchant.getOffers()
                .add(
                        new MerchantOffer(
                                new ItemCost(Items.EMERALD),
                                new ItemStack(Items.IRON_SWORD),
                                99,
                                1,
                                0));
        with(
                1,
                () ->
                        withPlayer(
                                helper,
                                player -> {
                                    MerchantMenu menu =
                                            new MerchantMenu(1, player.getInventory(), merchant);
                                    for (ClickType click :
                                            List.of(ClickType.PICKUP, ClickType.QUICK_MOVE)) {
                                        menu.getSlot(0).set(new ItemStack(Items.EMERALD));
                                        menu.slotsChanged(null);
                                        helper.assertFalse(
                                                Weapons.isRolled(menu.getSlot(2).getItem()),
                                                "Drawn in the offer");
                                        menu.clicked(2, 0, click, player);
                                        ItemStack bought =
                                                click == ClickType.PICKUP
                                                        ? menu.getCarried()
                                                        : find(player, Items.IRON_SWORD);
                                        helper.assertTrue(Weapons.isRolled(bought), "" + click);
                                        menu.setCarried(ItemStack.EMPTY);
                                        player.getInventory().clearContent();
                                    }
                                    helper.assertFalse(
                                            Weapons.isRolled(
                                                    merchant.getOffers().getFirst().getResult()),
                                            "The offer itself rolled");
                                }));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mobsDrawOnlyWhatTheyCameWith(GameTestHelper helper) {
        with(
                1,
                () -> {
                    ItemStack own = drop(helper, 1);
                    helper.assertTrue(Weapons.isRolled(own), "Its own sword: " + own);
                    // What it picked up, as from a player, drops whole and never rolls.
                    ItemStack picked = drop(helper, 2);
                    helper.assertTrue(
                            picked.is(Items.IRON_SWORD) && !Weapons.isRolled(picked),
                            "A picked up sword: " + picked);
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theAnvilRollsAndSmithingAndGrindingKeepTheRoll(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SHARPNESS),
                3);
        sword.set(DataComponents.REPAIR_COST, 3);
        sword.setDamageValue(10);
        withPlayer(
                helper,
                player -> {
                    AnvilMenu anvil =
                            new AnvilMenu(
                                    1,
                                    player.getInventory(),
                                    ContainerLevelAccess.create(
                                            helper.getLevel(), helper.absolutePos(AT)));
                    anvil.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 8));
                    anvil.getSlot(0).set(sword.copy());
                    helper.assertFalse(
                            Weapons.isRolled(sword), "The anvil changed what was put in");
                    anvil.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
                    ItemStack rolled = anvil.getCarried();
                    helper.assertTrue(
                            Weapons.data(rolled).rarity().isPresent(), "No roll: " + rolled);
                    ItemStack rest = rolled.copy();
                    rest.remove(DataComponents.CUSTOM_DATA);
                    helper.assertTrue(ItemStack.matches(rest, sword), "Changed: " + rest);
                    anvil.setCarried(ItemStack.EMPTY);
                    // A legendary one takes a gem like ours do, and nothing else changes.
                    ItemStack legendary = sword.copy();
                    custom(legendary, "{rarity:'slop_weapons:legendary'}");
                    ItemStack gem = new ItemStack(GemItem.ITEM);
                    gem.set(
                            GemItem.GEM,
                            ResourceLocation.fromNamespaceAndPath("slop_weapons", "blood_debt"));
                    var refusal =
                            Rework.setGem(helper.getLevel().registryAccess(), legendary, gem, 0);
                    helper.assertTrue(refusal.isEmpty() && gem.isEmpty(), "Gem: " + refusal);
                    helper.assertTrue(Weapons.data(legendary).gems().size() == 1, "No gem");
                    var registries = helper.getLevel().registryAccess();
                    double diamond = Weapons.score(rolled, registries).orElseThrow();
                    WeaponData roll = Weapons.data(rolled);
                    double rolls = 3 * roll.effects().size() + 4 * roll.gems().size();
                    helper.assertTrue(
                            Math.abs(diamond - 100 * 7 / 6.0 - rolls) < 0.01,
                            "Diamond sword at " + diamond);

                    SmithingMenu smithing =
                            new SmithingMenu(
                                    1,
                                    player.getInventory(),
                                    ContainerLevelAccess.create(
                                            helper.getLevel(), helper.absolutePos(AT)));
                    smithing.getSlot(0)
                            .set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
                    smithing.getSlot(1).set(rolled.copy());
                    smithing.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
                    ItemStack upgraded = smithing.getSlot(3).getItem();
                    helper.assertTrue(
                            upgraded.is(Items.NETHERITE_SWORD)
                                    && Weapons.data(upgraded).equals(Weapons.data(rolled)),
                            "Upgrade: " + upgraded);
                    double netherite = Weapons.score(upgraded, registries).orElseThrow();
                    helper.assertTrue(
                            Math.abs(netherite - 100 * 8 / 6.0 - rolls) < 0.01,
                            "Netherite sword at " + netherite);
                    smithing.getSlot(1).set(ItemStack.EMPTY);

                    GrindstoneMenu grindstone =
                            new GrindstoneMenu(
                                    1,
                                    player.getInventory(),
                                    ContainerLevelAccess.create(
                                            helper.getLevel(), helper.absolutePos(AT)));
                    grindstone.getSlot(0).set(rolled.copy());
                    helper.assertTrue(
                            Weapons.isRolled(grindstone.getSlot(2).getItem()),
                            "Grinding lost the roll");
                    grindstone.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
                    grindstone.getSlot(1).set(rolled.copy());
                    helper.assertTrue(
                            grindstone.getSlot(2).getItem().isEmpty(), "The lower roll is lost");
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void statBoostsWorkWhileHeld(GameTestHelper helper) {
        ItemStack sword = chest(helper, "vanilla_sword");
        custom(sword, "{effects:[{id:'slop_weapons:vitality',share:0.1d}]}");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getInventory().setItem(player.getInventory().selected, sword);
        // Half of what a diamond weapon of ours gives.
        double expected = 0.1 * 11.2 / 0.35 * 0.5;
        helper.runAfterDelay(
                3,
                () -> {
                    double health = player.getAttributeValue(Attributes.MAX_HEALTH);
                    helper.assertTrue(Math.abs(health - 20 - expected) < 0.01, "Health " + health);
                    player.getInventory().setItem(player.getInventory().selected, ItemStack.EMPTY);
                });
        helper.runAfterDelay(
                6,
                () -> {
                    double health = player.getAttributeValue(Attributes.MAX_HEALTH);
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.assertTrue(health == 20, "Still " + health);
                    helper.succeed();
                });
    }

    private static void custom(ItemStack stack, String roll) {
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                stack,
                tag -> {
                    try {
                        tag.put("slop_weapons:roll", TagParser.parseTag(roll));
                    } catch (CommandSyntaxException e) {
                        throw new IllegalStateException(e);
                    }
                });
    }

    /** Runs with every chance at this, and puts the settings back. */
    private static void with(double chance, Runnable test) {
        WeaponConfig before = WeaponConfig.file().get();
        OtherWeapons other =
                new OtherWeapons(
                        true, chance, chance, chance, chance, chance, chance, "rare", 0.5,
                        List.of(), Map.of());
        try {
            WeaponConfig.file()
                    .save(
                            new WeaponConfig(
                                    before.powerScale(),
                                    before.maxShare(),
                                    before.gemsPerWeapon(),
                                    before.activeGems(),
                                    before.gemChests(),
                                    before.rerollMaterials(),
                                    before.rerollLevels(),
                                    other,
                                    before.foundEnchantLevels(),
                                    before.mixedMaterials()));
            test.run();
        } finally {
            WeaponConfig.file().save(before);
        }
    }

    private static List<ItemStack> table(GameTestHelper helper, String name, Mob subject) {
        ResourceKey<LootTable> key =
                ResourceKey.create(
                        Registries.LOOT_TABLE,
                        ResourceLocation.fromNamespaceAndPath("slop_weapons_test", name));
        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(key);
        LootParams.Builder params =
                new LootParams.Builder(helper.getLevel())
                        .withParameter(
                                LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(AT)));
        boolean block = name.endsWith("block");
        if (block) {
            params.withParameter(LootContextParams.BLOCK_STATE, Blocks.STONE.defaultBlockState())
                    .withParameter(LootContextParams.TOOL, ItemStack.EMPTY);
        }
        List<ItemStack> items = new ArrayList<>();
        table.getRandomItems(
                params.create(block ? LootContextParamSets.BLOCK : LootContextParamSets.CHEST),
                items::add);
        return items;
    }

    private static ItemStack chest(GameTestHelper helper, String name) {
        return table(helper, name, null).getFirst();
    }

    /** The sword a zombie drops that a player killed, given this drop chance. */
    private static ItemStack drop(GameTestHelper helper, float chance) {
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, AT);
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        zombie.setDropChance(EquipmentSlot.MAINHAND, chance);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            zombie.hurt(helper.getLevel().damageSources().playerAttack(player), 1000);
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        ItemStack found = ItemStack.EMPTY;
        for (ItemEntity item :
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, zombie.getBoundingBox().inflate(3))) {
            if (item.getItem().is(Items.IRON_SWORD)) {
                found = item.getItem();
            }
            item.discard();
        }
        return found;
    }

    private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> test) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.experienceLevel = 100;
        try {
            test.accept(player);
        } finally {
            player.containerMenu.setCarried(ItemStack.EMPTY);
            player.getInventory().clearContent();
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    private static CraftingMenu grid(GameTestHelper helper, ServerPlayer player) {
        helper.setBlock(AT, Blocks.CRAFTING_TABLE);
        return new CraftingMenu(
                1,
                player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(AT)));
    }

    private static void clear(CraftingMenu menu) {
        for (int i = 1; i <= 9; i++) {
            menu.getSlot(i).set(ItemStack.EMPTY);
        }
    }

    private static void sword(CraftingMenu menu) {
        clear(menu);
        menu.getSlot(1).set(new ItemStack(Items.OAK_PLANKS));
        menu.getSlot(4).set(new ItemStack(Items.OAK_PLANKS));
        menu.getSlot(7).set(new ItemStack(Items.STICK));
    }

    private static ItemStack find(ServerPlayer player, net.minecraft.world.item.Item item) {
        return player.getInventory().items.stream()
                .filter(stack -> stack.is(item))
                .findFirst()
                .orElse(ItemStack.EMPTY);
    }
}
