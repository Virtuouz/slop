package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.weapons.impl.LooseBlade;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponGear;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;

/** A bow's loose limbs: made without Slop Metals at the table, and strung at the workbench. */
public final class LooseLimbsGameTest implements FabricGameTest {
    private static final List<String> METALS = List.of("copper", "iron", "diamond");

    /** The recipes' own patterns, laid into a grid as a player would. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theTableMakesLooseLimbsOfMetal(GameTestHelper helper) {
        for (boolean big : List.of(false, true))
            for (String metal : METALS) {
                ItemStack made = craft(helper, metal, big);
                WeaponData data = Weapons.data(made);
                helper.assertTrue(
                        made.is(LooseBlade.ITEM)
                                && data.material().equals(Optional.of(id(metal)))
                                && data.part(Part.Slot.LIMBS)
                                        .equals(Optional.of(id(big ? "long_limbs" : "short_limbs")))
                                && data.part(Part.Slot.GRIP).isEmpty()
                                && data.base().equals(Optional.of(Base.CRAFTED)),
                        metal + " gave " + made + " " + data);
            }
        helper.succeed();
    }

    /** Three string and a leather, and it is the bow of its metal, at exactly 100 %. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void strungTheyAreThePlainBowOfTheirMetal(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (boolean big : List.of(false, true))
            for (String metal : METALS) {
                ItemStack limbs = craft(helper, metal, big);
                BenchOffer offer = string(helper, limbs, string(5), leather(2));
                helper.assertTrue(offer instanceof BenchOffer.Change, metal + ": " + offer);
                BenchOffer.Change change = (BenchOffer.Change) offer;
                helper.assertTrue(
                        change.materials() == 3 && change.parts() == 1 && change.breaks().isEmpty(),
                        "Takes " + change.materials() + " and " + change.parts());
                ItemStack bow = change.result();
                WeaponData data = Weapons.data(bow);
                helper.assertTrue(
                        bow.is(big ? WeaponItems.LONG_BOW : WeaponItems.SHORT_BOW)
                                && data.material().equals(Optional.of(id(metal)))
                                && data.handleMaterial().isEmpty()
                                && data.part(Part.Slot.LIMBS)
                                        .equals(Optional.of(id(big ? "long_limbs" : "short_limbs")))
                                && data.part(Part.Slot.GRIP).equals(Optional.of(id("bow_grip")))
                                && data.base().equals(Optional.of(Base.CRAFTED))
                                && data.rarity().isEmpty()
                                && data.effects().isEmpty(),
                        "Not the plain bow: " + data);
                ItemStack usual = new ItemStack(big ? WeaponItems.LONG_BOW : WeaponItems.SHORT_BOW);
                usual.set(WeaponComponent.TYPE, WeaponComponent.of(data));
                Weapons.refresh(usual, registries);
                helper.assertTrue(
                        bow.get(DataComponents.ATTRIBUTE_MODIFIERS)
                                        .equals(usual.get(DataComponents.ATTRIBUTE_MODIFIERS))
                                && bow.getMaxDamage() == usual.getMaxDamage(),
                        "Other numbers: " + bow.getComponents());
            }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theBenchWantsBothAndEnoughOfThem(GameTestHelper helper) {
        ItemStack limbs = craft(helper, "iron", false);
        for (List<ItemStack> given :
                List.of(
                        List.of(ItemStack.EMPTY, ItemStack.EMPTY),
                        List.of(string(2), leather(1)),
                        List.of(string(3), ItemStack.EMPTY),
                        List.of(ItemStack.EMPTY, leather(1)),
                        List.of(leather(3), string(3)))) {
            BenchOffer offer = string(helper, limbs, given.get(0), given.get(1));
            helper.assertTrue(offer instanceof BenchOffer.Refused, given + " strung it");
        }
        var registries = helper.getLevel().registryAccess();
        var tab = BenchTabs.all().get(Workbench.STRING_TAB);
        helper.assertTrue(
                tab.takesMaterial(registries, string(1)) && tab.takesPart(registries, leather(1)),
                "The slots don't take them");
        helper.succeed();
    }

    /** Iron belongs to no smithing upgrade line. */
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void ironLimbsAndBowsCannotChangeMetal(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        ItemStack limbs = craft(helper, "iron", false);
        ItemStack bow = ((BenchOffer.Change) string(helper, limbs, string(3), leather(1))).result();
        var payment = new ItemStack(Items.DIAMOND, 64);
        for (ItemStack stack : List.of(limbs, bow)) {
            var view = new BenchView(registries, stack, payment, ItemStack.EMPTY, false);
            helper.assertFalse(
                    BenchTabs.all().get(Workbench.HANDLE_TAB).isFor(view), "Reworked " + stack);
            for (var recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.SMITHING)) {
                helper.assertFalse(
                        recipe.value().isBaseIngredient(stack), recipe.id() + " takes " + stack);
            }
            helper.assertTrue(
                    level.getRecipeManager()
                            .getRecipeFor(
                                    RecipeType.SMITHING,
                                    new SmithingRecipeInput(ItemStack.EMPTY, stack, payment),
                                    level)
                            .isEmpty(),
                    "Upgraded " + stack);
        }
        var strung = new BenchView(registries, bow, string(3), leather(1), false);
        helper.assertFalse(
                BenchTabs.all().get(Workbench.STRING_TAB).isFor(strung), "A bow strung again");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            var reroll = new WeaponGear().reroll().orElseThrow();
            var shards = new ItemStack(Items.AMETHYST_SHARD, 64);
            helper.assertFalse(
                    reroll.accepts(player, limbs, shards) || reroll.accepts(player, bow, shards),
                    "Rerolled at the anvil");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** As with a blade: the bow draws its one roll as its owner takes it, and keeps its base. */
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void takenTheBowIsDrawnForOnce(GameTestHelper helper) {
        ItemStack bow =
                ((BenchOffer.Change)
                                string(helper, craft(helper, "iron", false), string(3), leather(1)))
                        .result();
        DataComponentType<?> undrawn =
                BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(id("undrawn")).orElseThrow();
        helper.assertTrue(bow.has(undrawn), "Drawn at the bench");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            bow.inventoryTick(player.level(), player, 0, false);
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.assertTrue(
                !bow.has(undrawn) && Weapons.data(bow).base().equals(Optional.of(Base.CRAFTED)),
                "Not drawn " + Weapons.data(bow));
        helper.succeed();
    }

