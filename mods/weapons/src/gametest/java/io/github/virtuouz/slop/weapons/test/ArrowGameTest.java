package io.github.virtuouz.slop.weapons.test;

import static io.github.virtuouz.slop.weapons.impl.arrow.Arrows.id;

import io.github.virtuouz.slop.weapons.impl.arrow.ArrowParts;
import io.github.virtuouz.slop.weapons.impl.arrow.Arrows;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public final class ArrowGameTest implements FabricGameTest {
    private static ItemStack craft(GameTestHelper helper, int width, ItemStack... items) {
        var level = helper.getLevel();
        var input = CraftingInput.of(width, items.length / width, List.of(items));
        var recipes = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipes.size() <= 1, "Overlapping recipes " + recipes);
        return recipes.stream()
                .findFirst()
                .map(r -> r.value().assemble(input, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    private static ItemStack smith(GameTestHelper helper, ItemStack bundle) {
        var level = helper.getLevel();
        var input =
                new SmithingRecipeInput(
                        new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                        bundle,
                        new ItemStack(Items.NETHERITE_INGOT));
        return level.getRecipeManager()
                .getRecipeFor(RecipeType.SMITHING, input, level)
                .map(r -> r.value().assemble(input, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    private static void saved(GameTestHelper helper, ItemStack item) {
        var registries = helper.getLevel().registryAccess();
        var copy = ItemStack.parse(registries, item.save(registries)).orElseThrow();
        helper.assertTrue(ItemStack.matches(copy, item), "Changed on load " + item.getComponents());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void makeBundlesAndFletchBothShafts(GameTestHelper helper) {
        var metals = List.of("copper", "iron", "diamond", "netherite");
        for (boolean hook : List.of(false, true)) {
            for (int i = 0; i < metals.size(); i++) {
                ItemStack metal =
                        new ItemStack(
                                List.of(
                                                Items.COPPER_INGOT,
                                                Items.IRON_INGOT,
                                                Items.DIAMOND,
                                                Items.DIAMOND)
                                        .get(i));
                var flint = new ItemStack(Items.FLINT);
                var bundle =
                        hook
                                ? craft(
                                        helper,
                                        3,
                                        metal,
                                        ItemStack.EMPTY,
                                        metal,
                                        flint,
                                        ItemStack.EMPTY,
                                        flint)
                                : craft(helper, 3, metal, ItemStack.EMPTY, metal);
                helper.assertTrue(
                        bundle.is(Arrows.BUNDLE) && bundle.getCount() == 2, "Bundle of " + metal);
                if (i == 3) {
                    bundle.set(DataComponents.CUSTOM_NAME, Component.literal("Test"));
                    bundle = smith(helper, bundle);
                    helper.assertTrue(
                            bundle.getCount() == 1 && bundle.has(DataComponents.CUSTOM_NAME),
                            "Upgrade one bundle");
                } else if (i < 2)
                    helper.assertTrue(smith(helper, bundle).isEmpty(), "Wrong upgrade");
                saved(helper, bundle);
                var head = id(hook ? "hook" : "broadhead");
                var material = id(metals.get(i));
                helper.assertValueEqual(
                        bundle.get(Arrows.PARTS),
                        new ArrowParts(head, material, Optional.empty()),
                        "Bundle");
                for (boolean bamboo : List.of(true, false)) {
                    var shaft = new ItemStack(bamboo ? Items.BAMBOO : Items.STICK);
                    var arrows = craft(helper, 1, bundle, shaft, new ItemStack(Items.FEATHER));
                    helper.assertTrue(
                            arrows.is(Arrows.ARROW)
                                    && arrows.is(ItemTags.ARROWS)
                                    && arrows.getCount() == 8,
                            "Eight arrows");
                    saved(helper, arrows);
                    helper.assertValueEqual(
                            arrows.get(Arrows.PARTS),
                            new ArrowParts(
                                    head, material, Optional.of(id(bamboo ? "bamboo" : "wood"))),
                            "Parts");
                    var lines = new ArrayList<Component>();
                    arrows.getItem()
                            .appendHoverText(
                                    arrows,
                                    Item.TooltipContext.of(helper.getLevel()),
                                    lines,
                                    TooltipFlag.NORMAL);
                    var effect = (TranslatableContents) lines.get(2).getContents();
                    int tier = i + 1;
                    var expected =
                            hook
                                    ? List.of(
                                            20,
                                            List.of("0.5", "1", "1.5", "2").get(i),
                                            List.of("0.25", "0.5", "0.75", "1").get(i))
                                    : List.of(2 * tier);
                    helper.assertTrue(
                            List.of(effect.getArgs()).equals(expected), "Head tooltip " + lines);
                    var flight = (TranslatableContents) lines.get(3).getContents();
                    helper.assertTrue(
                            List.of(flight.getArgs()).equals(bamboo ? List.of(20, 5) : List.of()),
                            "Shaft tooltip " + lines);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void missingPartsSurvive(GameTestHelper helper) {
        var missing = ResourceLocation.parse("gone:lost");
        var bundle = new ItemStack(Arrows.BUNDLE);
        bundle.set(Arrows.PARTS, new ArrowParts(missing, id("diamond"), Optional.empty()));
        saved(helper, bundle);
        helper.assertTrue(
                smith(helper, bundle).isEmpty()
                        && craft(
                                        helper,
                                        1,
                                        bundle,
                                        new ItemStack(Items.STICK),
                                        new ItemStack(Items.FEATHER))
                                .isEmpty(),
                "Spent an unknown head");
        var arrows = new ItemStack(Arrows.ARROW, 37);
        arrows.set(Arrows.PARTS, new ArrowParts(missing, missing, Optional.of(missing)));
        saved(helper, arrows);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void dungeonsAndQuivers(GameTestHelper helper) {
        var leather = new ItemStack(Items.LEATHER);
        var string = new ItemStack(Items.STRING);
        var quiver = craft(helper, 3, leather, leather, leather, string, string, ItemStack.EMPTY);
        helper.assertTrue(
                quiver.is(Arrows.QUIVER)
                        && id("common").equals(quiver.get(Arrows.RARITY))
                        && quiver.getMaxStackSize() == 1,
                "Common quiver");
        var level = helper.getLevel();
        var params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                        .create(LootContextParamSets.CHEST);
        var table =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
        Set<ResourceLocation> materials = new HashSet<>(), rarities = new HashSet<>();
        for (int i = 1; i <= 256; i++) {
            for (var stack : table.getRandomItems(params, 817134L * i)) {
                if (stack.is(Arrows.ARROW)) {
                    helper.assertValueEqual(stack.getCount(), 8, "Dungeon arrows");
                    materials.add(stack.get(Arrows.PARTS).material());
                }
                if (stack.is(Arrows.QUIVER)) {
                    saved(helper, stack);
                    rarities.add(stack.get(Arrows.RARITY));
                }
            }
        }
        helper.assertTrue(
                materials.equals(Set.of(id("iron"), id("copper")))
                        && rarities.equals(Set.of(id("uncommon"), id("rare"))),
                "Dungeon loot " + materials + rarities);
        helper.succeed();
    }
}
