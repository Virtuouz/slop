package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.armor.impl.ArmorBase;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.shell.Fit;
import io.github.virtuouz.slop.armor.impl.shell.Refit;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.impl.trait.Metals;
import io.github.virtuouz.slop.weapons.impl.LooseBlade;
import io.github.virtuouz.slop.weapons.impl.NamedWeapons;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantments;

/** The three lines from the level of diamond to that of netherite, at a real smithing table. */
public final class LineUpgradeGameTest implements FabricGameTest {
    /** What each becomes. Anything else than its own is refused. */
    private static final Map<String, String> LINES = new LinkedHashMap<>();

    static {
        LINES.put("slop_weapons:diamond", "slop_weapons:netherite");
        LINES.put("slop_metals:cobalt", "slop_metals:wraithsteel");
        LINES.put("slop_metals:bloodiron", "slop_metals:wrathsteel");
    }

    private static final int WORN = 137;

    private static ResourceLocation id(String id) {
        return ResourceLocation.parse(id);
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM
                .getOptional(id(id))
                .orElseThrow(() -> new IllegalStateException("No item " + id));
    }

    private static ItemStack ingot(String material) {
        String path = id(material).getPath();
        return new ItemStack(
                path.equals("netherite")
                        ? Items.NETHERITE_INGOT
                        : item("slop_metals:" + path + "_ingot"));
    }

    /** What the table makes of it, or nothing. */
    @SuppressWarnings("removal")
    private static ItemStack smith(GameTestHelper helper, ItemStack base, ItemStack ingot) {
        var player = helper.makeMockServerPlayerInLevel();
        SmithingMenu menu =
                new SmithingMenu(
                        1,
                        player.getInventory(),
                        ContainerLevelAccess.create(
                                helper.getLevel(), helper.absolutePos(player.blockPosition())));
        menu.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        menu.getSlot(1).set(base.copy());
        menu.getSlot(2).set(ingot);
        ItemStack made = menu.getSlot(3).getItem().copy();
        helper.getLevel().getServer().getPlayerList().remove(player);
        return made;
    }

