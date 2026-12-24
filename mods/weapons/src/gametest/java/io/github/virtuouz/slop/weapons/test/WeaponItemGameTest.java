package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.weapons.api.score.PowerCurve;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;

public final class WeaponItemGameTest implements FabricGameTest {
    private static final double CLOSE = 1e-6;

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTheBrokenTestFileIsSkipped(GameTestHelper helper) {
        List<String> problems = WeaponRegistries.problems(helper.getLevel().registryAccess());
        helper.assertTrue(problems.size() == 1, "Expected one problem: " + problems);
        String problem = problems.getFirst();
        helper.assertTrue(
                problem.startsWith("data/slop_weapons_test/slop_weapons/part/broken.json")
                        && problem.contains("speed_factr"),
                "Should name file and field: " + problem);
        helper.assertTrue(
                WeaponRegistries.curve(helper.getLevel().registryAccess())
                        .equals(PowerCurve.DEFAULT),
                "The shipped curve should be the plan's");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vanillaShowsDamageSpeedAndReach(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    check(helper, player, WeaponItems.SWORD, data(0.5, null, null), 8, 1.6, 3);
                    check(helper, player, WeaponItems.DAGGER, data(0.5, null, null), 5.76, 2, 3);
                    check(helper, player, WeaponItems.HAMMER, data(0.5, null, null), 17.6, .8, 3);
                    // The long handle costs 6% and reaches half a block further.
                    check(
                            helper,
                            player,
                            WeaponItems.HAMMER,
                            data(0.72, "long_handle", null),
                            16.32 * 0.94 * 1.1 / 0.8,
                            0.8,
                            3.5);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aPlainGiveMakesATierOneWeapon(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    check(helper, player, WeaponItems.SWORD, null, 5, 1.6, 3);
                    command(helper, player, "clear @s");
                    command(
                            helper,
                            player,
                            "give @s slop_weapons:hammer[slop_weapons:weapon={score:0.5d,"
                                    + "material:\"slop_weapons:bone\"}]");
                    ItemStack given = player.getInventory().getItem(0);
                    Weapons.refresh(given, player.registryAccess());
                    helper.assertTrue(Weapons.data(given).score() == 0.5, "Score of /give");
                    helper.assertTrue(given.getMaxDamage() == 900, "Bone's durability");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void changedBalanceDataUpdatesExistingItems(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack sword = weapon(WeaponItems.SWORD, data(0.5, null, null));
        Weapons.refresh(sword, registries);
        near(helper, 8, damage(sword), "Damage");

        WeaponConfig before = WeaponConfig.file().get();
        try {
            WeaponConfig.file().save(new WeaponConfig(2, before.maxShare()));
            Weapons.refresh(sword, registries);
            near(helper, 16, damage(sword), "Damage with power_scale 2");
        } finally {
            WeaponConfig.file().save(before);
        }
        Weapons.refresh(sword, registries);
        near(helper, 8, damage(sword), "Damage after changing back");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void unknownIdsKeepTheItem(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        WeaponData unknown =
                new WeaponData(
                        0.5,
                        Optional.of(id("gone")),
                        Optional.of(id("gone")),
                        Optional.of(id("gone")),
                        Optional.of(id("gone")),
                        List.of(new WeaponData.Effect(id("gone"), 0.3)),
                        List.of(id("gone")),
                        Optional.of(id("gone")),
                        1);
        ItemStack sword = weapon(WeaponItems.SWORD, unknown);
        ItemStack loaded = ItemStack.parse(registries, sword.save(registries)).orElseThrow();
        Weapons.refresh(loaded, registries);
        helper.assertTrue(Weapons.data(loaded).equals(unknown), "Everything rolled is kept");
        near(helper, 8, damage(loaded), "Unknown names change nothing");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBrokenComponentBecomesTierOne(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (double score : new double[] {Double.NaN, -1, 2}) {
            CompoundTag saved =
                    (CompoundTag)
                            weapon(WeaponItems.HAMMER, data(0.9, null, null)).save(registries);
            CompoundTag component =
                    saved.getCompound("components").getCompound("slop_weapons:weapon");
            component.putDouble("score", score);
            ItemStack loaded = ItemStack.parse(registries, saved).orElseThrow();
            Weapons.refresh(loaded, registries);
            near(helper, 8 * 1.1 / 0.8, damage(loaded), "Tier I damage for score " + score);
            CompoundTag again = (CompoundTag) loaded.save(registries);
            helper.assertTrue(
                    again.getCompound("components")
                            .getCompound("slop_weapons:weapon")
                            .toString()
                            // As text, because NaN doesn't equal itself.
                            .equals(component.toString()),
                    "The broken data is kept as it was for score " + score);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noEnchantments(GameTestHelper helper) {
        var sharpness =
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SHARPNESS);
        ItemStack book =
                EnchantedBookItem.createForEnchantment(new EnchantmentInstance(sharpness, 3));
        withPlayer(
                helper,
                player -> {
                    for (Item item :
                            List.of(WeaponItems.SWORD, WeaponItems.DAGGER, WeaponItems.HAMMER)) {
                        ItemStack stack = weapon(item, data(0.5, null, "bone"));
                        helper.assertFalse(stack.isEnchantable(), "Enchanting table");
                        helper.assertFalse(sharpness.value().canEnchant(stack), "In a tag");

                        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                        command(helper, player, "enchant @s minecraft:sharpness 1");
                        helper.assertFalse(
                                player.getMainHandItem().isEnchanted(), "/enchant worked");

                        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
                            player.setGameMode(mode);
                            helper.assertTrue(
                                    anvil(player, stack, book).isEmpty(), "Anvil " + mode);
                            ItemStack enchanted = stack.copy();
                            enchanted.enchant(sharpness, 1);
                            helper.assertTrue(
                                    anvil(player, stack, enchanted).isEmpty(),
                                    "Anvil with an enchanted weapon " + mode);
                        }

                        ItemStack forced = stack.copy();
                        forced.enchant(sharpness, 5);
                        Weapons.refresh(forced, player.registryAccess());
                        helper.assertFalse(forced.isEnchanted(), "Forced enchantment stays");
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void atZeroDurabilityItIsBrokenNotGone(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    player.setGameMode(GameType.SURVIVAL);
                    ItemStack hammer = weapon(WeaponItems.HAMMER, data(0.5, "long_handle", "bone"));
                    Weapons.refresh(hammer, player.registryAccess());
                    player.setItemInHand(InteractionHand.MAIN_HAND, hammer);
                    Zombie target = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
                    hammer.postHurtEnemy(target, player);
                    helper.assertTrue(hammer.getDamageValue() == 1, "A hit wears it");
                    hammer.hurtAndBreak(5000, player, EquipmentSlot.MAINHAND);
                    hammer.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);

                    helper.assertTrue(player.getMainHandItem() == hammer, "Still there");
                    helper.assertTrue(hammer.getCount() == 1, "Gone");
                    helper.assertTrue(Weapons.isBroken(hammer), "Not broken");
                    near(helper, 1, damage(hammer), "Damage of a broken weapon");
                    near(helper, 0, sum(hammer, Attributes.ENTITY_INTERACTION_RANGE), "Reach");

                    var grid = CraftingInput.of(2, 1, List.of(hammer, hammer.copy()));
                    helper.assertTrue(
                            helper.getLevel()
                                    .getRecipeManager()
                                    .getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel())
                                    .isEmpty(),
                            "Combining in the grid would lose the roll");

                    helper.assertTrue(
                            anvil(player, hammer, new ItemStack(Items.IRON_INGOT)).isEmpty(),
                            "Iron repairs a bone hammer");
                    ItemStack repaired = anvil(player, hammer, new ItemStack(Items.BONE, 4));
                    helper.assertTrue(
                            !repaired.isEmpty() && repaired.getDamageValue() < 900,
                            "Bone should repair it");
                    Weapons.refresh(repaired, player.registryAccess());
                    near(helper, 12.8 * 0.94 * 1.1 / 0.8, damage(repaired), "Repaired");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aHammerBlocksTheOffHand(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    player.setGameMode(GameType.SURVIVAL);
                    ItemStack shield = new ItemStack(Items.SHIELD);
                    player.setItemInHand(InteractionHand.OFF_HAND, shield);

                    player.setItemInHand(
                            InteractionHand.MAIN_HAND, new ItemStack(WeaponItems.HAMMER));
                    use(player, shield);
                    helper.assertFalse(player.isUsingItem(), "Shield raised with a hammer");
                    helper.assertTrue(
                            UseItemCallback.EVENT
                                    .invoker()
                                    .interact(player, player.level(), InteractionHand.OFF_HAND)
                                    .getResult()
                                    .equals(net.minecraft.world.InteractionResult.FAIL),
                            "Off hand use");

                    player.setItemInHand(
                            InteractionHand.MAIN_HAND, new ItemStack(WeaponItems.SWORD));
                    use(player, shield);
                    helper.assertTrue(player.isUsingItem(), "A sword leaves the off hand free");

                    ItemStack hammer = new ItemStack(WeaponItems.HAMMER);
                    player.setItemInHand(InteractionHand.MAIN_HAND, hammer);
                    hammer.inventoryTick(player.level(), player, 0, true);
                    helper.assertFalse(player.isUsingItem(), "Drawing the hammer lowers it");
                    helper.assertTrue(player.getOffhandItem() == shield, "Shield stays");

                    Zombie holder = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
                    holder.setItemInHand(
                            InteractionHand.MAIN_HAND, new ItemStack(WeaponItems.HAMMER));
                    holder.setItemInHand(
                            InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                    holder.hurt(holder.damageSources().generic(), 1000);
                    helper.assertTrue(holder.isDeadOrDying(), "The totem saved it");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theTooltipShowsTierAndRarity(GameTestHelper helper) {
        WeaponData rare =
                new WeaponData(
                        0.72,
                        Optional.of(id("rare")),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        List.of(new WeaponData.Effect(id("gone"), 0.1)),
                        List.of(),
                        Optional.empty(),
                        1);
        String lines =
                weapon(WeaponItems.HAMMER, rare)
                        .getTooltipLines(
                                Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
                        .toString();
        for (String part :
                List.of(
                        "tooltip.slop_weapons.tier",
                        "IV",
                        "rarity.slop_weapons.rare",
                        "tooltip.slop_weapons.two_handed",
                        "tooltip.slop_weapons.unknown.effect")) {
            helper.assertTrue(lines.contains(part), part + " is missing: " + lines);
        }
        helper.succeed();
    }

    private static void use(ServerPlayer player, ItemStack stack) {
        player.gameMode.useItem(player, player.level(), stack, InteractionHand.OFF_HAND);
    }

    /** Runs the test with a player who is removed again. */
    @SuppressWarnings("removal")
    private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> test) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            test.accept(player);
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** What vanilla itself says a player holding the weapon has, after its own ticks. */
    private static void check(
            GameTestHelper helper,
            ServerPlayer player,
            Item item,
            WeaponData data,
            double damage,
            double speed,
            double reach) {
        player.setGameMode(GameType.SURVIVAL);
        ItemStack stack = data == null ? new ItemStack(item) : weapon(item, data);
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.doTick();
        player.doTick();
        near(helper, damage, player.getAttributeValue(Attributes.ATTACK_DAMAGE), item + " damage");
        near(helper, speed, player.getAttributeValue(Attributes.ATTACK_SPEED), item + " speed");
        near(
                helper,
                reach,
                player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE),
                item + " reach");
    }

    private static ItemStack anvil(ServerPlayer player, ItemStack left, ItemStack right) {
        player.experienceLevel = 100;
        AnvilMenu menu = new AnvilMenu(0, player.getInventory());
        menu.getSlot(0).set(left.copy());
        menu.getSlot(1).set(right.copy());
        menu.createResult();
        return menu.getSlot(2).getItem().copy();
    }

    private static void command(GameTestHelper helper, ServerPlayer player, String command) {
        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        player.createCommandSourceStack().withPermission(4), command);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static WeaponData data(double score, String handle, String material) {
        return new WeaponData(
                score,
                Optional.empty(),
                Optional.ofNullable(material).map(WeaponItemGameTest::id),
                Optional.empty(),
                Optional.ofNullable(handle).map(WeaponItemGameTest::id),
                List.of(),
                List.of(),
                Optional.empty(),
                1);
    }

    private static ItemStack weapon(Item item, WeaponData data) {
        ItemStack stack = new ItemStack(item);
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        return stack;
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
