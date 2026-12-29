package io.github.virtuouz.slop.metals.impl;

import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.impl.anvil.AnvilGameTest;
import io.github.virtuouz.slop.metals.impl.anvil.Shaping;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Walks the way from bare hands to netherite with the real recipes, drops and pickaxes. */
public final class WayGameTest implements FabricGameTest {
    private static final List<String> LAND =
            List.of(
                    "minecraft:oak_log",
                    "minecraft:stone",
                    "minecraft:coal_ore",
                    "minecraft:copper_ore",
                    "slop_metals:tin_ore",
                    "minecraft:iron_ore",
                    "minecraft:raw_iron_block",
                    "minecraft:lapis_ore",
                    "minecraft:gold_ore",
                    "minecraft:redstone_ore",
                    "minecraft:emerald_ore",
                    "slop_metals:silver_ore",
                    "minecraft:diamond_ore",
                    "slop_metals:cobalt_ore",
                    "slop_metals:deepslate_bloodiron_ore",
                    "minecraft:netherrack",
                    "minecraft:ancient_debris");

    /**
     * What makes each kind of recipe possible. Not a constant: the class may be loaded before the
     * mod has registered its items, and a block that is asked too early never finds its own.
     */
    private static Map<RecipeType<?>, Item> places() {
        return Map.of(
                RecipeType.CRAFTING,
                Items.CRAFTING_TABLE,
                RecipeType.SMELTING,
                Items.FURNACE,
                RecipeType.BLASTING,
                Items.BLAST_FURNACE,
                NetherFiring.TYPE,
                NetherFiredFurnace.BLOCK.asItem());
    }