    /** As a player has it after a while: enchanted, renamed and used. */
    private static void used(GameTestHelper helper, ItemStack stack) {
        stack.enchant(
                helper.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.UNBREAKING),
                3);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Old Friend"));
        stack.set(DataComponents.REPAIR_COST, 3);
        if (stack.isDamageableItem()) {
            stack.setDamageValue(WORN);
        }
    }

    /** Everything on it but these is what it was. */
    private static void keeps(
            GameTestHelper helper,
            ItemStack before,
            ItemStack after,
            List<DataComponentType<?>> but,
            String what) {
        ItemStack was = before.copy();
        ItemStack is = after.copy();
        for (DataComponentType<?> type : but) {
            was.remove(type);
            is.remove(type);
        }
        helper.assertTrue(ItemStack.matches(was, is), what + ": " + was + " became " + is);
    }

    private static ItemStack weapon(
            HolderLookup.Provider registries, Item item, String blade, String of, String handle) {
        ItemStack stack = new ItemStack(item);
        WeaponData data =
                new WeaponData(
                                0,
                                Optional.of(id("slop_weapons:legendary")),
                                Optional.of(id(of)),
                                Optional.of(id(handle)),
                                Optional.of(id("slop_weapons:" + blade)),
                                Optional.empty(),
                                List.of(new RolledEffect(id("slop_weapons:bleeding"), 0.1)),
                                List.of(id("slop_weapons:blood_debt")),
                                Optional.empty(),
                                WeaponData.VERSION)
                        .withBase(new Base(1.15, 0.95, 1.05, 1.1, 1));
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        Weapons.refresh(stack, registries);
        return stack;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFoundWeaponKeepsEverythingButItsMetal(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        // Whatever is made around a part of metal: weapons, bows, and parts not yet on one.
        List<Map.Entry<Item, String>> kinds =
                List.of(
                        Map.entry(WeaponItems.SWORD, "straight_blade"),
                        Map.entry(WeaponItems.DAGGER, "shiv_blade"),
                        Map.entry(WeaponItems.HAMMER, "maul_head"),
                        Map.entry(WeaponItems.ULTRA_GREATSWORD, "coulter"),
                        Map.entry(WeaponItems.SHORT_BOW, "short_limbs"),
                        Map.entry(WeaponItems.LONG_BOW, "long_limbs"),
                        Map.entry(LooseBlade.ITEM, "coulter"),
                        Map.entry(LooseBlade.ITEM, "short_limbs"),
                        Map.entry(LooseBlade.ITEM, "long_limbs"));
        kinds.forEach(kind ->
                LINES.forEach((from, to) -> {
                    Item item = kind.getKey();
                    String blade = kind.getValue();
                    // With a handle of the same metal, and with one of another, which stays.
                    for (String handle : List.of(from, "slop_weapons:copper")) {
                        String what = from + " " + blade + " on " + handle;
                        ItemStack before = weapon(registries, item, blade, from, handle);
                        used(helper, before);
                        ItemStack after = smith(helper, before, ingot(to));
                        helper.assertFalse(after.isEmpty(), what + " can't be upgraded");
                        WeaponData was = Weapons.data(before);
                        WeaponData is = Weapons.data(after);
                        helper.assertValueEqual(is, was.withMaterial(id(to)), what);
                        helper.assertValueEqual(is.material(), Optional.of(id(to)), what);
                        helper.assertValueEqual(
                                is.handleMaterial(),
                                handle.equals(from) ? Optional.empty() : Optional.of(id(handle)),
                                what + "'s handle");
                        helper.assertValueEqual(
                                after.getDamageValue(),
                                item == LooseBlade.ITEM ? 0 : WORN,
                                what + "'s wear");
                        keeps(
                                helper,
                                before,
                                after,
                                List.of(
                                        WeaponComponent.TYPE,
                                        DataComponents.MAX_DAMAGE,
                                        DataComponents.ATTRIBUTE_MODIFIERS),
                                what);
                        // Exactly what the same find would be of the better metal.
                        ItemStack wanted =
                                weapon(
                                        registries,
                                        item,
                                        blade,
                                        to,
                                        handle.equals(from) ? to : handle);
                        used(helper, wanted);
                        helper.assertTrue(ItemStack.matches(wanted, after), what + " is " + after);
                    }
                }));
        helper.succeed();
    }

    /** Blades, limbs, bows and armor alike, whatever a mod adds: only the smithing table. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingOfTheTopLevelIsMadeFresh(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        int seen = 0;
        for (var recipe : helper.getLevel().getRecipeManager().getRecipes()) {
            ItemStack made = recipe.value().getResultItem(registries);
            Optional<ResourceLocation> of =
                    made.getItem() instanceof ShellArmor
                            ? ShellArmor.fit(made).parts().map(Fit.Parts::material)
                            : Weapons.data(made).material();
            seen += of.isPresent() ? 1 : 0;
            helper.assertFalse(
                    of.filter(id -> LINES.containsValue(id.toString())).isPresent(),
                    recipe.id() + " makes it fresh");
        }
        helper.assertTrue(seen > 30, "Only " + seen + " recipes of gear");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noUpgradeLeavesItsLine(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        LINES.forEach((from, own) ->
                LINES.forEach((other, to) -> {
                    for (String start : List.of(from, own)) {
                        boolean may = start.equals(from) && own.equals(to);
                        String name = id(start).getPath();
                        ItemStack sword =
                                weapon(
                                        registries,
                                        WeaponItems.SWORD,
                                        "straight_blade",
                                        start,
                                        start);
                        helper.assertTrue(
                                smith(helper, sword, ingot(to)).isEmpty() != may,
                                start + " to " + to);
                        for (String tool : List.of("pickaxe", "axe", "shovel", "hoe", "sword")) {
                            String space =
                                    start.startsWith("slop_weapons")
                                            ? "minecraft:"
                                            : "slop_metals:";
                            ItemStack made =
                                    smith(
                                            helper,
                                            new ItemStack(item(space + name + "_" + tool)),
                                            ingot(to));
                            helper.assertTrue(
                                    made.isEmpty() != may, name + " " + tool + " to " + to);
                        }
                        if (start.startsWith("slop_metals")) {
                            ItemStack plate =
                                    plate(registries, start, may || start.equals(from) ? 2 : 3);
                            helper.assertTrue(
                                    smith(helper, plate, ingot(to)).isEmpty() != may,
                                    start + " armor to " + to);
                        }
                    }
                }));
        // Nor does anything below the level of diamond.
        for (String low : List.of("slop_weapons:iron", "slop_weapons:copper")) {
            ItemStack sword = weapon(registries, WeaponItems.SWORD, "straight_blade", low, low);
            for (String to : LINES.values()) {
                helper.assertTrue(smith(helper, sword, ingot(to)).isEmpty(), low + " to " + to);
            }
        }
        helper.succeed();
    }

    /** A tool of the game's kind is an item of its own, so its recipe is the game's. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aToolKeepsWhatIsOnIt(GameTestHelper helper) {
        for (String tool : List.of("pickaxe", "axe", "shovel", "hoe", "sword")) {
            for (var line : Map.of("cobalt", "wraithsteel", "bloodiron", "wrathsteel").entrySet()) {
                ItemStack before = new ItemStack(item("slop_metals:" + line.getKey() + "_" + tool));
                used(helper, before);
                ItemStack after = smith(helper, before, ingot("slop_metals:" + line.getValue()));
                ItemStack wanted =
                        new ItemStack(item("slop_metals:" + line.getValue() + "_" + tool));
                used(helper, wanted);
                helper.assertTrue(ItemStack.matches(after, wanted), tool + " is " + after);
                helper.assertTrue(after.has(DataComponents.FIRE_RESISTANT), tool + " burns");
            }
        }
        helper.succeed();
    }

    private static ItemStack plate(HolderLookup.Provider registries, String metal, double level) {
        return Shells.create(
                registries,
                Shells.CHESTPLATE,
                new Fit.Parts(id("slop_armor:plate"), id(metal)),
                Optional.of(id("slop_armor:burial_cloth")),
                level);
    }

    private static void find(ItemStack stack, double level) {
        new ArmorRoll(
                        Optional.empty(),
                        Optional.of(id("slop_armor:legendary")),
                        List.of(new RolledEffect(id("slop_armor:rooted"), 0.02)),
                        List.of(id("slop_armor:old_grudge")),
                        Optional.of(ArmorBase.of(level, 1.05)))
                .write(stack);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void foundArmorKeepsEverythingButItsMetal(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        LINES.forEach((from, to) -> {
            if (!from.startsWith("slop_metals")) {
                return;
            }
            ItemStack before = plate(registries, from, ArmorBase.DIAMOND);
            find(before, ArmorBase.DIAMOND);
            used(helper, before);
            ItemStack after = smith(helper, before, ingot(to));
            ItemStack wanted = plate(registries, to, ArmorBase.NETHERITE);
            find(wanted, ArmorBase.NETHERITE);
            used(helper, wanted);
            helper.assertTrue(ItemStack.matches(after, wanted), after + ", not " + wanted);
            helper.assertValueEqual(after.getDamageValue(), WORN, "wear of " + from);
            helper.assertValueEqual(Metals.of(after, registries), Map.of(id(to), 1.0), to);
        });
        helper.succeed();
    }

    /** Or the workbench would make netherite armor of iron, for a few ingots and in any line. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void noWorkbenchMakesArmorOfThem(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (String metal : List.of("slop_metals:wraithsteel", "slop_metals:wrathsteel")) {
            ItemStack paid = ingot(metal).copyWithCount(64);
            for (String from : List.of("slop_core:metal", "slop_metals:cobalt", "slop_core:bone")) {
                var refused =
                        Refit.shell(
                                registries,
                                plate(registries, from, 2),
                                paid.copy(),
                                id("slop_armor:mail"));
                helper.assertTrue(
                        refused instanceof Refit.Refused, from + " to " + metal + ": " + refused);
            }
            // What is of it already gets another cut for it.
            var cut =
                    Refit.shell(
                            registries,
                            plate(registries, metal, 3),
                            paid.copy(),
                            id("slop_armor:mail"));
            helper.assertTrue(cut instanceof Refit.Change, metal + " to another cut: " + cut);
            ItemStack made = ((Refit.Change) cut).item();
            helper.assertValueEqual(
                    ShellArmor.fit(made).parts().map(Fit.Parts::material),
                    Optional.of(id(metal)),
                    "material");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aNamedWeaponStaysItsRecipe(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack named =
                NamedWeapons.create(
                                id("slop_weapons:gravemaker"), registries, helper.getLevel().random)
                        .orElseThrow();
        for (String to : LINES.values()) {
            helper.assertTrue(smith(helper, named, ingot(to)).isEmpty(), "Upgraded to " + to);
        }
        helper.succeed();
    }

    /** Ancient debris as for netherite, the metal of their line and something of the Nether. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theirIngotsTakeAncientDebris(GameTestHelper helper) {
        for (var line : Map.of("wraithsteel", "cobalt", "wrathsteel", "bloodiron").entrySet()) {
            var recipe =
                    helper.getLevel()
                            .getRecipeManager()
                            .byKey(id("slop_metals:" + line.getKey() + "_ingot"))
                            .orElseThrow()
                            .value();
            List<Ingredient> takes = recipe.getIngredients();
            ItemStack scrap = new ItemStack(Items.NETHERITE_SCRAP);
            ItemStack metal = new ItemStack(item("slop_metals:" + line.getValue() + "_ingot"));
            helper.assertValueEqual(
                    takes.stream().filter(each -> each.test(scrap)).count(), 4L, "scrap");
            helper.assertValueEqual(
                    takes.stream().filter(each -> each.test(metal)).count(), 3L, "metal");
            helper.assertValueEqual(takes.size(), 8, "things");
        }
        helper.succeed();
    }
}
