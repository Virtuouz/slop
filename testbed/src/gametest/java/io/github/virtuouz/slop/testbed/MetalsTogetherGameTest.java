package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.metals.impl.Metal;
import io.github.virtuouz.slop.metals.impl.anvil.Shaping;
import io.github.virtuouz.slop.weapons.impl.LooseBlade;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Slop Metals with the mods whose things its gates are about. */
public final class MetalsTogetherGameTest implements FabricGameTest {
    private static final BlockPos ORE = new BlockPos(3, 2, 4);

    /** What each ore gives whoever wears four pieces with the rib trim. */
    private static final Map<String, String> MINED =
            Map.of(
                    "minecraft:iron_ore", "minecraft:iron_ingot",
                    "minecraft:copper_ore", "minecraft:copper_ingot",
                    "slop_metals:silver_ore", "slop_metals:raw_silver",
                    "slop_metals:deepslate_silver_ore", "slop_metals:raw_silver",
                    "slop_metals:cobalt_ore", "slop_metals:raw_cobalt",
                    "slop_metals:deepslate_bloodiron_ore", "slop_metals:raw_bloodiron",
                    "minecraft:ancient_debris", "minecraft:ancient_debris");

    /** The trim smelts like a plain furnace, so what needs a hotter one stays raw. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aTrimSmeltsOnlyWhatAPlainFurnaceDoes(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        Wearer wearer = Wearer.join(helper, Wearer.MEDIUM);
        try {
            ArmorTrim rib =
                    new ArmorTrim(
                            registries
                                    .registryOrThrow(Registries.TRIM_MATERIAL)
                                    .getHolderOrThrow(TrimMaterials.IRON),
                            registries
                                    .registryOrThrow(Registries.TRIM_PATTERN)
                                    .getHolderOrThrow(
                                            ResourceKey.create(
                                                    Registries.TRIM_PATTERN,
                                                    ResourceLocation.withDefaultNamespace("rib"))));
            wearer.wearStacks(
                    Wearer.MEDIUM.stream()
                            .map(ItemStack::new)
                            .peek(stack -> stack.set(DataComponents.TRIM, rib))
                            .toList());
            MINED.forEach((ore, expected) -> {
                AABB around = new AABB(helper.absolutePos(ORE)).inflate(3);
                var level = helper.getLevel();
                level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
                helper.setBlock(ORE, BuiltInRegistries.BLOCK.get(ResourceLocation.parse(ore)));
                wearer.player()
                        .setItemInHand(
                                InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
                helper.assertTrue(
                        wearer.player().gameMode.destroyBlock(helper.absolutePos(ORE)),
                        ore + " doesn't break");
                Set<String> found = new TreeSet<>();
                for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, around)) {
                    found.add(BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).toString());
                    item.discard();
                }
                helper.assertValueEqual(found, Set.of(expected), "what is mined from " + ore);
            });
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(wearer.player());
        }
        helper.succeed();
    }

    /** Ore, furnace, anvil, workbench: what each step gives is what the next one takes. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void anIronAndADiamondBowGoFromOreToTheBowString(GameTestHelper helper) {
        ItemStack iron = smelted(helper, mined(helper, Blocks.IRON_ORE));
        ItemStack diamond = mined(helper, Blocks.DIAMOND_ORE);
        // Steel is iron and fuel, blended and blasted.
        ItemStack steel =
                recipe(helper, "slop_metals:steel_ingot_from_blasting_steel_blend")
                        .getResultItem(helper.getLevel().registryAccess());
        string(helper, "iron", shaped(helper, "iron", iron.copyWithCount(3), ItemStack.EMPTY));
        string(
                helper,
                "diamond",
                shaped(helper, "diamond", steel.copyWithCount(2), diamond.copyWithCount(2)));
        helper.succeed();
    }

    private static ItemStack mined(GameTestHelper helper, Block ore) {
        var level = helper.getLevel();
        List<ItemStack> drops =
                Block.getDrops(
                        ore.defaultBlockState(),
                        level,
                        helper.absolutePos(ORE),
                        null,
                        null,
                        new ItemStack(Items.NETHERITE_PICKAXE));
        helper.assertTrue(drops.size() == 1, ore + " gives " + drops);
        return drops.getFirst();
    }

    private static ItemStack smelted(GameTestHelper helper, ItemStack raw) {
        var level = helper.getLevel();
        return level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(raw), level)
                .orElseThrow()
                .value()
                .getResultItem(level.registryAccess())
                .copy();
    }

    private static Recipe<?> recipe(GameTestHelper helper, String id) {
        return helper.getLevel()
                .getRecipeManager()
                .byKey(ResourceLocation.parse(id))
                .orElseThrow()
                .value();
    }

    private static ItemStack shaped(
            GameTestHelper helper, String metal, ItemStack first, ItemStack second) {
        var recipe = (Shaping) recipe(helper, "slop_weapons:shaping/" + metal + "_short_limbs");
        for (Shaping.Part part : recipe.ingredients()) {
            helper.assertTrue(
                    Stream.of(first, second)
                            .anyMatch(stack ->
                                    part.ingredient().test(stack)
                                            && stack.getCount() == part.count()),
                    metal + " limbs don't take " + first + " and " + second);
        }
        return recipe.getResultItem(helper.getLevel().registryAccess()).copy();
    }

    static ItemStack string(GameTestHelper helper, String metal, ItemStack limbs) {
        boolean big = Weapons.data(limbs).blade().orElseThrow().getPath().equals("long_limbs");
        BenchOffer offer =
                BenchTabs.all()
                        .get(Workbench.STRING_TAB)
                        .offer(
                                new BenchView(
                                        helper.getLevel().registryAccess(),
                                        limbs,
                                        new ItemStack(Items.STRING, 3),
                                        new ItemStack(Items.LEATHER),
                                        false),
                                "slop_weapons:bow_grip");
        helper.assertTrue(offer instanceof BenchOffer.Change, metal + ": " + offer);
        ItemStack bow = ((BenchOffer.Change) offer).result();
        helper.assertTrue(
                bow.is(big ? WeaponItems.LONG_BOW : WeaponItems.SHORT_BOW)
                        && Weapons.data(bow).material().orElseThrow().getPath().equals(metal),
                "Strung " + bow);
        return bow;
    }

    /** With Slop Metals blades come from the anvil and from nowhere else. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void bladesAreShapedAndNotCrafted(GameTestHelper helper) {
        var level = helper.getLevel();
        Set<String> shaped = new TreeSet<>();
        for (RecipeHolder<?> recipe : level.getRecipeManager().getRecipes()) {
            ItemStack made = recipe.value().getResultItem(level.registryAccess());
            Item item = made.getItem();
            if (item == WeaponItems.SHORT_BOW || item == WeaponItems.LONG_BOW) {
                helper.assertTrue(
                        Set.of("bone", "wither_bone", "boss_bone", "lapis", "amethyst", "echo")
                                .contains(Weapons.data(made).material().orElseThrow().getPath()),
                        "Crafted whole: " + recipe.id());
            }
            if (!(item instanceof LooseBlade)) {
                continue;
            }
            helper.assertFalse(recipe.value() instanceof CraftingRecipe, "Crafted: " + recipe);
            if (recipe.value() instanceof Shaping shaping) {
                WeaponData data = Weapons.data(made);
                helper.assertTrue(
                        Loaded.get(level.registryAccess(), Metal.REGISTRY, shaping.metal())
                                        .isPresent()
                                && shaping.metal()
                                        .getPath()
                                        .equals(data.material().orElseThrow().getPath()),
                        recipe.id() + " asks for the level of " + shaping.metal());
                helper.assertTrue(
                        shaping.blows() >= 3 && shaping.blows() <= 5,
                        recipe.id() + " takes " + shaping.blows() + " blows");
                if (data.blade().orElseThrow().getPath().endsWith("_limbs")) {
                    helper.assertValueEqual(shaping.blows(), 4, "Blows for " + recipe.id());
                    string(helper, shaping.metal().getPath(), made);
                }
                shaped.add(
                        data.material().orElseThrow().getPath()
                                + " "
                                + data.blade().orElseThrow().getPath());
            }
        }
        Set<String> expected = new TreeSet<>();
        for (String metal :
                // Those beside netherite and netherite itself come only from an upgrade.
                List.of("copper", "iron", "diamond", "cobalt", "bloodiron")) {
            for (String shape : List.of("straight_blade", "shiv_blade", "maul_head", "coulter")) {
                expected.add(metal + " " + shape);
            }
            expected.add(metal + " short_limbs");
            expected.add(metal + " long_limbs");
        }
        helper.assertValueEqual(shaped, expected, "shaped blades");
        helper.succeed();
    }
}
