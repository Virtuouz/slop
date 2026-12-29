package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.impl.Enchanting;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Our weapons take enchantments, and lose none of them. */
public final class EnchantmentGameTest implements FabricGameTest {
    private static final double CLOSE = 1e-4;
    private static final List<Item> WEAPONS =
            List.of(WeaponItems.SWORD, WeaponItems.DAGGER, WeaponItems.HAMMER);

    @GameTest(template = EMPTY_STRUCTURE)
    public void theFittingOnesFit(GameTestHelper helper) {
        for (Item item : WEAPONS) {
            ItemStack stack = weapon(item);
            helper.assertTrue(stack.isEnchantable(), "Enchanting table");
            for (ResourceKey<Enchantment> key :
                    List.of(
                            Enchantments.SHARPNESS,
                            Enchantments.SMITE,
                            Enchantments.BANE_OF_ARTHROPODS,
                            Enchantments.FIRE_ASPECT,
                            Enchantments.KNOCKBACK,
                            Enchantments.LOOTING,
                            Enchantments.UNBREAKING,
                            Enchantments.MENDING,
                            Enchantments.VANISHING_CURSE)) {
                helper.assertTrue(fits(helper, stack, key), key.location() + " on " + item);
            }
            for (ResourceKey<Enchantment> key :
                    List.of(
                            Enchantments.SWEEPING_EDGE,
                            Enchantments.BREACH,
                            Enchantments.DENSITY,
                            Enchantments.WIND_BURST,
                            Enchantments.EFFICIENCY)) {
                helper.assertFalse(fits(helper, stack, key), key.location() + " on " + item);
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theEnchantingTableOffersThem(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    player.setGameMode(GameType.SURVIVAL);
                    for (Item item : WEAPONS) {
                        player.experienceLevel = 100;
                        EnchantmentMenu menu =
                                new EnchantmentMenu(
                                        1,
                                        player.getInventory(),
                                        ContainerLevelAccess.create(
                                                helper.getLevel(),
                                                helper.absolutePos(
                                                        new net.minecraft.core.BlockPos(1, 2, 1))));
                        menu.getSlot(0).set(weapon(item));
                        menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 64));
                        int button = menu.costs[2] > 0 ? 2 : 0;
                        helper.assertTrue(menu.clickMenuButton(player, button), "No offer");
                        ItemStack result = menu.getSlot(0).getItem();
                        helper.assertTrue(result.isEnchanted(), "Not enchanted");
                        helper.assertTrue(
                                Weapons.data(result).equals(Weapons.data(weapon(item))),
                                "The roll changed");
                        menu.getSlot(0).set(ItemStack.EMPTY);
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void commandAnvilBookAndTwoWeapons(GameTestHelper helper) {
        Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);
        ItemStack book =
                EnchantedBookItem.createForEnchantment(new EnchantmentInstance(sharpness, 3));
        withPlayer(
                helper,
                player -> {
                    player.setGameMode(GameType.SURVIVAL);
                    for (Item item : WEAPONS) {
                        player.setItemInHand(InteractionHand.MAIN_HAND, weapon(item));
                        helper.getLevel()
                                .getServer()
                                .getCommands()
                                .performPrefixedCommand(
                                        player.createCommandSourceStack().withPermission(4),
                                        "enchant @s minecraft:sharpness 2");
                        helper.assertTrue(
                                level(player.getMainHandItem(), sharpness) == 2, "/enchant");

                        // A villager's book goes on at the anvil.
                        ItemStack booked = anvil(player, weapon(item), book);
                        helper.assertTrue(level(booked, sharpness) == 3, "Book");
                        ItemStack both = anvil(player, booked, booked);
                        helper.assertTrue(level(both, sharpness) == 4, "Two weapons: " + both);
                        helper.assertTrue(
                                Weapons.data(both).equals(Weapons.data(weapon(item))),
                                "The roll changed");
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void damageEnchantmentsCountTheSameOnEveryWeapon(GameTestHelper helper) {
        Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);
        Holder<Enchantment> smite = enchantment(helper, Enchantments.SMITE);
        withPlayer(
                helper,
                player -> {
                    player.setGameMode(GameType.SURVIVAL);
                    Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(1, 2, 1));
                    Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(2, 2, 2));
                    // Bone takes a tenth of the weapon's own damage, but nothing of theirs.
                    double[] hit = {8 * 0.9, 5.76 * 0.9, 17.6 * 0.9};
                    double[] perHit = {1, 0.72, 2.2};
                    for (int i = 0; i < WEAPONS.size(); i++) {
                        ItemStack stack = weapon(WEAPONS.get(i));
                        stack.enchant(sharpness, 5);
                        near(
                                helper,
                                hit[i] + 3 * perHit[i],
                                swing(player, cow, stack),
                                "Sharpness");

                        ItemStack against = weapon(WEAPONS.get(i));
                        against.enchant(smite, 5);
                        near(helper, hit[i], modified(helper, against, cow, hit[i]), "Smite, cow");
                        near(
                                helper,
                                hit[i] + 12.5 * perHit[i],
                                modified(helper, against, zombie, hit[i]),
                                "Smite, zombie");

                        stack.setDamageValue(stack.getMaxDamage());
                        near(helper, 1, modified(helper, stack, cow, 1), "Broken");
                    }
                    // Vanilla's weapons keep vanilla's numbers, rolled or not.
                    ItemStack vanilla = new ItemStack(Items.NETHERITE_AXE);
                    vanilla.enchant(sharpness, 5);
                    near(helper, 13, modified(helper, vanilla, cow, 10), "Vanilla");
                    cow.discard();
                    zombie.discard();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theyStayAtRepairWorkbenchAndReroll(GameTestHelper helper) {
        Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);
        var registries = helper.getLevel().registryAccess();
        withPlayer(
                helper,
                player -> {
                    player.setGameMode(GameType.SURVIVAL);
                    ItemStack hammer = weapon(WeaponItems.HAMMER);
                    hammer.enchant(sharpness, 4);
                    Weapons.refresh(hammer, registries);

                    hammer.setDamageValue(500);
                    ItemStack repaired = anvil(player, hammer, new ItemStack(Items.BONE, 4));
                    helper.assertTrue(repaired.getDamageValue() < 500, "Not repaired");
                    helper.assertTrue(level(repaired, sharpness) == 4, "Repair");

                    Optional<?> refused =
                            BenchPresses.swap(
                                    registries,
                                    hammer,
                                    new ItemStack(Items.BONE, 4),
                                    id("long_handle"));
                    helper.assertTrue(refused.isEmpty(), "Swap: " + refused);
                    ItemStack gem = new ItemStack(GemItem.ITEM);
                    gem.set(GemItem.GEM, id("blood_debt"));
                    ItemStack socketed = weapon(WeaponItems.SWORD, data("legendary"));
                    socketed.enchant(sharpness, 4);
                    helper.assertTrue(Rework.setGem(registries, socketed, gem, 0).isEmpty(), "Gem");
                    helper.assertTrue(
                            level(hammer, sharpness) == 4 && level(socketed, sharpness) == 4,
                            "Workbench");

                    AnvilMenu menu = menu(player, hammer, new ItemStack(Items.AMETHYST_SHARD, 8));
                    helper.assertTrue(menu.getCost() == 10, "Cost " + menu.getCost());
                    menu.quickMoveStack(player, 2);
                    ItemStack rolled =
                            player.getInventory().items.stream()
                                    .filter(s -> s.is(WeaponItems.HAMMER))
                                    .findFirst()
                                    .orElseThrow();
                    helper.assertTrue(Weapons.data(rolled).rarity().isPresent(), "No re-roll");
                    helper.assertTrue(level(rolled, sharpness) == 4, "Re-roll");

                    ItemStack loaded =
                            ItemStack.parse(registries, rolled.save(registries)).orElseThrow();
                    WeaponConfig before = WeaponConfig.file().get();
                    try {
                        WeaponConfig.file().save(new WeaponConfig(2, before.maxShare()));
                        Weapons.refresh(loaded, registries);
                    } finally {
                        WeaponConfig.file().save(before);
                    }
                    helper.assertTrue(level(loaded, sharpness) == 4, "Saved and rebuilt");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theGrindstoneOnlyTakesTheEnchantments(GameTestHelper helper) {
        Holder<Enchantment> sharpness = enchantment(helper, Enchantments.SHARPNESS);
        withPlayer(
                helper,
                player -> {
                    ItemStack sword = weapon(WeaponItems.SWORD);
                    sword.enchant(sharpness, 5);
                    for (int slot = 0; slot < 2; slot++) {
                        GrindstoneMenu menu = grindstone(helper, player);
                        menu.getSlot(slot).set(sword.copy());
                        ItemStack result = menu.getSlot(2).getItem();
                        helper.assertTrue(
                                !result.isEmpty() && !result.isEnchanted(), "Not removed");
                        helper.assertTrue(
                                Weapons.data(result).equals(Weapons.data(sword)), "Roll changed");
                        menu.getSlot(slot).set(ItemStack.EMPTY);
                    }
                    GrindstoneMenu menu = grindstone(helper, player);
                    menu.getSlot(0).set(sword.copy());
                    menu.getSlot(1).set(weapon(WeaponItems.SWORD));
                    helper.assertTrue(
                            menu.getSlot(2).getItem().isEmpty(), "The lower roll would be lost");
                    menu.getSlot(0).set(ItemStack.EMPTY);
                    menu.getSlot(1).set(ItemStack.EMPTY);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aWeaponFromBeforeLoadsAndTakesThem(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved;
        try {
            saved =
                    TagParser.parseTag(
                            "{id:\"slop_weapons:sword\",count:1,components:{"
                                    + "\"minecraft:damage\":7,\"slop_weapons:weapon\":{"
                                    + "score:0.5d,material:\"slop_weapons:bone\",version:1}}}");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        ItemStack old = ItemStack.parse(registries, saved).orElseThrow();
        Weapons.refresh(old, registries);
        helper.assertTrue(old.getDamageValue() == 7 && !old.isEnchanted(), "Changed");
        helper.assertTrue(old.isEnchantable(), "Not enchantable");
        old.enchant(enchantment(helper, Enchantments.SHARPNESS), 1);
        Weapons.refresh(old, registries);
        helper.assertTrue(old.isEnchanted(), "The enchantment went");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void unbreakingSparesDurability(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    player.setGameMode(GameType.SURVIVAL);
                    ItemStack sword = weapon(WeaponItems.SWORD);
                    Weapons.refresh(sword, player.registryAccess());
                    sword.enchant(enchantment(helper, Enchantments.UNBREAKING), 3);
                    player.setItemInHand(InteractionHand.MAIN_HAND, sword);
                    for (int i = 0; i < 400; i++) {
                        sword.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
                    }
                    // A quarter of 400 on average.
                    helper.assertTrue(
                            sword.getDamageValue() > 40 && sword.getDamageValue() < 200,
                            "Wear " + sword.getDamageValue());
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void foundOnesAreEnchantedOnlyIfAsked(GameTestHelper helper) {
        LootRequest request =
                new LootRequest(
                        new ScoreRange(130, 165),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty());
        WeaponConfig before = WeaponConfig.file().get();
        helper.assertTrue(before.foundEnchantLevels() == 0, "On by default");
        var random = helper.getLevel().getRandom();
        helper.assertFalse(
                LootRequests.create(request, helper.getLevel(), null, random)
                        .getFirst()
                        .isEnchanted(),
                "Enchanted without asking");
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
                                    before.otherWeapons(),
                                    30,
                                    before.mixedMaterials()));
            helper.assertTrue(
                    LootRequests.create(request, helper.getLevel(), null, random)
                            .getFirst()
                            .isEnchanted(),
                    "Plain");
        } finally {
            WeaponConfig.file().save(before);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void summaryCombinesSharpnessWithTheMainHand(GameTestHelper helper) {
        ItemStack sword = weapon(WeaponItems.SWORD);
        Weapons.refresh(sword, helper.getLevel().registryAccess());
        sword.enchant(enchantment(helper, Enchantments.SHARPNESS), 5);
        List<Component> lines =
                new java.util.ArrayList<>(
                        sword.getTooltipLines(
                                Item.TooltipContext.of(helper.getLevel()),
                                null,
                                TooltipFlag.NORMAL));
        Enchanting.summary(lines, sword, helper.getLevel().registryAccess());
        String result = lines.getLast().toString();
        helper.assertTrue(
                result.contains("10.2") && result.contains("attribute.name.generic.attack_speed"),
                result);
        helper.assertTrue(!lines.toString().contains("item.modifiers.mainhand"), lines.toString());
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theTooltipShowsTheDamageWithThem(GameTestHelper helper) {
        ItemStack sword = weapon(WeaponItems.SWORD);
        Weapons.refresh(sword, helper.getLevel().registryAccess());
        sword.enchant(enchantment(helper, Enchantments.SHARPNESS), 5);
        sword.enchant(enchantment(helper, Enchantments.KNOCKBACK), 1);
        String lines = tooltip(helper, sword);
        helper.assertTrue(
                lines.contains("tooltip.slop_weapons.enchanted_damage'")
                        && lines.contains("10.2")
                        && lines.contains("enchantment.minecraft.sharpness"),
                lines);
        int damage = lines.indexOf("tooltip.slop_weapons.enchanted_damage'");
        helper.assertTrue(
                damage > lines.indexOf("enchantment.minecraft.sharpness")
                        && damage > lines.indexOf("enchantment.minecraft.knockback")
                        && damage < lines.indexOf("item.modifiers.mainhand"),
                "Not under the enchantments: " + lines);
        sword = weapon(WeaponItems.SWORD);
        Weapons.refresh(sword, helper.getLevel().registryAccess());
        sword.enchant(enchantment(helper, Enchantments.SMITE), 5);
        lines = tooltip(helper, sword);
        helper.assertTrue(
                lines.contains("tooltip.slop_weapons.enchanted_damage.some")
                        && lines.contains("19.7"),
                lines);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anEnchantedWeaponsNameKeepsItsRarityColor(GameTestHelper helper) {
        ItemStack sword = weapon(WeaponItems.SWORD, data("rare"));
        sword.enchant(enchantment(helper, Enchantments.SHARPNESS), 1);
        helper.assertTrue(nameColor(helper, sword) == 0x4F7BD9, "Not the rarity's color");
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        helper.assertTrue(
                nameColor(helper, sword) == ChatFormatting.AQUA.getColor(),
                "An anvil's name changed color");
        helper.succeed();
    }

    /** The color the tooltip's first line draws its text in. */
    private static int nameColor(GameTestHelper helper, ItemStack stack) {
        return stack.getTooltipLines(
                        Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
                .getFirst()
                .visit((style, text) -> Optional.of(style.getColor().getValue()), Style.EMPTY)
                .orElseThrow();
    }

    private static String tooltip(GameTestHelper helper, ItemStack stack) {
        return stack.getTooltipLines(
                        Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
                .toString();
    }

    private static boolean fits(
            GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key) {
        return stack.canBeEnchantedWith(enchantment(helper, key), EnchantingContext.ACCEPTABLE);
    }

    private static Holder<Enchantment> enchantment(
            GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel()
                .registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(key);
    }

    private static int level(ItemStack stack, Holder<Enchantment> enchantment) {
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
    }

    /** What one fully ready swing of vanilla's takes from the target. */
    private static double swing(ServerPlayer player, Mob target, ItemStack weapon) {
        Weapons.refresh(weapon, player.registryAccess());
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        for (int i = 0; i < 40; i++) {
            player.doTick();
        }
        player.setOnGround(true);
        player.fallDistance = 0;
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        target.setHealth(1000);
        target.invulnerableTime = 0;
        player.attack(target);
        return 1000 - target.getHealth();
    }

    private static double modified(
            GameTestHelper helper, ItemStack stack, Mob target, double damage) {
        return EnchantmentHelper.modifyDamage(
                helper.getLevel(),
                stack,
                target,
                helper.getLevel().damageSources().generic(),
                (float) damage);
    }

    private static GrindstoneMenu grindstone(GameTestHelper helper, ServerPlayer player) {
        return new GrindstoneMenu(
                1,
                player.getInventory(),
                ContainerLevelAccess.create(
                        helper.getLevel(),
                        helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1))));
    }

    private static AnvilMenu menu(ServerPlayer player, ItemStack left, ItemStack right) {
        player.experienceLevel = 100;
        AnvilMenu menu = new AnvilMenu(0, player.getInventory());
        menu.getSlot(0).set(left.copy());
        menu.getSlot(1).set(right.copy());
        menu.createResult();
        return menu;
    }

    private static ItemStack anvil(ServerPlayer player, ItemStack left, ItemStack right) {
        return menu(player, left, right).getSlot(2).getItem().copy();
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

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static WeaponData data(String rarity) {
        return new WeaponData(
                0.5,
                Optional.ofNullable(rarity).map(EnchantmentGameTest::id),
                Optional.of(id("bone")),
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                Optional.empty(),
                1);
    }

    private static ItemStack weapon(Item item) {
        return weapon(item, data(null));
    }

    private static ItemStack weapon(Item item, WeaponData data) {
        ItemStack stack = new ItemStack(item);
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        return stack;
    }

    private static void near(GameTestHelper helper, double want, double got, String what) {
        helper.assertTrue(
                Math.abs(want - got) < CLOSE, what + ": expected " + want + ", got " + got);
    }
}
