package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.gear.GearRolls;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.metals.impl.Metal;
import io.github.virtuouz.slop.metals.impl.anvil.MetalAnvil;
import io.github.virtuouz.slop.metals.impl.anvil.Shaping;
import io.github.virtuouz.slop.metals.impl.anvil.Smithing;
import io.github.virtuouz.slop.metals.impl.anvil.Workpiece;
import io.github.virtuouz.slop.weapons.impl.LooseBlade;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.WeaponRoller;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.arrow.ArrowParts;
import io.github.virtuouz.slop.weapons.impl.arrow.Arrows;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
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
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Slop Metals with the mods whose things its gates are about. */
public final class MetalsTogetherGameTest implements FabricGameTest {
    private static final BlockPos ORE = new BlockPos(3, 2, 4);

    @GameTest(template = EMPTY_STRUCTURE)
    public void shapeAndUpgradeArrowheads(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        Map<String, String> upgrades =
                Map.of(
                        "diamond",
                        "minecraft:netherite",
                        "cobalt",
                        "slop_metals:wraithsteel",
                        "bloodiron",
                        "slop_metals:wrathsteel");
        for (String metal : List.of("copper", "iron", "diamond", "cobalt", "bloodiron")) {
            String namespace =
                    metal.equals("cobalt") || metal.equals("bloodiron")
                            ? "slop_metals:"
                            : "minecraft:";
            var material =
                    ResourceLocation.parse(
                            (namespace.equals("minecraft:") ? "slop_weapons:" : namespace) + metal);
            var ingredient =
                    ResourceLocation.parse(
                            namespace + metal + (metal.equals("diamond") ? "" : "_ingot"));
            for (String shape : List.of("broadhead", "hook")) {
                String name = metal + "_" + shape;
                helper.assertTrue(
                        level.getRecipeManager().byKey(weapon(name)).isEmpty(),
                        "Table recipe loaded " + name);
                var shaping = (Shaping) recipe(helper, "slop_weapons:shaping/" + name);
                var laid =
                        new Shaping.Laid(
                                new ItemStack(BuiltInRegistries.ITEM.get(ingredient)),
                                shape.equals("hook")
                                        ? new ItemStack(Items.FLINT)
                                        : ItemStack.EMPTY);
                helper.assertTrue(
                        shaping.matches(laid, level)
                                && shaping.metal()
                                        .equals(ResourceLocation.parse("slop_metals:" + metal)),
                        name);
                var bundle = shaping.assemble(laid, registries);
                helper.assertTrue(bundle.is(Arrows.BUNDLE) && bundle.getCount() == 1, name);
                helper.assertValueEqual(
                        bundle.get(Arrows.PARTS),
                        new ArrowParts(weapon(shape), material, Optional.empty()),
                        name);
                if (!upgrades.containsKey(metal)) continue;
                String next = upgrades.get(metal);
                var input =
                        new SmithingRecipeInput(
                                new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                                bundle,
                                new ItemStack(
                                        BuiltInRegistries.ITEM.get(
                                                ResourceLocation.parse(next + "_ingot"))));
                var upgrade =
                        level.getRecipeManager()
                                .getRecipeFor(RecipeType.SMITHING, input, level)
                                .orElseThrow();
                var upgraded = upgrade.value().assemble(input, registries);
                var parts = upgraded.get(Arrows.PARTS);
                helper.assertValueEqual(
                        parts,
                        new ArrowParts(
                                weapon(shape),
                                ResourceLocation.parse(next.replace("minecraft:", "slop_weapons:")),
                                Optional.empty()),
                        next);
                var effect = parts.effect(registries).orElseThrow();
                helper.assertTrue(
                        shape.equals("hook") ? effect.ticks() == 40 : effect.damage() == 8, next);
            }
        }
        helper.succeed();
    }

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
        // Ornaments share the loose head item, but are crafted even with Slop Metals.
        Set<ResourceLocation> ornaments = new TreeSet<>();
        for (String head : List.of("pronged_crystal", "taloned_orb", "brazier", "halo")) {
            for (String material : List.of("bone", "lapis", "iron", "copper", "diamond")) {
                ornaments.add(
                        ResourceLocation.fromNamespaceAndPath("slop_magic", material + "_" + head));
            }
        }
        for (RecipeHolder<?> recipe : level.getRecipeManager().getRecipes()) {
            ItemStack made = recipe.value().getResultItem(level.registryAccess());
            Item item = made.getItem();
            if (item instanceof LooseBlade || item == WeaponItems.ULTRA_GREATSWORD) {
                helper.assertFalse(
                        Weapons.data(made)
                                .blade()
                                .map(id -> Set.of("ploughshare", "tine").contains(id.getPath()))
                                .orElse(false),
                        "Recipe for a find: " + recipe.id());
            }
            if (item == WeaponItems.SHORT_BOW || item == WeaponItems.LONG_BOW) {
                helper.assertTrue(
                        Set.of("bone", "wither_bone", "boss_bone", "lapis", "amethyst", "echo")
                                .contains(Weapons.data(made).material().orElseThrow().getPath()),
                        "Crafted whole: " + recipe.id());
            }
            if (!(item instanceof LooseBlade)) {
                continue;
            }
            if (ornaments.remove(recipe.id())) {
                WeaponData ornament = Weapons.data(made);
                ResourceLocation head = ornament.blade().orElseThrow();
                ResourceLocation material = ornament.material().orElseThrow();
                helper.assertTrue(
                        recipe.value() instanceof CraftingRecipe
                                && head.getNamespace().equals("slop_magic")
                                && material.equals(weapon(material.getPath()))
                                && recipe.id()
                                        .getPath()
                                        .equals(material.getPath() + "_" + head.getPath()),
                        "Wrong ornament: " + recipe);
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
        helper.assertTrue(ornaments.isEmpty(), "Missing ornament recipes " + ornaments);
        helper.assertValueEqual(shaped, expected, "shaped blades");
        helper.succeed();
    }

    private static ResourceLocation weapon(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shapeAndJoinEveryCoulter(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = Wearer.join(helper, Wearer.MEDIUM).player();
        BlockPos at = new BlockPos(3, 2, 3);
        BlockPos pos = helper.absolutePos(at);
        helper.setBlock(at.east(), Blocks.CAMPFIRE);
        level.random.setSeed(630);
        Set<String> joined = new TreeSet<>();
        try {
            for (var holder : level.getRecipeManager().getRecipes()) {
                if (!(holder.value() instanceof Shaping straight)
                        || !Weapons.data(straight.result())
                                .blade()
                                .equals(Optional.of(weapon("straight_blade")))) continue;
                var id = holder.id().withPath(path -> path.replace("straight_blade", "coulter"));
                var metal = straight.metal();
                var stacks =
                        straight.ingredients().stream()
                                .map(part ->
                                        part.ingredient()
                                                .getItems()[0]
                                                .copyWithCount(2 * part.count()))
                                .toList();
                boolean steel = !Set.of("iron", "copper").contains(metal.getPath());
                var coulter = (Shaping) level.getRecipeManager().byKey(id).orElseThrow().value();
                helper.assertValueEqual(coulter.metal(), metal, "Anvil for " + id);
                for (var stack : stacks) {
                    stack.shrink(1);
                    helper.assertFalse(
                            coulter.matches(
                                    new Shaping.Laid(
                                            stacks.getFirst(),
                                            stacks.size() == 2
                                                    ? stacks.getLast()
                                                    : ItemStack.EMPTY),
                                    level),
                            "Underpaid " + id);
                    stack.grow(1);
                }
                helper.setBlock(at, steel ? MetalAnvil.STEEL : Blocks.ANVIL);
                player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
                var menu = (AnvilMenu) player.containerMenu;
                menu.getSlot(AnvilMenu.INPUT_SLOT).set(stacks.getFirst());
                if (steel) menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(stacks.getLast());
                helper.assertTrue(
                        Smithing.choose(player, new Smithing.Choose(menu.containerId, id, true)),
                        "Cannot shape " + id);
                helper.assertTrue(
                        stacks.stream().allMatch(ItemStack::isEmpty), "Undercharged " + id);
                var piece =
                        level.getEntitiesOfClass(
                                        Workpiece.class,
                                        new AABB(pos).inflate(2),
                                        work -> work.isSmith(player))
                                .getFirst();
                for (int tick = 0; tick < 300 && !piece.isRemoved(); tick++) {
                    piece.tickCount++;
                    piece.tick();
                }
                var inventory = player.getInventory();
                int slot = -1;
                for (int i = 0; i < inventory.getContainerSize(); i++) {
                    if (inventory.getItem(i).is(LooseBlade.ITEM)) {
                        slot = i;
                        break;
                    }
                }
                helper.assertTrue(slot >= 0, "No blade " + id);
                helper.setBlock(at, Workbench.BLOCK);
                player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
                var bench = (BenchMenu) player.containerMenu;
                bench.getSlot(BenchMenu.ITEM).set(inventory.removeItemNoUpdate(slot));
                helper.assertTrue(
                        bench.rework(
                                Workbench.HANDLE_TAB,
                                weapon("long_handle").toString(),
                                Optional.empty()),
                        "Cannot join " + id);
                var made = bench.getSlot(BenchMenu.ITEM).remove(1);
                made.inventoryTick(level, player, 0, false);
                var data = Weapons.data(made);
                helper.assertTrue(
                        made.is(WeaponItems.ULTRA_GREATSWORD)
                                && data.blade().equals(Optional.of(weapon("coulter")))
                                && data.material().orElseThrow().getPath().equals(metal.getPath())
                                && data.base().equals(Optional.of(Base.CRAFTED)),
                        id + " made " + data);
                joined.add(metal.getPath());
                switch (metal.getPath()) {
                    case "diamond" ->
                            checkUpgrade(
                                    helper,
                                    made,
                                    "minecraft:netherite_ingot",
                                    "slop_weapons:netherite");
                    case "cobalt" ->
                            checkUpgrade(
                                    helper,
                                    made,
                                    "slop_metals:wraithsteel_ingot",
                                    "slop_metals:wraithsteel");
                    case "bloodiron" ->
                            checkUpgrade(
                                    helper,
                                    made,
                                    "slop_metals:wrathsteel_ingot",
                                    "slop_metals:wrathsteel");
                }
                player.closeContainer();
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.assertValueEqual(
                joined,
                Set.of("copper", "iron", "diamond", "cobalt", "bloodiron"),
                "Joined Coulters");
        helper.succeed();
    }

    private static void checkUpgrade(
            GameTestHelper helper, ItemStack made, String ingot, String target) {
        var level = helper.getLevel();
        var input =
                new SmithingRecipeInput(
                        new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                        made,
                        new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(ingot))));
        var recipe =
                level.getRecipeManager()
                        .getRecipeFor(RecipeType.SMITHING, input, level)
                        .orElseThrow();
        var upgraded = recipe.value().assemble(input, level.registryAccess());
        var data = Weapons.data(upgraded);
        helper.assertTrue(
                upgraded.is(WeaponItems.ULTRA_GREATSWORD)
                        && data.material().equals(Optional.of(ResourceLocation.parse(target)))
                        && data.blade().equals(Optional.of(weapon("coulter")))
                        && data.base().equals(Optional.of(Base.CRAFTED)),
                target + " upgrade gave " + data);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bothGreatBladesTurnUpInEveryMaterial(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var random = RandomSource.create(630);
        var request =
                new LootRequest(
                        Optional.of(new ScoreRange(0, 265)),
                        Optional.of(weapon("ultra_greatsword")),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.of(GearSource.CHEST));
        Set<String> missing = new TreeSet<>();
        for (var material : GearRolls.all(registries, WeaponRegistries.MATERIALS)) {
            if (material.value().weight() > 0 && material.value().hasItems()) {
                for (String blade : List.of("ploughshare", "tine"))
                    missing.add(blade + " " + material.id());
            }
        }
        helper.assertTrue(
                missing.contains("tine slop_metals:cobalt")
                        && missing.contains("tine slop_metals:bloodiron"),
                "Missing metals");
        for (int i = 0; i < 2000 && !missing.isEmpty(); i++) {
            var data = Weapons.data(WeaponRoller.roll(request, registries, random).orElseThrow());
            missing.remove(
                    data.blade().orElseThrow().getPath() + " " + data.material().orElseThrow());
        }
        helper.assertTrue(missing.isEmpty(), "Never found " + missing);
        helper.succeed();
    }
}