    /**
     * Everything one can get there.
     *
     * @param banned an item that can't be made
     */
    private static Set<String> reachable(GameTestHelper helper, List<String> land, String banned) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        Map<RecipeType<?>, Item> places = places();
        Set<Item> have = new HashSet<>();
        int before = -1;
        while (before != have.size()) {
            before = have.size();
            for (String name : land) {
                BlockState state = ChainGameTest.state(name);
                ItemStack tool =
                        have.stream()
                                .map(ItemStack::new)
                                .filter(stack -> stack.isCorrectToolForDrops(state))
                                .findFirst()
                                .orElse(ItemStack.EMPTY);
                if (!state.requiresCorrectToolForDrops() || !tool.isEmpty()) {
                    Block.getDrops(state, level, BlockPos.ZERO, null, null, tool)
                            .forEach(drop -> have.add(drop.getItem()));
                }
            }
            for (RecipeHolder<?> recipe : level.getRecipeManager().getRecipes()) {
                Item place = places.get(recipe.value().getType());
                boolean byHand = recipe.value().canCraftInDimensions(2, 2);
                boolean possible =
                        recipe.value() instanceof Shaping shaping
                                ? have.stream()
                                        .anyMatch(
                                                item -> AnvilGameTest.shapes(helper, item, shaping))
                                : place != null
                                        && (have.contains(place)
                                                || place == Items.CRAFTING_TABLE && byHand);
                if (!possible) {
                    continue;
                }
                List<Ingredient> needed =
                        recipe.value().getIngredients().stream()
                                .filter(ingredient -> !ingredient.isEmpty())
                                .toList();
                Item result = recipe.value().getResultItem(registries).getItem();
                if (!needed.isEmpty()
                        && !BuiltInRegistries.ITEM
                                .getKey(result)
                                .equals(ResourceLocation.parse(banned))
                        && needed.stream()
                                .allMatch(ingredient ->
                                        have.stream().map(ItemStack::new).anyMatch(ingredient))) {
                    have.add(result);
                }
            }
        }
        Set<String> names = new HashSet<>();
        have.forEach(item -> names.add(BuiltInRegistries.ITEM.getKey(item).toString()));
        return names;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nobodyGetsStuck(GameTestHelper helper) {
        Set<String> all = reachable(helper, LAND, "minecraft:air");
        for (String item :
                List.of(
                        "slop_metals:bronze_block",
                        "slop_metals:silver_ingot",
                        "slop_metals:steel_block",
                        "slop_metals:cobalt_block",
                        "slop_metals:cobalt_sword",
                        "slop_metals:bloodiron_block",
                        "slop_metals:bloodiron_pickaxe",
                        "minecraft:diamond_pickaxe",
                        "minecraft:emerald",
                        "minecraft:netherite_ingot",
                        "slop_metals:netherite_anvil",
                        "minecraft:diamond_chestplate",
                        "minecraft:mace")) {
            helper.assertTrue(all.contains(item), "No way to " + item);
        }
        // Without any coal, charcoal does it.
        List<String> poor = LAND.stream().filter(name -> !name.contains("coal")).toList();
        helper.assertTrue(
                reachable(helper, poor, "minecraft:air").contains("minecraft:diamond"),
                "No way to diamonds without coal");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noStepCanBeSkipped(GameTestHelper helper) {
        skips(helper, "minecraft:stone_pickaxe", "minecraft:raw_copper");
        skips(helper, "slop_metals:copper_pickaxe", "minecraft:raw_iron");
        skips(helper, "slop_metals:copper_pickaxe", "slop_metals:raw_silver");
        // Steel has no ore, so whoever has iron may go straight to its pickaxe.
        skips(helper, "slop_metals:steel_pickaxe", "minecraft:diamond");
        skips(helper, "slop_metals:steel_pickaxe", "slop_metals:raw_cobalt");
        skips(helper, "slop_metals:steel_pickaxe", "slop_metals:raw_bloodiron");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noFurnaceCanBeSkipped(GameTestHelper helper) {
        skips(helper, "minecraft:blast_furnace", "slop_metals:bronze_ingot");
        skips(helper, "minecraft:blast_furnace", "slop_metals:silver_ingot");
        skips(helper, "minecraft:blast_furnace", "slop_metals:steel_ingot");
        skips(helper, "minecraft:blast_furnace", "slop_metals:cobalt_ingot");
        skips(helper, "minecraft:blast_furnace", "slop_metals:bloodiron_ingot");
        skips(helper, "slop_metals:steel_ingot", "slop_metals:nether_fired_furnace");
        skips(helper, "slop_metals:nether_fired_furnace", "minecraft:netherite_ingot");
        helper.succeed();
    }

    /** The test shapes make a trident of steel, elytra of diamond and a mace of the hardest. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void noAnvilCanBeSkipped(GameTestHelper helper) {
        skips(helper, "minecraft:anvil", "minecraft:trident");
        skips(helper, "minecraft:anvil", "slop_metals:steel_anvil");
        skips(helper, "slop_metals:steel_anvil", "minecraft:elytra");
        skips(helper, "slop_metals:steel_anvil", "slop_metals:netherite_anvil");
        skips(helper, "slop_metals:netherite_anvil", "minecraft:mace");
        for (String piece : List.of("sword", "pickaxe", "chestplate")) {
            skips(helper, "slop_metals:steel_ingot", "minecraft:diamond_" + piece);
        }
        for (String metal : List.of("cobalt", "bloodiron")) {
            for (String tool : List.of("sword", "pickaxe", "axe", "shovel", "hoe")) {
                skips(helper, "slop_metals:steel_ingot", "slop_metals:" + metal + "_" + tool);
            }
        }
        helper.succeed();
    }

    private static void skips(GameTestHelper helper, String without, String next) {
        helper.assertFalse(
                reachable(helper, LAND, without).contains(next), next + " without " + without);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void workshopAdvancements(GameTestHelper helper) {
        try (var miner = new MiningGameTest.Miner(helper, "")) {
            step(helper, miner, "root", "minecraft:wooden_pickaxe");
            step(helper, miner, "stone", "minecraft:stone_pickaxe");
            step(helper, miner, "copper", "slop_metals:copper_pickaxe");
            step(helper, miner, "blast", "minecraft:blast_furnace");
            step(helper, miner, "bronze", "slop_metals:bronze_ingot");
            step(helper, miner, "silver", "slop_metals:silver_ingot");
            step(helper, miner, "anvil", "minecraft:anvil");
            step(helper, miner, "steel", "slop_metals:steel_pickaxe");
            step(helper, miner, "shapes", "slop_metals:steel_anvil");
            step(helper, miner, "deep", "minecraft:diamond_pickaxe");
            step(helper, miner, "fire", "slop_metals:nether_fired_furnace");
            step(helper, miner, "upgrade", "minecraft:netherite_ingot");
            step(helper, miner, "netherite", "slop_metals:netherite_anvil");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void foundToolsSkipSteps(GameTestHelper helper) {
        for (String line : List.of("cobalt", "bloodiron")) {
            try (var miner = new MiningGameTest.Miner(helper, "minecraft:iron_pickaxe")) {
                miner.player().inventoryMenu.broadcastChanges();
                step(helper, miner, "deep", "slop_metals:" + line + "_pickaxe");
                step(
                        helper,
                        miner,
                        "upgrade",
                        line.equals("cobalt")
                                ? "slop_metals:wraithsteel_ingot"
                                : "slop_metals:wrathsteel_ingot");
                var steel =
                        helper.getLevel()
                                .getServer()
                                .getAdvancements()
                                .get(SlopMetals.id("path/steel"));
                helper.assertFalse(
                        miner.player().getAdvancements().getOrStartProgress(steel).isDone(),
                        "Skipped steel was awarded");
            }
        }
        helper.succeed();
    }

    private static void step(
            GameTestHelper helper, MiningGameTest.Miner miner, String name, String item) {
        var node =
                helper.getLevel().getServer().getAdvancements().get(SlopMetals.id("path/" + name));
        helper.assertTrue(node != null && node.value().display().isPresent(), "Missing " + name);
        var player = miner.player();
        var progress = player.getAdvancements().getOrStartProgress(node);
        helper.assertFalse(progress.isDone(), "Early " + name);
        player.getInventory().setItem(0, ChainGameTest.stack(item));
        player.inventoryMenu.broadcastChanges();
        helper.assertTrue(progress.isDone(), "Missing " + name + " for " + item);
    }
}
