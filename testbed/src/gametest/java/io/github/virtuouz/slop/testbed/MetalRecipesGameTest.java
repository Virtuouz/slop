package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.metals.impl.anvil.Shaping;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;

/**
 * The new metals in old recipes, with every recipe of the game and of our mods loaded: they craft,
 * and nothing leads from them back to a metal.
 */
public final class MetalRecipesGameTest implements FabricGameTest {
    /** A metal and how much of it, in nuggets. */
    private record Amount(String metal, int nuggets) {}

    /** A recipe, as far as it matters here: what each slot takes and what comes out. */
    private record Step(ResourceLocation id, List<List<Item>> slots, ItemStack result) {}

    /** Looked up late: the game makes this class before all mods have their items. */
    private static final class Metals {
        static final Map<Item, Amount> ALL = metals();
    }

    /** Which metals may become which other one. Never the other way round. */
    private static final Set<String> ALLOYS =
            Set.of(
                    "iron>steel",
                    "copper>bronze",
                    "tin>bronze",
                    "gold>netherite",
                    "cobalt>wraithsteel",
                    "bloodiron>wrathsteel");

    /** What is made of the new recipes, and how many the game's own recipe gives. */
    private static final Map<String, Integer> WORKSHOP = new LinkedHashMap<>();

    private static final List<String> SILVER =
            List.of("clock", "powered_rail", "light_weighted_pressure_plate");