    private static BenchOffer string(
            GameTestHelper helper, ItemStack limbs, ItemStack cord, ItemStack wrap) {
        BenchView view =
                new BenchView(helper.getLevel().registryAccess(), limbs.copy(), cord, wrap, false);
        // Through the bench, which refuses what a tab may not change.
        return BenchTabs.all().get(Workbench.STRING_TAB).offer(view, "slop_weapons:bow_grip");
    }

    private static ItemStack craft(GameTestHelper helper, String metal, boolean big) {
        var level = helper.getLevel();
        Map<String, Item> metals =
                Map.of(
                        "copper", Items.COPPER_INGOT,
                        "iron", Items.IRON_INGOT,
                        "diamond", Items.DIAMOND);
        List<String> rows =
                switch (metal) {
                    case "diamond" ->
                            big ? List.of("MS ", "  M", "S  ") : List.of(" M ", "S M", " S ");
                    default -> big ? List.of("M  ", "  M", "M  ") : List.of("M ", " M", "M ");
                };
        List<ItemStack> grid = new ArrayList<>();
        for (String row : rows) {
            for (char c : row.toCharArray()) {
                grid.add(
                        switch (c) {
                            case 'M' -> new ItemStack(metals.get(metal));
                            case 'S' -> new ItemStack(Items.IRON_INGOT);
                            default -> ItemStack.EMPTY;
                        });
            }
        }
        CraftingInput input = CraftingInput.of(rows.getFirst().length(), rows.size(), grid);
        var found = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(
                found.size() == 1
                        && found.getFirst()
                                .id()
                                .equals(id(metal + (big ? "_long_limbs" : "_short_limbs"))),
                metal + " limbs are one of " + found);
        return found.getFirst().value().assemble(input, level.registryAccess());
    }

    private static ItemStack string(int count) {
        return new ItemStack(Items.STRING, count);
    }

    private static ItemStack leather(int count) {
        return new ItemStack(Items.LEATHER, count);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }
}
