package io.github.virtuouz.slop.metals.impl;

import static io.github.virtuouz.slop.metals.impl.ChainGameTest.stack;

import io.github.virtuouz.slop.metals.SlopMetals;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/** What melts where, in real furnaces with the real recipes. */
public final class HeatGameTest implements FabricGameTest {
    private static final BlockPos PLACE = new BlockPos(3, 2, 3);
    private static final int INPUT = 0;
    private static final int FUEL = 1;
    private static final int RESULT = 2;

    private static final List<Block> FURNACES =
            List.of(Blocks.FURNACE, Blocks.SMOKER, Blocks.BLAST_FURNACE, NetherFiredFurnace.BLOCK);

    /** What each of {@link #FURNACES} makes of it in how many ticks, or which one it asks for. */
    private static final Map<String, List<String>> MELTS = new LinkedHashMap<>();

    static {
        String nothing = "";
        String blast = "needs minecraft:blast_furnace";
        String nether = "needs slop_metals:nether_fired_furnace";
        for (String metal :
                List.of("minecraft:%siron", "minecraft:%scopper", "slop_metals:%stin")) {
            String slow = metal.formatted("") + "_ingot 200";
            String fast = metal.formatted("") + "_ingot 100";
            MELTS.put(metal.formatted("raw_"), List.of(slow, nothing, fast, fast));
            MELTS.put(metal.formatted("deepslate_") + "_ore", List.of(slow, nothing, fast, fast));
        }
        String silver = "slop_metals:silver_ingot 100";
        for (String from : List.of("raw_silver", "silver_ore", "deepslate_silver_ore")) {
            MELTS.put("slop_metals:" + from, List.of(blast, blast, silver, silver));
        }
        String bronze = "slop_metals:bronze_ingot 100";
        MELTS.put("slop_metals:bronze_blend", List.of(blast, blast, bronze, bronze));
        String steel = "slop_metals:steel_ingot 800";
        MELTS.put("slop_metals:steel_blend", List.of(blast, blast, steel, steel));
        MELTS.put(
                "minecraft:ancient_debris",
                List.of(nether, nether, nether, "minecraft:netherite_scrap 200"));
        MELTS.put(
                "minecraft:beef",
                List.of(
                        "minecraft:cooked_beef 200",
                        "minecraft:cooked_beef 100",
                        nothing,
                        nothing));
        MELTS.put(
                "minecraft:cobblestone", List.of("minecraft:stone 200", nothing, nothing, nothing));
        MELTS.put("minecraft:stick", List.of(nothing, nothing, nothing, nothing));
    }

    private static AbstractFurnaceBlockEntity place(GameTestHelper helper, Block furnace) {
        helper.setBlock(PLACE, Blocks.AIR);
        helper.setBlock(PLACE, furnace);
        return helper.getBlockEntity(PLACE);
    }

    private static void run(GameTestHelper helper, AbstractFurnaceBlockEntity furnace, int ticks) {
        for (int i = 0; i < ticks; i++) {
            AbstractFurnaceBlockEntity.serverTick(
                    helper.getLevel(), furnace.getBlockPos(), helper.getBlockState(PLACE), furnace);
        }
    }

    /** Until something is done, or for longer than anything here takes. */
    private static int melt(GameTestHelper helper, AbstractFurnaceBlockEntity furnace) {
        for (int ticks = 1; ticks <= 1000; ticks++) {
            run(helper, furnace, 1);
            if (!furnace.getItem(RESULT).isEmpty()) {
                return ticks;
            }
        }
        return 0;
    }

