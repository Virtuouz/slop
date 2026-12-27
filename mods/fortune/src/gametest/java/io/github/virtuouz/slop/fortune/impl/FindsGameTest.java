package io.github.virtuouz.slop.fortune.impl;

import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.fortune.SlopFortune;
import java.util.stream.IntStream;
import java.util.Arrays;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.MobSpawnType;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;

/** Finds without any other mod: only the material can follow the score. */
public final class FindsGameTest implements FabricGameTest {
    private static final ResourceKey<LootTable> GEAR =
            ResourceKey.create(
                    Registries.LOOT_TABLE, ResourceLocation.parse("slop_fortune_test:gear"));

    private static ChestFinds finds(GameTestHelper helper, double score) {
        return new ChestFinds(score, FortuneFiles.get(), helper.getLevel().registryAccess());
    }

    /** The score of iron, where every step is near a material. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void findsAreSpreadAroundTheScore(GameTestHelper helper) {
        RandomSource random = RandomSource.create(490);
        ChestFinds finds = finds(helper, 100);
        int n = 20_000;
        int worse = 0;
        int better = 0;
        int far = 0;
        for (int i = 0; i < n; i++) {
            double worth =
                    Worth.of(
                                    finds.find(new ItemStack(Party.IRON[i % 5]), random),
                                    helper.getLevel().registryAccess())
                            .orElseThrow();
            worse += worth < 90 ? 1 : 0;
            better += worth > 110 ? 1 : 0;
            far += worth > 125 ? 1 : 0;
        }
        Party.near(helper, "Worse", 100.0 * worse / n, 48, 3);
        Party.near(helper, "Better", 100.0 * better / n, 13, 3);
        Party.near(helper, "Much better", 100.0 * far / n, 4, 1.5);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherMaterialKeepsWhatTheItemHas(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        var sharpness =
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.SHARPNESS);
        sword.enchant(sharpness, 3);
        sword.setDamageValue(sword.getMaxDamage() / 2);
        ItemStack found = finds(helper, 200).find(sword.copy(), RandomSource.create(1));
        helper.assertTrue(found.is(Items.NETHERITE_SWORD), "Is " + found);
        helper.assertTrue(found.getEnchantments().getLevel(sharpness) == 3, "Not enchanted");
        Party.near(
                helper, "Wear", (double) found.getDamageValue() / found.getMaxDamage(), 0.5, 0.01);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Somebody's own"));
        ItemStack named = finds(helper, 200).find(sword.copy(), RandomSource.create(1));
        helper.assertTrue(ItemStack.matches(named, sword), "A named sword became " + named);
        for (var item :
                List.of(Items.BREAD, Items.IRON_PICKAXE, Items.ELYTRA, Items.IRON_HORSE_ARMOR)) {
            ItemStack other = finds(helper, 200).find(new ItemStack(item), RandomSource.create(1));
            helper.assertTrue(ItemStack.matches(other, new ItemStack(item)), "Now " + other);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatAFileAsksForStays(GameTestHelper helper) {
        RandomSource random = RandomSource.create(490);
        ScoreRange deep = new ScoreRange(160, 190);
        for (double score : new double[] {40, 133, 300}) {
            for (int i = 0; i < 500; i++) {
                ScoreRange asked = finds(helper, score).score(Optional.of(deep), random);
                helper.assertTrue(
                        asked.min() >= 160 && asked.max() <= 190 && asked.min() <= asked.max(),
                        "Asked for " + asked);
                ScoreRange usual = finds(helper, score).score(Optional.empty(), random);
                helper.assertTrue(usual.max() <= 165, "An ordinary chest: " + usual);
            }
        }
        helper.succeed();
    }

    /** Opened by a player, and emptied by a hopper or an axe, which nobody can say more about. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune_chest")
    public void aChestIsDrawnForThoseWhoAreThere(GameTestHelper helper) {
        double[] worth = new double[3];
        try (Party party = new Party(helper)) {
            helper.assertTrue(plain(chest(helper, null)), "Nobody is there: as without the mod");
            ServerPlayer player = party.join(1, Party.NETHERITE);
            // Put on a moment ago, so that no second has passed.
            for (int i = 0; i < 60; i++) {
                worth[0] += average(helper, chest(helper, player)) / 60;
                worth[1] += average(helper, chest(helper, null)) / 60;
            }
            Party.wear(player);
            for (int i = 0; i < 60; i++) {
                worth[2] += average(helper, chest(helper, player)) / 60;
            }
            player.setGameMode(GameType.CREATIVE);
            helper.assertTrue(plain(chest(helper, player)), "Creative players change nothing");
        }
        for (double each : worth) {
            Party.near(helper, "Finds in netherite", each, 122, 5);
        }
        helper.succeed();
    }

    private static List<ItemStack> chest(GameTestHelper helper, ServerPlayer opener) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(pos);
        chest.setLootTable(GEAR, helper.getLevel().random.nextLong() | 1);
        chest.unpackLootTable(opener);
        List<ItemStack> found =
                IntStream.range(0, chest.getContainerSize())
                        .mapToObj(chest::getItem)
                        .filter(stack -> !stack.isEmpty())
                        .map(ItemStack::copy)
                        .toList();
        chest.clearContent();
        helper.assertTrue(found.size() == 5, "Five pieces, neither more nor fewer: " + found);
        return found;
    }

    private static boolean plain(List<ItemStack> found) {
        return Arrays.stream(Party.IRON)
                .allMatch(item -> found.stream().anyMatch(stack -> stack.is(item)));
    }

    private static double average(GameTestHelper helper, List<ItemStack> found) {
        return found.stream()
                .mapToDouble(
                        stack -> Worth.of(stack, helper.getLevel().registryAccess()).orElseThrow())
                .average()
                .orElseThrow();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune_off")
    public void switchedOffChangesNothing(GameTestHelper helper) {
        FortuneConfig before = SlopFortune.CONFIG.get();
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(1, Party.NETHERITE);
            FortuneConfig d = FortuneConfig.DEFAULT;
            SlopFortune.CONFIG.save(
                    new FortuneConfig(
                            false,
                            false,
                            d.weaponPercent(),
                            d.emptySlot(),
                            d.strongEnchantment(),
                            d.otherEnchantment(),
                            d.mostEnchantment(),
                            d.fallMinutes(),
                            d.nearbyBlocks(),
                            d.farBlocks()));
            for (int i = 0; i < 5; i++) {
                helper.assertTrue(plain(chest(helper, player)), "Finds still follow the player");
            }
            helper.assertTrue(
                    new Odds()
                            .tiers(
                                    helper.getLevel(),
                                    player.blockPosition(),
                                    MobSpawnType.NATURAL)
                            .isEmpty(),
                    "Mobs still follow the player");
        } finally {
            SlopFortune.CONFIG.save(before);
        }
        helper.succeed();
    }
}
