package io.github.virtuouz.slop.metals.impl;

import io.github.virtuouz.slop.metals.SlopMetals;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;

/** Which tool is right for which block, for the game's, our and another mod's. */
public final class ChainGameTest implements FabricGameTest {
    private static final List<String> VANILLA =
            List.of("wooden", "golden", "stone", "iron", "diamond", "netherite").stream()
                    .map(name -> "minecraft:" + name + "_pickaxe")
                    .toList();

    static ItemStack stack(String id) {
        return new ItemStack(
                BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow());
    }

    static BlockState state(String id) {
        return BuiltInRegistries.BLOCK
                .getOptional(ResourceLocation.parse(id))
                .orElseThrow()
                .defaultBlockState();
    }

    static void without(Runnable test) {
        with(new MetalsConfig(false, true, 40, 240, true, true, true), test);
    }

    public static void with(MetalsConfig config, Runnable test) {
        MetalsConfig before = SlopMetals.CONFIG.get();
        SlopMetals.CONFIG.save(config);
        try {
            test.run();
        } finally {
            SlopMetals.CONFIG.save(before);
        }
    }

    private static void level(GameTestHelper helper, String tool, int level) {
        helper.assertValueEqual(Chain.current().level(stack(tool)), level, "level of " + tool);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everyToolHasItsLevel(GameTestHelper helper) {
        level(helper, "minecraft:stick", 0);
        level(helper, "minecraft:wooden_pickaxe", 0);
        level(helper, "minecraft:golden_pickaxe", 0);
        level(helper, "minecraft:stone_pickaxe", 1);
        level(helper, "slop_metals:copper_pickaxe", 2);
        level(helper, "minecraft:iron_pickaxe", 3);
        level(helper, "slop_metals:steel_pickaxe", 4);
        level(helper, "minecraft:diamond_pickaxe", 5);
        level(helper, "slop_metals:cobalt_pickaxe", 5);
        level(helper, "slop_metals:bloodiron_pickaxe", 5);
        level(helper, "minecraft:netherite_pickaxe", 6);
        level(helper, "slop_metals_test:stone_level_pickaxe", 1);
        level(helper, "slop_metals_test:own_tag_pickaxe", 3);
        level(helper, "slop_metals_test:raised_pickaxe", 4);
        level(helper, "slop_metals_test:diamond_level_pickaxe", 5);
        helper.succeed();
    }

    /** Exactly the tools from this level on are right for the block. */
    private static void needs(GameTestHelper helper, int level, String... blocks) {
        List<String> tools =
                List.of(
                        "minecraft:wooden_pickaxe",
                        "minecraft:golden_pickaxe",
                        "minecraft:stone_pickaxe",
                        "slop_metals:copper_pickaxe",
                        "minecraft:iron_pickaxe",
                        "slop_metals:steel_pickaxe",
                        "minecraft:diamond_pickaxe",
                        "slop_metals:cobalt_pickaxe",
                        "slop_metals:bloodiron_pickaxe",
                        "minecraft:netherite_pickaxe",
                        "slop_metals_test:stone_level_pickaxe",
                        "slop_metals_test:own_tag_pickaxe",
                        "slop_metals_test:raised_pickaxe",
                        "slop_metals_test:diamond_level_pickaxe");
        for (String block : blocks) {
            for (String tool : tools) {
                // It is raised only for what the chain is about, and that is all of these.
                boolean right = Chain.current().level(stack(tool)) >= level;
                helper.assertValueEqual(
                        stack(tool).isCorrectToolForDrops(state(block)),
                        right,
                        tool + " on " + block);
            }
            for (String other : List.of("minecraft:netherite_shovel", "minecraft:stick")) {
                helper.assertFalse(
                        stack(other).isCorrectToolForDrops(state(block)), other + " on " + block);
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachPickaxeOpensTheNextMaterial(GameTestHelper helper) {
        needs(
                helper,
                1,
                "minecraft:copper_ore",
                "minecraft:deepslate_copper_ore",
                "minecraft:raw_copper_block",
                "minecraft:lapis_ore",
                "slop_metals:tin_ore",
                "slop_metals:deepslate_tin_ore",
                "slop_metals_test:other_tin_ore");
        needs(
                helper,
                2,
                "minecraft:iron_ore",
                "minecraft:deepslate_iron_ore",
                "minecraft:raw_iron_block",
                "slop_metals_test:moved_ore");
        needs(
                helper,
                3,
                "minecraft:gold_ore",
                "minecraft:redstone_ore",
                "minecraft:deepslate_emerald_ore",
                "slop_metals:silver_ore",
                "slop_metals:deepslate_silver_ore",
                "slop_metals_test:iron_level_ore");
        needs(
                helper,
                4,
                "minecraft:diamond_ore",
                "minecraft:deepslate_diamond_ore",
                "slop_metals:cobalt_ore",
                "slop_metals:deepslate_bloodiron_ore");
        needs(helper, 5, "minecraft:ancient_debris");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutGatesAllIsAsInTheGame(GameTestHelper helper) {
        without(() -> {
            for (String tool : VANILLA) {
                for (Block block : BuiltInRegistries.BLOCK) {
                    ItemStack stack = stack(tool);
                    BlockState state = block.defaultBlockState();
                    helper.assertValueEqual(
                            stack.isCorrectToolForDrops(state),
                            stack.getItem().isCorrectToolForDrops(stack, state),
                            tool + " on " + block);
                }
            }
            helper.assertTrue(
                    stack("minecraft:stone_pickaxe")
                            .isCorrectToolForDrops(state("minecraft:iron_ore")),
                    "Stone mines iron");
            helper.assertTrue(
                    stack("minecraft:iron_pickaxe")
                            .isCorrectToolForDrops(state("minecraft:diamond_ore")),
                    "Iron mines diamonds");
            helper.assertTrue(
                    stack("slop_metals:steel_pickaxe")
                            .isCorrectToolForDrops(state("minecraft:diamond_ore")),
                    "Steel mines diamonds");
        });
        helper.succeed();
    }

    /** A player with the mod on a server without it, which sends no metals but tags. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutMetalsThereIsNoChain(GameTestHelper helper) {
        Chain none = Chain.read(HolderLookup.Provider.create(Stream.empty()));
        for (String ore : List.of("minecraft:iron_ore", "minecraft:gold_ore")) {
            helper.assertTrue(none.need(state(ore)).isEmpty(), "Something asks for " + ore);
        }
        helper.succeed();
    }

    /** What shares a tag with an ore, such as iron blocks and obsidian, stays as it was. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyOresChange(GameTestHelper helper) {
        Set<String> changed = new TreeSet<>();
        Set<String> kept = new TreeSet<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState state = block.defaultBlockState();
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            if (!id.startsWith("minecraft:")) {
                continue;
            }
            for (String tool : VANILLA) {
                ItemStack stack = stack(tool);
                if (stack.isCorrectToolForDrops(state)
                        != stack.getItem().isCorrectToolForDrops(stack, state)) {
                    changed.add(id + " " + tool.substring("minecraft:".length()));
                }
            }
            if (Chain.current().need(state).isPresent()) {
                kept.add(id.substring("minecraft:".length()));
            }
        }
        helper.assertValueEqual(
                changed,
                Set.of(
                        "minecraft:iron_ore stone_pickaxe",
                        "minecraft:deepslate_iron_ore stone_pickaxe",
                        "minecraft:raw_iron_block stone_pickaxe",
                        "minecraft:diamond_ore iron_pickaxe",
                        "minecraft:deepslate_diamond_ore iron_pickaxe"),
                "what a tool can't mine any more");
        helper.assertValueEqual(
                kept,
                Set.of(
                        "copper_ore",
                        "deepslate_copper_ore",
                        "raw_copper_block",
                        "iron_ore",
                        "deepslate_iron_ore",
                        "raw_iron_block",
                        "gold_ore",
                        "deepslate_gold_ore",
                        "redstone_ore",
                        "deepslate_redstone_ore",
                        "lapis_ore",
                        "deepslate_lapis_ore",
                        "emerald_ore",
                        "deepslate_emerald_ore",
                        "diamond_ore",
                        "deepslate_diamond_ore",
                        "ancient_debris"),
                "what doesn't break under too weak a tool");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mistakesInFilesAreNamed(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        List<String> problems = Chain.read(registries).problems(registries);
        helper.assertValueEqual(problems.size(), 2, "problems in " + problems);
        helper.assertTrue(
                problems.stream()
                        .anyMatch(line ->
                                line.contains("metal/misspelled.json")
                                        && line.contains("pickax: unknown field")),
                "The misspelled field is in " + problems);
        helper.assertTrue(
                problems.stream().anyMatch(line -> line.contains("slop_metals_test:out_of_reach")),
                "The ore that nothing opens is in " + problems);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void newLandHasOurOres(GameTestHelper helper) {
        helper.assertTrue(grows(helper, "plains", "ore_tin"), "Tin in plains");
        helper.assertTrue(grows(helper, "frozen_peaks", "ore_tin"), "Tin in frozen peaks");
        helper.assertTrue(grows(helper, "frozen_peaks", "ore_silver"), "Silver in frozen peaks");
        helper.assertFalse(grows(helper, "plains", "ore_silver"), "Silver in plains");
        helper.assertFalse(grows(helper, "nether_wastes", "ore_tin"), "Tin in the Nether");
        helper.assertTrue(grows(helper, "jagged_peaks", "ore_cobalt"), "Cobalt in jagged peaks");
        helper.assertFalse(grows(helper, "stony_peaks", "ore_cobalt"), "Cobalt in warm mountains");
        helper.assertTrue(grows(helper, "plains", "ore_bloodiron"), "Bloodiron under plains");
        helper.assertFalse(
                grows(helper, "nether_wastes", "ore_bloodiron"), "Bloodiron in the Nether");
        helper.succeed();
    }

    private static boolean grows(GameTestHelper helper, String biome, String ore) {
        Biome found =
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.BIOME)
                        .getOrThrow(
                                ResourceKey.create(
                                        Registries.BIOME,
                                        ResourceLocation.withDefaultNamespace(biome)));
        int step = GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
        return found.getGenerationSettings().features().get(step).stream()
                .anyMatch(feature -> feature.is(SlopMetals.id(ore)));
    }
}