    static {
        for (String one :
                new String[] {
                    "bucket",
                    "cauldron",
                    "hopper",
                    "piston",
                    "crafter",
                    "stonecutter",
                    "smithing_table",
                    "minecart",
                    "iron_trapdoor",
                    "heavy_weighted_pressure_plate",
                    "chain",
                    "lantern",
                    "soul_lantern",
                    "shears",
                    "compass",
                    "shield",
                    "crossbow"
                }) {
            WORKSHOP.put(one, 1);
        }
        WORKSHOP.put("rail", 16);
        WORKSHOP.put("activator_rail", 6);
        WORKSHOP.put("detector_rail", 6);
        WORKSHOP.put("iron_bars", 16);
        WORKSHOP.put("iron_door", 3);
        WORKSHOP.put("tripwire_hook", 2);
        WORKSHOP.put("armor_workbench", 1);
        WORKSHOP.put("weapon_workbench", 1);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingOfTheNewMetalsBecomesMetalAgain(GameTestHelper helper) {
        List<Step> steps = steps(helper);
        Map<Item, List<Step>> uses = new HashMap<>();
        for (Step step : steps) {
            step.slots().stream()
                    .flatMap(Collection::stream)
                    .distinct()
                    .forEach(item -> uses.computeIfAbsent(item, i -> new ArrayList<>()).add(step));
        }
        // Everything that is made with one of the new metals, and all that is made of that. One
        // ingredient is enough to follow, which finds more than could be crafted, never less.
        Map<Item, String> ways = new HashMap<>();
        ArrayDeque<Item> open = new ArrayDeque<>();
        for (Step step : steps) {
            boolean takes =
                    step.slots().stream()
                            .flatMap(Collection::stream)
                            .anyMatch(MetalRecipesGameTest::isNew);
            Item made = step.result().getItem();
            if (takes
                    && !Metals.ALL.containsKey(made)
                    && ways.putIfAbsent(made, "" + step.id()) == null) {
                open.add(made);
            }
        }
        helper.assertTrue(ways.containsKey(Items.RAIL), "The test didn't see the new recipes");
        // Diamond blades are hammered with steel.
        helper.assertTrue(
                ways.containsKey(item("slop_weapons:blade")), "The test didn't see the anvil");
        while (!open.isEmpty()) {
            Item from = open.remove();
            for (Step step : uses.getOrDefault(from, List.of())) {
                Item made = step.result().getItem();
                String way = ways.get(from) + ", " + step.id();
                helper.assertTrue(!Metals.ALL.containsKey(made), "Metal comes back: " + way);
                if (ways.putIfAbsent(made, way) == null) {
                    open.add(made);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noRecipeBetweenMetalsGainsOrGoesBack(GameTestHelper helper) {
        int seen = 0;
        for (Step step : steps(helper)) {
            Amount made = Metals.ALL.get(step.result().getItem());
            if (made == null) {
                continue;
            }
            int in = 0;
            for (List<Item> slot : step.slots()) {
                int least = Integer.MAX_VALUE;
                for (Item item : slot) {
                    Amount amount = Metals.ALL.get(item);
                    least = Math.min(least, amount == null ? 0 : amount.nuggets());
                    helper.assertTrue(
                            amount == null
                                    || amount.metal().equals(made.metal())
                                    || ALLOYS.contains(amount.metal() + ">" + made.metal()),
                            step.id() + " turns " + item + " into " + step.result());
                }
                in += slot.isEmpty() ? 0 : least;
            }
            // Ores and gear have no metal to count: they are where metal comes from. Gear of the
            // new metals can't get here, as the other test follows it.
            if (in == 0) {
                continue;
            }
            seen++;
            int out = made.nuggets() * step.result().getCount();
            helper.assertTrue(out <= in, step.id() + " makes " + out + " nuggets of " + in);
        }
        helper.assertTrue(seen > 30, "Only " + seen + " recipes between metals");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theNewRecipesCraftAndTheOldOnesStay(GameTestHelper helper) {
        WORKSHOP.forEach((name, vanilla) -> {
            int count = vanilla > 1 ? vanilla * 3 / 2 : 1;
            for (String metal : List.of("bronze", "steel")) {
                crafts(helper, name, "workshop_metal", metal, count);
            }
        });
        crafts(helper, "flint_and_steel", "steel", "steel", 1);
        for (String name : SILVER) {
            crafts(helper, name, "silver", "silver", name.equals("powered_rail") ? 6 : 1);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    @SuppressWarnings("removal")
    public void theMetalUnlocksItsRecipes(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        List<ResourceLocation> rewarded =
                server.getAdvancements().getAllAdvancements().stream()
                        .flatMap(a -> a.value().rewards().recipes().stream())
                        .toList();
        WORKSHOP.keySet().forEach(name -> assertRewarded(helper, rewarded, name, "workshop_metal"));
        SILVER.forEach(name -> assertRewarded(helper, rewarded, name, "silver"));
        assertRewarded(helper, rewarded, "flint_and_steel", "steel");

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ResourceLocation rail = recipe("rail", "workshop_metal");
        helper.assertTrue(!player.getRecipeBook().contains(rail), "Known before the metal");
        ItemStack ingot = new ItemStack(item("slop_metals:bronze_ingot"));
        player.getInventory().add(ingot.copy());
        CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), ingot);
        boolean known = player.getRecipeBook().contains(rail);
        server.getPlayerList().remove(player);
        helper.assertTrue(known, "Bronze doesn't unlock the rail");
        helper.succeed();
    }

    private static void assertRewarded(
            GameTestHelper helper, List<ResourceLocation> rewarded, String name, String suffix) {
        ResourceLocation id = recipe(name, suffix);
        helper.assertTrue(rewarded.contains(id), "Nothing unlocks " + id);
    }

    /** Lays out the recipe with this metal, and with the game's one, and asks what comes out. */
    private static void crafts(
            GameTestHelper helper, String name, String suffix, String metal, int count) {
        var level = helper.getLevel();
        ResourceLocation id = recipe(name, suffix);
        RecipeHolder<?> holder = level.getRecipeManager().byKey(id).orElse(null);
        helper.assertTrue(holder != null, "Missing: " + id);
        Item ingot = item("slop_metals:" + metal + "_ingot");
        Item nugget = item("slop_metals:" + metal + "_nugget");
        RecipeHolder<?> found = find(helper, (CraftingRecipe) holder.value(), ingot, nugget);
        helper.assertTrue(
                found != null && found.id().equals(id),
                id + " with " + metal + " crafts " + (found == null ? "nothing" : found.id()));
        ItemStack result = found.value().getResultItem(level.registryAccess());
        helper.assertTrue(
                BuiltInRegistries.ITEM.getKey(result.getItem()).getPath().equals(name)
                        && result.getCount() == count,
                id + " makes " + result);
        boolean silver = suffix.equals("silver");
        RecipeHolder<?> old =
                find(
                        helper,
                        (CraftingRecipe) holder.value(),
                        silver ? Items.GOLD_INGOT : Items.IRON_INGOT,
                        Items.IRON_NUGGET);
        helper.assertTrue(
                old != null
                        && old.value().getResultItem(level.registryAccess()).is(result.getItem()),
                "The old recipe for " + name + " is gone");
    }

    private static RecipeHolder<CraftingRecipe> find(
            GameTestHelper helper, CraftingRecipe recipe, Item ingot, Item nugget) {
        List<ItemStack> grid = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            ItemStack stack = ItemStack.EMPTY;
            if (!ingredient.isEmpty()) {
                stack = ingredient.getItems()[0];
                for (ItemStack option : ingredient.getItems()) {
                    if (isNew(option.getItem())) {
                        String path = BuiltInRegistries.ITEM.getKey(option.getItem()).getPath();
                        stack = new ItemStack(path.endsWith("_nugget") ? nugget : ingot);
                    }
                }
            }
            grid.add(stack.copy());
        }
        int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : grid.size();
        CraftingInput input = CraftingInput.of(width, grid.size() / width, grid);
        return helper.getLevel()
                .getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .orElse(null);
    }

    /** Every loaded recipe. Those that read what lies in the grid name no result, and no metal. */
    private static List<Step> steps(GameTestHelper helper) {
        List<Step> steps = new ArrayList<>();
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            // A trim leaves the armor what it was.
            if (recipe instanceof SmithingTrimRecipe) {
                continue;
            }
            ItemStack result = recipe.getResultItem(helper.getLevel().registryAccess());
            if (result.isEmpty()) {
                helper.assertTrue(recipe.isSpecial(), "No result to check: " + holder.id());
                continue;
            }
            List<List<Item>> slots = new ArrayList<>();
            if (recipe instanceof SmithingRecipe smithing) {
                List<Item> all = BuiltInRegistries.ITEM.stream().toList();
                slots.add(
                        all.stream()
                                .filter(i -> smithing.isTemplateIngredient(new ItemStack(i)))
                                .toList());
                slots.add(
                        all.stream()
                                .filter(i -> smithing.isBaseIngredient(new ItemStack(i)))
                                .toList());
                slots.add(
                        all.stream()
                                .filter(i -> smithing.isAdditionIngredient(new ItemStack(i)))
                                .toList());
            } else if (recipe instanceof Shaping shaping) {
                // The anvil takes several of a thing from one slot.
                for (Shaping.Part part : shaping.ingredients()) {
                    List<Item> items = items(part.ingredient());
                    slots.addAll(Collections.nCopies(part.count(), items));
                }
            } else {
                for (Ingredient ingredient : recipe.getIngredients()) {
                    if (!ingredient.isEmpty()) {
                        slots.add(items(ingredient));
                    }
                }
            }
            // The game's fireworks and the like name a result, but take what they find.
            if (slots.isEmpty() && recipe.isSpecial()) {
                continue;
            }
            helper.assertTrue(!slots.isEmpty(), "No ingredients to check: " + holder.id());
            steps.add(new Step(holder.id(), slots, result));
        }
        return steps;
    }

    private static List<Item> items(Ingredient ingredient) {
        return Arrays.stream(ingredient.getItems()).map(ItemStack::getItem).toList();
    }

    private static boolean isNew(Item item) {
        Amount amount = Metals.ALL.get(item);
        return amount != null
                && Set.of(
                                "bronze",
                                "steel",
                                "silver",
                                "cobalt",
                                "bloodiron",
                                "wraithsteel",
                                "wrathsteel")
                        .contains(amount.metal());
    }

    private static Map<Item, Amount> metals() {
        Map<Item, Amount> metals = new HashMap<>();
        for (String metal : new String[] {"iron", "gold", "copper", "netherite"}) {
            put(metals, "minecraft:" + metal + "_ingot", metal, 9);
            put(metals, "minecraft:" + metal + "_block", metal, 81);
        }
        for (String metal : new String[] {"iron", "gold", "copper"}) {
            put(metals, "minecraft:raw_" + metal, metal, 9);
            put(metals, "minecraft:raw_" + metal + "_block", metal, 81);
        }
        put(metals, "minecraft:iron_nugget", "iron", 1);
        put(metals, "minecraft:gold_nugget", "gold", 1);
        for (String metal :
                new String[] {
                    "tin",
                    "bronze",
                    "silver",
                    "steel",
                    "cobalt",
                    "bloodiron",
                    "wraithsteel",
                    "wrathsteel"
                }) {
            put(metals, "slop_metals:" + metal + "_ingot", metal, 9);
            put(metals, "slop_metals:" + metal + "_nugget", metal, 1);
            put(metals, "slop_metals:" + metal + "_block", metal, 81);
        }
        for (String metal : new String[] {"tin", "silver", "cobalt", "bloodiron"}) {
            put(metals, "slop_metals:raw_" + metal, metal, 9);
            put(metals, "slop_metals:raw_" + metal + "_block", metal, 81);
        }
        put(metals, "slop_metals:bronze_blend", "bronze", 9);
        put(metals, "slop_metals:steel_blend", "steel", 9);
        return metals;
    }

    private static void put(Map<Item, Amount> metals, String id, String metal, int nuggets) {
        metals.put(item(id), new Amount(metal, nuggets));
    }

    private static Item item(String id) {
        ResourceLocation key = ResourceLocation.parse(id);
        if (!BuiltInRegistries.ITEM.containsKey(key)) {
            throw new IllegalStateException("No item " + id);
        }
        return BuiltInRegistries.ITEM.get(key);
    }

    private static ResourceLocation recipe(String name, String suffix) {
        return ResourceLocation.fromNamespaceAndPath("slop_metals", name + "_from_" + suffix);
    }
}
