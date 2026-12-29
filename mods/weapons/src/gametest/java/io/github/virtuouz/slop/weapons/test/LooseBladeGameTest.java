package io.github.virtuouz.slop.weapons.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.weapons.impl.LooseBlade;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** Blades that players make: plain, joined with a handle, and drawn for once. */
public final class LooseBladeGameTest implements FabricGameTest {
    private static final List<String> SHAPES =
            List.of("straight_blade", "shiv_blade", "maul_head", "coulter");
    private static final Map<String, Item> METALS =
            Map.of(
                    "copper", Items.COPPER_INGOT,
                    "iron", Items.IRON_INGOT,
                    "diamond", Items.DIAMOND,
                    "netherite", Items.NETHERITE_INGOT);
    private static final int MANY = 2000;

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachIsCraftedWithoutTakingAnotherRecipesPlace(GameTestHelper helper) {
        for (String shape : SHAPES) {
            for (String metal : METALS.keySet()) {
                ItemStack made = craft(helper, metal, shape);
                helper.assertTrue(
                        made.is(LooseBlade.ITEM) && Weapons.data(made).equals(plain(metal, shape)),
                        metal + " " + shape + " gave " + made + " " + Weapons.data(made));
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyThePlainGreatBladeHasARecipe(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();
        for (var holder : recipes.getRecipes()) {
            var result = holder.value().getResultItem(level.registryAccess());
            if (result.is(LooseBlade.ITEM) || result.is(WeaponItems.ULTRA_GREATSWORD)) {
                var blade = Weapons.data(result).blade();
                helper.assertFalse(
                        blade.equals(Optional.of(id("ploughshare")))
                                || blade.equals(Optional.of(id("tine"))),
                        "Recipe for a find: " + holder.id());
            }
        }
        for (String metal : METALS.keySet()) {
            var straight = recipes.byKey(id(metal + "_straight_blade")).orElseThrow().value();
            var coulter = recipes.byKey(id(metal + "_coulter")).orElseThrow().value();
            for (var ingredient : straight.getIngredients()) {
                if (ingredient.isEmpty()) continue;
                ItemStack sample = ingredient.getItems()[0];
                helper.assertValueEqual(
                        coulter.getIngredients().stream().filter(i -> i.test(sample)).count(),
                        2 * straight.getIngredients().stream().filter(i -> i.test(sample)).count(),
                        metal + " cost of " + sample);
            }
        }
        helper.succeed();
    }

    /** Its numbers are its material's to the last digit, with any handle and without paying. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void joinedItIsThePlainWeaponOfItsMetal(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (String shape : SHAPES) {
            for (String metal : METALS.keySet()) {
                ItemStack loose = loose(plain(metal, shape));
                var handles = Rework.offered(registries, loose);
                helper.assertTrue(handles.size() >= 2, shape + " takes only " + handles);
                for (var handle : handles) {
                    BenchOffer.Change change = join(helper, loose, handle.id(), ItemStack.EMPTY);
                    helper.assertTrue(
                            change.materials() == 0 && change.breaks().isEmpty(), "Not free");
                    ItemStack made = change.result();
                    helper.assertTrue(made.getItem() instanceof WeaponItem, "Made " + made);
                    WeaponData data = Weapons.data(made);
                    helper.assertTrue(
                            data.base().equals(Optional.of(Base.CRAFTED))
                                    && data.rarity().isEmpty()
                                    && data.effects().isEmpty(),
                            "Not plain: " + data);
                    // As a weapon that says nothing about its base, which is 100 % too.
                    ItemStack usual = new ItemStack(made.getItem());
                    usual.set(WeaponComponent.TYPE, WeaponComponent.of(data));
                    Weapons.refresh(usual, registries);
                    helper.assertTrue(
                            made.get(DataComponents.ATTRIBUTE_MODIFIERS)
                                            .equals(usual.get(DataComponents.ATTRIBUTE_MODIFIERS))
                                    && made.getMaxDamage() == usual.getMaxDamage(),
                            "Other numbers: " + made.getComponents());
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void takenItRollsLikeEverythingCrafted(GameTestHelper helper) {
        withPlayer(
                helper,
                player -> {
                    player.level().random.setSeed(535);
                    Map<String, Integer> rolled = new HashMap<>();
                    for (int i = 0; i < MANY; i++) {
                        ItemStack sword = joined(helper);
                        WeaponData shown = Weapons.data(sword);
                        carry(sword, player);
                        WeaponData data = Weapons.data(sword);
                        rolled.merge(
                                data.rarity().map(ResourceLocation::getPath).orElse("none"),
                                1,
                                Integer::sum);
                        helper.assertTrue(
                                data.base().equals(Optional.of(Base.CRAFTED)), "Base " + data);
                        helper.assertTrue(
                                data.rarity().isPresent() || data.equals(shown), "Changed " + data);
                    }
                    double share = 1 - rolled.getOrDefault("none", 0) / (double) MANY;
                    helper.assertTrue(share > 0.21 && share < 0.29, "A quarter: " + rolled);
                    helper.assertTrue(
                            rolled.containsKey("rare")
                                    && !rolled.containsKey("epic")
                                    && !rolled.containsKey("legendary"),
                            "At most Rare: " + rolled);
                });
    }

    /** However often it is carried, saved or gets another handle. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingGivesItASecondRoll(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        withPlayer(
                helper,
                player -> {
                    player.level().random.setSeed(536);
                    for (int i = 0; i < 100; i++) {
                        ItemStack sword = joined(helper);
                        helper.assertTrue(sword.has(undrawn()), "Drawn at the bench");
                        // Another handle before anybody took it is still the same weapon.
                        sword = join(helper, sword, id("long_grip"), bones()).result();
                        carry(sword, player);
                        helper.assertFalse(sword.has(undrawn()), "Still to be drawn");
                        Optional<ResourceLocation> rarity = Weapons.data(sword).rarity();
                        for (int again = 0; again < 20; again++) {
                            ResourceLocation handle =
                                    id(again % 2 == 0 ? "short_grip" : "long_grip");
                            sword = join(helper, sword, handle, bones()).result();
                            sword =
                                    ItemStack.parse(registries, sword.save(registries))
                                            .orElseThrow();
                            helper.assertFalse(sword.has(undrawn()), "To be drawn again");
                            carry(sword, player);
                            helper.assertTrue(
                                    Weapons.data(sword).rarity().equals(rarity),
                                    rarity + " became " + Weapons.data(sword).rarity());
                        }
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFoundBladeKeepsWhatItRolled(GameTestHelper helper) {
        Base good = new Base(1.15, 1.02, 1.02, 1.1, 1.05);
        withPlayer(
                helper,
                player -> {
                    for (WeaponData found :
                            List.of(
                                    plain("iron", "hook_blade").withBase(good),
                                    plain("iron", "grave_slab").withBase(good))) {
                        ItemStack loose = loose(found);
                        ResourceLocation handle =
                                Rework.offered(player.registryAccess(), loose).getFirst().id();
                        ItemStack made = join(helper, loose, handle, bones()).result();
                        helper.assertFalse(made.has(undrawn()), "To be drawn for");
                        carry(made, player);
                        WeaponData data = Weapons.data(made);
                        helper.assertTrue(
                                data.base().equals(Optional.of(good))
                                        && data.blade().equals(found.blade())
                                        && data.material().equals(found.material())
                                        && data.rarity().isEmpty(),
                                "Not as found: " + data);
                    }
                });
    }

    private static ItemStack joined(GameTestHelper helper) {
        return join(
                        helper,
                        loose(plain("iron", "straight_blade")),
                        id("short_grip"),
                        ItemStack.EMPTY)
                .result();
    }

    private static BenchOffer.Change join(
            GameTestHelper helper, ItemStack item, ResourceLocation handle, ItemStack payment) {
        BenchView view =
                new BenchView(
                        helper.getLevel().registryAccess(),
                        item.copy(),
                        payment,
                        ItemStack.EMPTY,
                        false);
        // Through the bench, which refuses what a tab may not change.
        BenchOffer offer = BenchTabs.all().get(Workbench.HANDLE_TAB).offer(view, handle.toString());
        helper.assertTrue(offer instanceof BenchOffer.Change, item + ", " + handle + ": " + offer);
        return (BenchOffer.Change) offer;
    }

    /** The recipe's own pattern, laid into a grid as a player would. */
    private static ItemStack craft(GameTestHelper helper, String metal, String shape) {
        var level = helper.getLevel();
        ResourceLocation file = id("recipe/" + metal + "_" + shape + ".json");
        JsonObject recipe;
        try (Reader reader = open(helper, file)) {
            recipe = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(file.toString(), e);
        }
        var rows = recipe.getAsJsonArray("pattern");
        int width = rows.get(0).getAsString().length();
        List<ItemStack> grid = new ArrayList<>();
        for (var row : rows) {
            for (char c : row.getAsString().toCharArray()) {
                grid.add(
                        switch (c) {
                            case 'M' -> new ItemStack(METALS.get(metal));
                            case 'S' -> new ItemStack(Items.IRON_INGOT);
                            default -> ItemStack.EMPTY;
                        });
            }
        }
        CraftingInput input = CraftingInput.of(width, rows.size(), grid);
        var found = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(found.size() == 1, file + " is one of " + found);
        return found.getFirst().value().assemble(input, level.registryAccess());
    }

    private static Reader open(GameTestHelper helper, ResourceLocation file) throws IOException {
        Resource resource =
                helper.getLevel().getServer().getResourceManager().getResourceOrThrow(file);
        return new InputStreamReader(resource.open(), StandardCharsets.UTF_8);
    }

    private static void carry(ItemStack weapon, ServerPlayer player) {
        weapon.inventoryTick(player.level(), player, 0, false);
    }

    private static DataComponentType<?> undrawn() {
        return BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(id("undrawn")).orElseThrow();
    }

    private static ItemStack bones() {
        return new ItemStack(Items.BONE, 4);
    }

    private static ItemStack loose(WeaponData data) {
        ItemStack stack = new ItemStack(LooseBlade.ITEM);
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        return stack;
    }

    private static WeaponData plain(String metal, String shape) {
        ItemStack stack =
                ItemStack.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        "{'id':'slop_weapons:blade','components':"
                                                + "{'slop_weapons:weapon':{'base':{'crafted':true},"
                                                + "'material':'slop_weapons:"
                                                + metal
                                                + "','blade':'slop_weapons:"
                                                + shape
                                                + "'}}}"))
                        .getOrThrow();
        return Weapons.data(stack);
    }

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
}
