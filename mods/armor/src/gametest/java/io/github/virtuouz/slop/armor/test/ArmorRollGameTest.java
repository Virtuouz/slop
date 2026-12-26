package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.rolled;
import static io.github.virtuouz.slop.armor.test.TestArmor.with;
import static io.github.virtuouz.slop.armor.test.TestArmor.withPlayer;

import com.mojang.datafixers.util.Pair;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorBase;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.ArmorRoller;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.netty.buffer.Unpooled;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Armor rolls where it is found or made, once, and nothing else of it changes. */
public final class ArmorRollGameTest implements FabricGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    @GameTest(template = EMPTY_STRUCTURE)
    public void startsWithoutTheOtherMods(GameTestHelper helper) {
        helper.assertFalse(
                FabricLoader.getInstance().isModLoaded("slop_weapons"), "Slop Weapons is loaded");
        List<String> problems = ArmorRegistries.problems(helper.getLevel().registryAccess());
        helper.assertTrue(problems.isEmpty(), "Broken files: " + problems);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void chestsDrawOnVanillaAndModdedArmor(GameTestHelper helper) {
        with(
                1,
                () -> {
                    for (Item item : List.of(Items.DIAMOND_CHESTPLATE, TestArmor.shell)) {
                        ItemStack found =
                                chest(
                                        helper,
                                        item == Items.DIAMOND_CHESTPLATE ? "chest" : "modded");
                        helper.assertTrue(found.is(item), "Found " + found);
                        helper.assertTrue(Armor.rarityOf(found).isPresent(), "No roll: " + found);
                        ItemStack rest = found.copy();
                        rest.remove(DataComponents.CUSTOM_DATA);
                        helper.assertTrue(
                                ItemStack.matches(rest, new ItemStack(item)),
                                "Something else changed: " + found.getComponentsPatch());
                        same(helper, found);
                    }
                    helper.assertTrue(
                            ItemStack.matches(chest(helper, "elytra"), new ItemStack(Items.ELYTRA)),
                            "An elytra rolled");
                });
        with(
                0,
                () ->
                        helper.assertTrue(
                                ItemStack.matches(
                                        chest(helper, "chest"),
                                        new ItemStack(Items.DIAMOND_CHESTPLATE)),
                                "A miss left a mark"));
        helper.succeed();
    }

    /** Saving, loading and what other players are sent. */
    private static void same(GameTestHelper helper, ItemStack stack) {
        var registries = helper.getLevel().registryAccess();
        ItemStack saved = ItemStack.parseOptional(registries, (CompoundTag) stack.save(registries));
        helper.assertTrue(ItemStack.matches(stack, saved), "Saving changed it");
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        ClientboundSetEquipmentPacket.STREAM_CODEC.encode(
                buffer,
                new ClientboundSetEquipmentPacket(1, List.of(Pair.of(EquipmentSlot.CHEST, stack))));
        ItemStack seen =
                ClientboundSetEquipmentPacket.STREAM_CODEC
                        .decode(buffer)
                        .getSlots()
                        .getFirst()
                        .getSecond();
        helper.assertTrue(ArmorRoll.read(seen).equals(ArmorRoll.read(stack)), "Others see " + seen);
        helper.assertTrue(
                Armor.score(seen).equals(Armor.score(stack))
                        && seen.getMaxDamage() == stack.getMaxDamage(),
                "Numbers changed on the wire");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void craftedArmorIsRareAtMost(GameTestHelper helper) {
        with(
                1,
                () ->
                        withPlayer(
                                helper,
                                player -> {
                                    CraftingMenu menu =
                                            new CraftingMenu(1, player.getInventory(), at(helper));
                                    helper.setBlock(AT, Blocks.CRAFTING_TABLE);
                                    for (int i = 0; i < 40; i++) {
                                        for (int slot : new int[] {1, 3, 4, 6}) {
                                            menu.getSlot(slot).set(new ItemStack(Items.LEATHER));
                                        }
                                        helper.assertFalse(
                                                ArmorRoll.present(menu.getSlot(0).getItem()),
                                                "Drawn in the grid");
                                        menu.clicked(0, 0, ClickType.PICKUP, player);
                                        ItemStack made = menu.getCarried();
                                        menu.setCarried(ItemStack.EMPTY);
                                        helper.assertTrue(
                                                made.is(Items.LEATHER_BOOTS), "Made " + made);
                                        String rarity =
                                                Armor.rarityOf(made).orElseThrow().getPath();
                                        helper.assertTrue(
                                                List.of("common", "uncommon", "rare")
                                                        .contains(rarity),
                                                "Crafted " + rarity);
                                    }
                                    menu.getSlot(1).set(rolled(Items.LEATHER_BOOTS, "{gems:[]}"));
                                    menu.getSlot(2).set(new ItemStack(Items.LEATHER_BOOTS));
                                    helper.assertTrue(
                                            menu.getSlot(0).getItem().isEmpty(),
                                            "Rolled boots are combined away");
                                    menu.getSlot(1).set(ItemStack.EMPTY);
                                    menu.getSlot(2).set(ItemStack.EMPTY);
                                }));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mobsDrawOnlyWhatTheyCameWith(GameTestHelper helper) {
        with(
                1,
                () -> {
                    helper.assertTrue(
                            Armor.rarityOf(drop(helper, 1)).isPresent(), "Its own helmet");
                    ItemStack picked = drop(helper, 2);
                    helper.assertTrue(
                            picked.is(Items.IRON_HELMET) && !ArmorRoll.present(picked),
                            "A picked up helmet: " + picked);
                });
        helper.succeed();
    }

    private static ItemStack drop(GameTestHelper helper, float chance) {
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, AT);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        zombie.setDropChance(EquipmentSlot.HEAD, chance);
        withPlayer(
                helper,
                player ->
                        zombie.hurt(helper.getLevel().damageSources().playerAttack(player), 1000));
        ItemStack found = ItemStack.EMPTY;
        for (ItemEntity item :
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, zombie.getBoundingBox().inflate(3))) {
            if (item.getItem().is(Items.IRON_HELMET)) {
                found = item.getItem();
            }
            item.discard();
        }
        return found;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gemsBeyondTheNewSlotsBreakTheLastFirst(GameTestHelper helper) {
        List<ResourceLocation> gems =
                List.of(SlopArmor.id("patient_shell"), SlopArmor.id("old_grudge"));
        withPlayer(
                helper,
                player -> {
                    AnvilMenu anvil = new AnvilMenu(1, player.getInventory(), at(helper));
                    for (int i = 0; i < 60; i++) {
                        helper.setBlock(AT, Blocks.ANVIL);
                        player.experienceLevel = 100;
                        anvil.getSlot(0)
                                .set(
                                        rolled(
                                                Items.IRON_HELMET,
                                                "{rarity:'slop_armor:legendary',"
                                                        + "gems:['slop_armor:patient_shell',"
                                                        + "'slop_armor:old_grudge']}"));
                        anvil.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 8));
                        anvil.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
                        ArmorRoll roll = ArmorRoll.read(anvil.getCarried()).orElseThrow();
                        anvil.setCarried(ItemStack.EMPTY);
                        int slots =
                                switch (roll.rarity().orElseThrow().getPath()) {
                                    case "legendary" -> 2;
                                    case "epic" -> 1;
                                    default -> 0;
                                };
                        helper.assertTrue(
                                roll.gems().equals(gems.subList(0, slots)),
                                roll.rarity() + " keeps " + roll.gems());
                    }
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theAnvilRollsAgainAndKeepsTheRest(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    var registries = helper.getLevel().registryAccess();
                    // A trim, as the smithing table puts it on.
                    ItemStack start = rolled(Items.NETHERITE_CHESTPLATE, "{tier:4}");
                    start.enchant(
                            registries
                                    .lookupOrThrow(Registries.ENCHANTMENT)
                                    .getOrThrow(Enchantments.PROTECTION),
                            4);
                    start.setDamageValue(10);
                    ItemStack trimmed =
                            smith(
                                    helper,
                                    player,
                                    Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE,
                                    start,
                                    Items.EMERALD);
                    helper.assertTrue(
                            trimmed.has(DataComponents.TRIM)
                                    && ArmorRoll.read(trimmed).equals(ArmorRoll.read(start)),
                            "Trimmed: " + trimmed);

                    AnvilMenu anvil = new AnvilMenu(1, player.getInventory(), at(helper));
                    helper.setBlock(AT, Blocks.ANVIL);
                    Set<ResourceLocation> rarities = new HashSet<>();
                    ItemStack armor = trimmed;
                    // One in fifty is legendary, so by chance some runs would never see one.
                    player.getRandom().setSeed(210);
                    for (int i = 0; i < 200; i++) {
                        helper.setBlock(AT, Blocks.ANVIL);
                        player.experienceLevel = 100;
                        anvil.getSlot(0).set(armor.copy());
                        anvil.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 8));
                        ItemStack preview = anvil.getSlot(AnvilMenu.RESULT_SLOT).getItem();
                        helper.assertTrue(
                                Armor.rarityOf(preview).isEmpty(), "The preview reveals it");
                        anvil.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
                        ItemStack rolled = anvil.getCarried().copy();
                        anvil.setCarried(ItemStack.EMPTY);
                        helper.assertTrue(player.experienceLevel == 90, "Levels");
                        ArmorRoll roll = ArmorRoll.read(rolled).orElseThrow();
                        helper.assertTrue(roll.tier().equals(Optional.of(4)), "Tier lost");
                        rarities.add(roll.rarity().orElseThrow());
                        double shares =
                                roll.effects().stream().mapToDouble(RolledEffect::share).sum();
                        helper.assertTrue(shares <= 0.12 + 1e-9, "Shares " + shares);
                        ItemStack rest = rolled.copy();
                        ItemStack before = trimmed.copy();
                        rest.remove(DataComponents.CUSTOM_DATA);
                        before.remove(DataComponents.CUSTOM_DATA);
                        helper.assertTrue(
                                ItemStack.matches(rest, before),
                                "Changed: " + rolled.getComponentsPatch());
                        armor = rolled;
                    }
                    helper.assertTrue(rarities.size() == 5, "Rarities " + rarities);

                    // Its own material repairs it and leaves the roll.
                    helper.setBlock(AT, Blocks.ANVIL);
                    anvil.getSlot(0).set(armor.copy());
                    anvil.getSlot(1).set(new ItemStack(Items.NETHERITE_INGOT));
                    ItemStack repaired = anvil.getSlot(AnvilMenu.RESULT_SLOT).getItem();
                    helper.assertTrue(
                            repaired.getDamageValue() == 0
                                    && ArmorRoll.read(repaired).equals(ArmorRoll.read(armor)),
                            "Repaired: " + repaired);
                    anvil.getSlot(0).set(new ItemStack(Items.ELYTRA));
                    anvil.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 8));
                    helper.assertTrue(
                            anvil.getSlot(AnvilMenu.RESULT_SLOT).getItem().isEmpty(),
                            "An elytra rolls");
                    anvil.getSlot(0).set(ItemStack.EMPTY);
                    anvil.getSlot(1).set(ItemStack.EMPTY);

                    GrindstoneMenu grindstone =
                            new GrindstoneMenu(1, player.getInventory(), at(helper));
                    grindstone.getSlot(0).set(armor.copy());
                    helper.assertTrue(
                            ArmorRoll.read(grindstone.getSlot(2).getItem())
                                    .equals(ArmorRoll.read(armor)),
                            "Grinding lost the roll");
                    // Of two, the upper one is kept, so only a roll below would be lost.
                    grindstone.getSlot(1).set(new ItemStack(Items.NETHERITE_CHESTPLATE));
                    helper.assertTrue(
                            ArmorRoll.read(grindstone.getSlot(2).getItem())
                                    .equals(ArmorRoll.read(armor)),
                            "Grinding two lost the upper roll");
                    grindstone.getSlot(0).set(new ItemStack(Items.NETHERITE_CHESTPLATE));
                    grindstone.getSlot(1).set(armor.copy());
                    helper.assertTrue(
                            grindstone.getSlot(2).getItem().isEmpty(), "The lower roll is lost");
                    grindstone.getSlot(0).set(ItemStack.EMPTY);
                    grindstone.getSlot(1).set(ItemStack.EMPTY);
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anUpgradeRaisesTheTierAndKeepsTheRoll(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    ItemStack diamond =
                            rolled(
                                    Items.DIAMOND_BOOTS,
                                    "{rarity:'slop_armor:uncommon',"
                                            + "effects:[{id:'slop_armor:gravefall',share:0.03d}]}");
                    ItemStack netherite =
                            smith(
                                    helper,
                                    player,
                                    Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE,
                                    diamond,
                                    Items.NETHERITE_INGOT);
                    helper.assertTrue(
                            netherite.is(Items.NETHERITE_BOOTS)
                                    && Armor.tier(diamond) == 2
                                    && Armor.tier(netherite) == 3
                                    && ArmorRoll.read(netherite).equals(ArmorRoll.read(diamond)),
                            "Upgraded: " + netherite);
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void smithingChangesTheMaterialAndTheAnvilKeepsTheBase(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    player.getRandom().setSeed(332);
                    ItemStack diamond =
                            rolled(
                                    Items.DIAMOND_BOOTS,
                                    "{rarity:'slop_armor:common',base:{score:2.1d,factor:1.05d}}");
                    diamond.setDamageValue(13);
                    same(helper, diamond);
                    ItemStack upgraded =
                            smith(
                                    helper,
                                    player,
                                    Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE,
                                    diamond,
                                    Items.NETHERITE_INGOT);
                    ArmorBase base = ArmorRoll.read(upgraded).orElseThrow().base().orElseThrow();
                    helper.assertTrue(base.equals(ArmorBase.of(3, 1.05)), "Upgraded to " + base);
                    helper.assertTrue(
                            upgraded.getMaxDamage() == Math.round(481 * 1.05)
                                    && upgraded.getDamageValue() == 13,
                            "Wear");
                    helper.assertTrue(
                            Armor.score(upgraded).orElseThrow()
                                    > Armor.score(diamond).orElseThrow(),
                            "Score did not rise");
                    same(helper, upgraded);

                    helper.setBlock(AT, Blocks.ANVIL);
                    AnvilMenu anvil = new AnvilMenu(1, player.getInventory(), at(helper));
                    anvil.getSlot(0).set(upgraded.copy());
                    anvil.getSlot(1).set(new ItemStack(Items.AMETHYST_SHARD, 8));
                    ItemStack preview = anvil.getSlot(AnvilMenu.RESULT_SLOT).getItem();
                    helper.assertTrue(
                            ArmorRoll.read(preview).orElseThrow().base().orElseThrow().equals(base),
                            "Preview lost base");
                    anvil.clicked(AnvilMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
                    ItemStack rerolled = anvil.getCarried();
                    helper.assertTrue(
                            ArmorRoll.read(rerolled)
                                    .orElseThrow()
                                    .base()
                                    .orElseThrow()
                                    .equals(base),
                            "Rerolled base");
                    same(helper, rerolled);
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTheStrongestBossesAddRaisedArmor(GameTestHelper helper) {
        var level = helper.getLevel();
        LootRequests.register(
                TestArmor.id("weapons"),
                (request, l, player, random) ->
                        request.type().isPresent() || request.named().isPresent()
                                ? List.of()
                                : List.of(new ItemStack(Items.STICK)));
        RandomSource random = RandomSource.create(332);
        int added = 0;
        for (int i = 0; i < 4000; i++) {
            List<ItemStack> reward = LootRequests.create(request(170, 265), level, null, random);
            helper.assertTrue(reward.getFirst().is(Items.STICK), "The weapon is gone");
            for (ItemStack extra : reward.subList(1, reward.size())) {
                added++;
                helper.assertTrue(
                        Armor.tier(extra) >= 4 && Armor.rarityOf(extra).isPresent(),
                        "Added " + extra);
            }
            helper.assertTrue(
                    LootRequests.create(request(145, 210), level, null, random).size() == 1,
                    "A weaker boss added armor");
        }
        // One in ten; so far off by chance is one in many millions.
        helper.assertTrue(added > 280 && added < 520, "Added " + added + " of 4000");
        helper.assertTrue(
                LootRequests.create(
                                new LootRequest(
                                        new ScoreRange(170, 265),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.of(TestArmor.id("nobody_has_this"))),
                                level,
                                null,
                                random)
                        .isEmpty(),
                "A named weapon nobody has was answered with armor");
        for (String type : List.of("head", "chest", "legs", "feet")) {
            ItemStack made =
                    ArmorRoller.create(
                                    new LootRequest(
                                            new ScoreRange(0, 265),
                                            Optional.of(SlopArmor.id(type)),
                                            Optional.empty(),
                                            Optional.empty()),
                                    level.registryAccess(),
                                    random)
                            .orElseThrow();
            helper.assertTrue(
                    Armor.slot(made).orElseThrow().getName().equals(type), type + ": " + made);
        }
        helper.succeed();
    }

    private static LootRequest request(double min, double max) {
        return new LootRequest(
                new ScoreRange(min, max), Optional.empty(), Optional.empty(), Optional.empty());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void deepChestsHoldRaisedArmorNowAndThen(GameTestHelper helper) {
        RandomSource random = RandomSource.create(332);
        ItemStack found =
                items(
                                helper,
                                ResourceKey.create(Registries.LOOT_TABLE, SlopArmor.id("deep")),
                                random)
                        .getFirst();
        helper.assertTrue(
                new ScoreRange(160, 165).contains(Armor.score(found).orElseThrow())
                        && Armor.rarityOf(found).isPresent()
                        && ArmorRoll.read(found).orElseThrow().base().orElseThrow().factor()
                                <= 1.04,
                "Found " + found);
        int raised = 0;
        for (int i = 0; i < 5000; i++) {
            for (ItemStack stack : items(helper, BuiltInLootTables.ANCIENT_CITY, random)) {
                raised += new ScoreRange(160, 165).contains(Armor.score(stack).orElse(0)) ? 1 : 0;
            }
            for (ItemStack stack : items(helper, BuiltInLootTables.SIMPLE_DUNGEON, random)) {
                helper.assertTrue(Armor.score(stack).orElse(0) < 160, "In a dungeon: " + stack);
            }
        }
        // One in a hundred.
        helper.assertTrue(raised > 10 && raised < 110, "Raised " + raised + " of 5000");
        helper.succeed();
    }

    private static ContainerLevelAccess at(GameTestHelper helper) {
        return ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(AT));
    }

    private static ItemStack smith(
            GameTestHelper helper,
            ServerPlayer player,
            Item template,
            ItemStack armor,
            Item material) {
        SmithingMenu menu = new SmithingMenu(1, player.getInventory(), at(helper));
        menu.getSlot(0).set(new ItemStack(template));
        menu.getSlot(1).set(armor.copy());
        menu.getSlot(2).set(new ItemStack(material));
        return menu.getSlot(3).getItem().copy();
    }

    private static ItemStack chest(GameTestHelper helper, String name) {
        return items(
                        helper,
                        ResourceKey.create(Registries.LOOT_TABLE, TestArmor.id(name)),
                        RandomSource.create(332))
                .getFirst();
    }

    private static List<ItemStack> items(
            GameTestHelper helper, ResourceKey<LootTable> key, RandomSource random) {
        return helper.getLevel()
                .getServer()
                .reloadableRegistries()
                .getLootTable(key)
                .getRandomItems(
                        new LootParams.Builder(helper.getLevel())
                                .withParameter(
                                        LootContextParams.ORIGIN,
                                        Vec3.atCenterOf(helper.absolutePos(AT)))
                                .create(LootContextParamSets.CHEST),
                        random);
    }
}