    private static String name(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static RecipeType<?> type(Block furnace) {
        return furnace == Blocks.FURNACE
                ? RecipeType.SMELTING
                : furnace == Blocks.SMOKER
                        ? RecipeType.SMOKING
                        : furnace == Blocks.BLAST_FURNACE ? RecipeType.BLASTING : NetherFiring.TYPE;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachFurnaceMeltsWhatItIsHotEnoughFor(GameTestHelper helper) {
        MELTS.forEach((input, results) -> {
            for (int i = 0; i < FURNACES.size(); i++) {
                Block kind = FURNACES.get(i);
                AbstractFurnaceBlockEntity furnace = place(helper, kind);
                furnace.setItem(INPUT, stack(input));
                furnace.setItem(FUEL, new ItemStack(Items.COAL));
                int ticks = melt(helper, furnace);
                String asks =
                        Heat.missing(type(kind), stack(input), helper.getLevel())
                                .map(needed -> "needs " + BuiltInRegistries.BLOCK.getKey(needed))
                                .orElse("");
                String found =
                        ticks == 0 ? asks : name(furnace.getItem(RESULT)) + " " + ticks + asks;
                helper.assertValueEqual(found, results.get(i), input + " in " + kind);
                // What doesn't melt stays, and costs no fuel.
                helper.assertValueEqual(
                        furnace.getItem(INPUT).getCount(), ticks == 0 ? 1 : 0, input + " left");
                helper.assertValueEqual(
                        furnace.getItem(FUEL).getCount(), ticks == 0 ? 1 : 0, "coal left");
                furnace.clearContent();
            }
        });
        helper.succeed();
    }

    /** The furnace of another mod with a kind of recipe that we know nothing about. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void unknownKindsOfFurnacesSayNothing(GameTestHelper helper) {
        for (String input : List.of("slop_metals:raw_silver", "minecraft:ancient_debris")) {
            helper.assertTrue(
                    Heat.missing(RecipeType.CAMPFIRE_COOKING, stack(input), helper.getLevel())
                            .isEmpty(),
                    "It says something about " + input);
        }
        helper.succeed();
    }

    /** The recipes as they would be after a reload with these settings. */
    public static RecipeManager recipes(GameTestHelper helper, MetalsConfig config) {
        RecipeManager recipes = new RecipeManager(helper.getLevel().registryAccess());
        ChainGameTest.with(
                config,
                () ->
                        recipes.reload(
                                        CompletableFuture::completedFuture,
                                        helper.getLevel().getServer().getResourceManager(),
                                        InactiveProfiler.INSTANCE,
                                        InactiveProfiler.INSTANCE,
                                        Runnable::run,
                                        Runnable::run)
                                .join());
        return recipes;
    }

    /** All furnace recipes with their times, by name. */
    private static Map<String, String> cooking(RecipeManager recipes) {
        Map<String, String> found = new TreeMap<>();
        for (RecipeHolder<?> recipe : recipes.getRecipes()) {
            if (recipe.value() instanceof AbstractCookingRecipe cooking) {
                found.put(
                        recipe.id().toString(),
                        BuiltInRegistries.RECIPE_TYPE.getKey(cooking.getType())
                                + " "
                                + cooking.getCookingTime());
            }
        }
        return found;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutGatesAllMeltsAsInTheGame(GameTestHelper helper) {
        Map<String, String> with = cooking(recipes(helper, MetalsConfig.DEFAULT));
        Map<String, String> without =
                cooking(recipes(helper, new MetalsConfig(true, false, 40, 240, true, true, true)));
        Map<String, String> back = new TreeMap<>(without);
        back.entrySet().removeAll(with.entrySet());
        Map<String, String> expected = new TreeMap<>();
        expected.put("minecraft:netherite_scrap", "minecraft:smelting 200");
        expected.put("minecraft:netherite_scrap_from_blasting", "minecraft:blasting 100");
        expected.put(
                "slop_metals:bronze_ingot_from_smelting_bronze_blend", "minecraft:smelting 200");
        expected.put("slop_metals:steel_ingot_from_smelting_steel_blend", "minecraft:smelting 200");
        expected.put("slop_metals:steel_ingot_from_blasting_steel_blend", "minecraft:blasting 100");
        for (String from : List.of("raw_silver", "silver_ore", "deepslate_silver_ore")) {
            expected.put(
                    "slop_metals:silver_ingot_from_smelting_" + from, "minecraft:smelting 200");
        }
        for (String from :
                List.of(
                        "cobalt raw_cobalt",
                        "cobalt cobalt_ore",
                        "bloodiron raw_bloodiron",
                        "bloodiron deepslate_bloodiron_ore")) {
            expected.put(
                    "slop_metals:" + from.replace(" ", "_ingot_from_smelting_"),
                    "minecraft:smelting 200");
        }
        helper.assertValueEqual(back, expected, "what is different without the gates");
        helper.assertTrue(without.keySet().containsAll(with.keySet()), "Something went missing");
        // The two of the game are written anew here, so they have to say the same.
        for (String id : List.of("netherite_scrap", "netherite_scrap_from_blasting")) {
            var recipe =
                    (AbstractCookingRecipe)
                            recipes(
                                            helper,
                                            new MetalsConfig(
                                                    true, false, 40, 240, true, true, true))
                                    .byKey(ResourceLocation.withDefaultNamespace(id))
                                    .orElseThrow()
                                    .value();
            helper.assertTrue(
                    recipe.getIngredients().getFirst().test(stack("minecraft:ancient_debris")),
                    id + " is from debris");
            helper.assertValueEqual(recipe.getExperience(), 2F, "experience of " + id);
            helper.assertValueEqual(
                    name(recipe.getResultItem(helper.getLevel().registryAccess())),
                    "minecraft:netherite_scrap",
                    "result of " + id);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void steelMeltsAsLongAsTheSettingsSay(GameTestHelper helper) {
        helper.assertValueEqual(
                cooking(recipes(helper, new MetalsConfig(true, true, 7, 240, true, true, true)))
                        .get("slop_metals:steel_ingot_from_blasting_steel_blend"),
                "minecraft:blasting 140",
                "7 seconds of steel");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void netherFuelLastsLonger(GameTestHelper helper) {
        var ticks = new LinkedHashMap<String, Integer>();
        for (String fuel :
                List.of("minecraft:coal", "minecraft:blaze_rod", "minecraft:magma_cream")) {
            AbstractFurnaceBlockEntity furnace = place(helper, NetherFiredFurnace.BLOCK);
            // Whatever hoppers may bring is what burns.
            helper.assertTrue(furnace.canPlaceItem(FUEL, stack(fuel)), fuel + " goes in");
            furnace.setItem(INPUT, new ItemStack(Items.ANCIENT_DEBRIS, 64));
            furnace.setItem(FUEL, stack(fuel));
            int burned = 0;
            do {
                run(helper, furnace, 1);
                burned++;
            } while (helper.getBlockState(PLACE).getValue(AbstractFurnaceBlock.LIT));
            ticks.put(fuel, burned - 1);
            furnace.clearContent();
        }
        // The last is one that a pack added, and burns nowhere else.
        helper.assertValueEqual(
                ticks,
                Map.of(
                        "minecraft:coal",
                        800,
                        "minecraft:blaze_rod",
                        4800,
                        "minecraft:magma_cream",
                        4800),
                "how long each burns");
        helper.assertTrue(
                place(helper, NetherFiredFurnace.BLOCK)
                        .canPlaceItem(FUEL, stack("minecraft:stick")),
                "Sticks don't burn");
        helper.assertFalse(
                place(helper, NetherFiredFurnace.BLOCK).canPlaceItem(FUEL, stack("minecraft:dirt")),
                "Dirt burns");
        helper.succeed();
    }

    private static Map<String, Integer> inside(GameTestHelper helper, BlockPos... places) {
        Map<String, Integer> found = new TreeMap<>();
        for (BlockPos place : places) {
            var container = (Container) helper.getBlockEntity(place);
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack stack = container.getItem(i);
                if (!stack.isEmpty()) {
                    found.merge(name(stack), stack.getCount(), Integer::sum);
                }
            }
        }
        return found;
    }

    private static void hopper(
            GameTestHelper helper, BlockPos at, Direction to, ItemStack... items) {
        helper.setBlock(at, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, to));
        HopperBlockEntity hopper = helper.getBlockEntity(at);
        for (int i = 0; i < items.length; i++) {
            hopper.setItem(i, items[i]);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1500)
    public void hoppersServeIt(GameTestHelper helper) {
        BlockPos above = PLACE.above();
        BlockPos side = PLACE.east();
        BlockPos below = PLACE.below();
        helper.setBlock(PLACE, NetherFiredFurnace.BLOCK);
        hopper(helper, below, Direction.DOWN);
        hopper(
                helper,
                side,
                Direction.WEST,
                new ItemStack(Items.DIRT),
                new ItemStack(Items.MAGMA_CREAM, 2));
        hopper(
                helper,
                above,
                Direction.DOWN,
                new ItemStack(Items.ANCIENT_DEBRIS, 3),
                stack("slop_metals:bronze_blend"));
        // Watched all the time, so that nothing is there twice for a moment either.
        helper.onEachTick(() -> {
            Map<String, Integer> all = inside(helper, above, side, PLACE, below);
            int debris =
                    all.getOrDefault("minecraft:ancient_debris", 0)
                            + all.getOrDefault("minecraft:netherite_scrap", 0);
            helper.assertValueEqual(debris, 3, "debris and scrap");
        });
        helper.succeedWhen(() -> {
            helper.assertValueEqual(
                    inside(helper, below),
                    Map.of("minecraft:netherite_scrap", 3, "slop_metals:bronze_ingot", 1),
                    "below");
            helper.assertValueEqual(
                    inside(helper, above, side, PLACE),
                    Map.of("minecraft:dirt", 1, "minecraft:magma_cream", 1),
                    "left");
        });
    }

    /** Debris doesn't wander out of a blast furnace, and waits there for a hotter one. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void whatDoesNotMeltStaysInTheFurnace(GameTestHelper helper) {
        helper.setBlock(PLACE, Blocks.BLAST_FURNACE);
        hopper(helper, PLACE.below(), Direction.DOWN);
        hopper(helper, PLACE.above(), Direction.DOWN, new ItemStack(Items.ANCIENT_DEBRIS, 2));
        hopper(helper, PLACE.east(), Direction.WEST, new ItemStack(Items.COAL, 2));
        helper.runAfterDelay(
                150,
                () -> {
                    helper.assertValueEqual(
                            inside(helper, PLACE),
                            Map.of("minecraft:ancient_debris", 2, "minecraft:coal", 2),
                            "in the furnace");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void comparatorsReadIt(GameTestHelper helper) {
        AbstractFurnaceBlockEntity furnace = place(helper, NetherFiredFurnace.BLOCK);
        List<Integer> signals = new ArrayList<>();
        for (int count : new int[] {0, 1, 64}) {
            furnace.setItem(INPUT, new ItemStack(Items.ANCIENT_DEBRIS, count));
            BlockState state = helper.getBlockState(PLACE);
            helper.assertTrue(state.hasAnalogOutputSignal(), "It has a signal");
            signals.add(state.getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(PLACE)));
        }
        helper.assertValueEqual(signals, List.of(0, 1, 5), "signals");
        furnace.clearContent();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void savingKeepsEverything(GameTestHelper helper) {
        AbstractFurnaceBlockEntity furnace = place(helper, NetherFiredFurnace.BLOCK);
        furnace.setItem(INPUT, new ItemStack(Items.ANCIENT_DEBRIS, 3));
        furnace.setItem(FUEL, new ItemStack(Items.BLAZE_ROD, 2));
        run(helper, furnace, 250);
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = furnace.saveWithFullMetadata(registries);
        furnace.clearContent();

        AbstractFurnaceBlockEntity loaded = place(helper, NetherFiredFurnace.BLOCK);
        loaded.loadWithComponents(saved, registries);
        helper.assertValueEqual(
                inside(helper, PLACE),
                Map.of(
                        "minecraft:ancient_debris",
                        2,
                        "minecraft:blaze_rod",
                        1,
                        "minecraft:netherite_scrap",
                        1),
                "what was loaded");
        helper.assertValueEqual(
                loaded.saveWithFullMetadata(registries), saved, "saved again right away");
        // It goes on where it was, on the same fuel.
        run(helper, loaded, 149);
        helper.assertValueEqual(loaded.getItem(RESULT).getCount(), 1, "scrap a tick early");
        run(helper, loaded, 1);
        helper.assertValueEqual(loaded.getItem(RESULT).getCount(), 2, "scrap");
        helper.assertValueEqual(loaded.getItem(FUEL).getCount(), 1, "blaze rods");
        loaded.clearContent();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void breakingItGivesAllBack(GameTestHelper helper) {
        AbstractFurnaceBlockEntity furnace = place(helper, NetherFiredFurnace.BLOCK);
        ItemStack named = new ItemStack(NetherFiredFurnace.BLOCK);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Old Smoky"));
        furnace.applyComponentsFromItemStack(named);
        furnace.setItem(INPUT, new ItemStack(Items.ANCIENT_DEBRIS, 3));
        furnace.setItem(FUEL, new ItemStack(Items.BLAZE_ROD, 2));
        run(helper, furnace, 200);
        BlockPos at = helper.absolutePos(PLACE);
        BlockState state = helper.getBlockState(PLACE);
        for (ItemStack drop :
                Block.getDrops(
                        state,
                        helper.getLevel(),
                        at,
                        furnace,
                        null,
                        new ItemStack(Items.WOODEN_PICKAXE))) {
            helper.assertTrue(
                    ItemStack.isSameItemSameComponents(drop, named),
                    drop
                            + drop.getComponentsPatch().toString()
                            + " isn't "
                            + named
                            + named.getComponentsPatch());
        }
        helper.assertTrue(state.requiresCorrectToolForDrops(), "It takes a pickaxe");
        helper.assertTrue(
                new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state), "Any pickaxe");
        helper.setBlock(PLACE, Blocks.AIR);
        AABB around = new AABB(at).inflate(3);
        Map<String, Integer> found = new TreeMap<>();
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, around)) {
            found.merge(name(item.getItem()), item.getItem().getCount(), Integer::sum);
            item.discard();
        }
        helper.assertValueEqual(
                found,
                Map.of(
                        "minecraft:ancient_debris",
                        2,
                        "minecraft:blaze_rod",
                        1,
                        "minecraft:netherite_scrap",
                        1),
                "on the ground");
        int experience = 0;
        for (var orb : helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, around)) {
            // Equal ones lie together in one.
            CompoundTag orbs = orb.saveWithoutId(new CompoundTag());
            experience += orbs.getInt("Value") * orbs.getInt("Count");
            orb.discard();
        }
        helper.assertValueEqual(experience, 2, "experience");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itsScreenTakesAndGives(GameTestHelper helper) {
        AbstractFurnaceBlockEntity furnace = place(helper, NetherFiredFurnace.BLOCK);
        try (var miner = new MiningGameTest.Miner(helper, "")) {
            var player = miner.player();
            var level = helper.getLevel();
            helper.getBlockState(PLACE)
                    .useWithoutItem(
                            level,
                            player,
                            new BlockHitResult(
                                    helper.absolutePos(PLACE).getCenter(),
                                    Direction.NORTH,
                                    helper.absolutePos(PLACE),
                                    false));
            helper.assertTrue(
                    player.containerMenu instanceof NetherFiredMenu, "Its screen is open");
            var menu = (NetherFiredMenu) player.containerMenu;
            var inventory = player.getInventory();
            // Slot 30 of the screen is the first of the hotbar.
            Map<String, Integer> goes = new LinkedHashMap<>();
            goes.put("minecraft:ancient_debris", INPUT);
            goes.put("slop_metals:bronze_blend", INPUT);
            goes.put("minecraft:raw_iron", INPUT);
            goes.put("minecraft:coal", FUEL);
            goes.put("minecraft:blaze_rod", FUEL);
            goes.put("minecraft:magma_cream", FUEL);
            goes.forEach((item, slot) -> {
                inventory.setItem(0, stack(item));
                menu.quickMoveStack(player, 30);
                helper.assertTrue(
                        inventory.getItem(0).isEmpty() && name(furnace.getItem(slot)).equals(item),
                        item + " goes to slot " + slot);
                furnace.setItem(slot, ItemStack.EMPTY);
            });

            // From the recipe book, as a click there arrives at the server.
            inventory.setItem(0, new ItemStack(Items.ANCIENT_DEBRIS, 2));
            RecipeHolder<?> scrap =
                    level.getRecipeManager()
                            .byKey(SlopMetals.id("netherite_scrap_from_nether_firing"))
                            .orElseThrow();
            player.awardRecipes(Set.of(scrap));
            menu.handlePlacement(true, scrap, player);
            helper.assertValueEqual(
                    inside(helper, PLACE), Map.of("minecraft:ancient_debris", 2), "from the book");
            helper.assertTrue(inventory.isEmpty(), "Nothing is there twice");

            // What it made gives its experience to whoever takes it.
            furnace.setItem(FUEL, new ItemStack(Items.BLAZE_ROD));
            run(helper, furnace, 400);
            menu.quickMoveStack(player, RESULT);
            helper.assertValueEqual(
                    inventory.countItem(Items.NETHERITE_SCRAP), 2, "scrap for the player");
            helper.assertTrue(inside(helper, PLACE).isEmpty(), "The furnace is empty");
        }
        helper.succeed();
    }

    /** Asked by issue #534: what the way from iron to steel costs in the furnaces. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void steelTakesItsTime(GameTestHelper helper) {
        int[] iron = work(helper, Blocks.FURNACE, "minecraft:raw_iron", 3);
        int[][] blastFurnace = {
            work(helper, Blocks.FURNACE, "minecraft:raw_iron", 5),
            work(helper, Blocks.FURNACE, "minecraft:cobblestone", 3),
            work(helper, Blocks.FURNACE, "minecraft:stone", 3)
        };
        int[] ingots = work(helper, Blocks.BLAST_FURNACE, "minecraft:raw_iron", 3);
        int[] steel = work(helper, Blocks.BLAST_FURNACE, "slop_metals:steel_blend", 3);
        int first = Arrays.stream(blastFurnace).mapToInt(cost -> cost[0]).sum();
        SlopMetals.LOGGER.info(
                "In furnaces: iron pickaxe {} s, blast furnace {} s, steel pickaxe {} + {} s, coal {}",
                iron[0] / 20,
                first / 20,
                ingots[0] / 20,
                steel[0] / 20,
                steel[1]);
        helper.assertValueEqual(iron[0], 600, "ticks for an iron pickaxe");
        helper.assertValueEqual(first, 2200, "ticks for the blast furnace");
        helper.assertValueEqual(ingots[0] + steel[0], 2700, "ticks for a steel pickaxe");
        helper.assertValueEqual(steel[1], 3, "coal for three ingots of steel");
        helper.succeed();
    }

    /** Ticks and coal until all of it is done. */
    private static int[] work(GameTestHelper helper, Block kind, String input, int count) {
        AbstractFurnaceBlockEntity furnace = place(helper, kind);
        furnace.setItem(INPUT, stack(input).copyWithCount(count));
        furnace.setItem(FUEL, new ItemStack(Items.COAL, 64));
        int ticks = 0;
        while (!furnace.getItem(INPUT).isEmpty() && ticks < 10_000) {
            run(helper, furnace, 1);
            ticks++;
        }
        int coal = 64 - furnace.getItem(FUEL).getCount();
        furnace.clearContent();
        return new int[] {ticks, coal};
    }
}
