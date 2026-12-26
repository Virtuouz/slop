package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.weapons.impl.PackItems;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.fabricmc.fabric.impl.registry.sync.RegistrySyncManager;
import net.fabricmc.fabric.impl.registry.sync.RemapException;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Head and handle decide the kind of weapon. The kinds here, their parts and their material come
 * from the test pack: files only, no code.
 */
public final class KindGameTest implements FabricGameTest {
    private static final ResourceLocation BONE = id("bone");
    private static final ResourceLocation COPPER = test("copper");
    private static final ResourceLocation SICKLE_BLADE = test("sickle_blade");
    private static final ResourceLocation POLE = test("pole_handle");
    private static final ResourceLocation SHORT_GRIP = id("short_grip");

    @GameTest(template = EMPTY_STRUCTURE)
    public void aPackAddsAHeadAHandleAMaterialAndKindsWithFilesOnly(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        Kinds.Kind sickle = kind(helper, "sickle");
        Kinds.Kind war = kind(helper, "war_sickle");
        helper.assertTrue(sickle.item() instanceof WeaponItem, "No item: " + sickle.item());
        helper.assertTrue(
                sickle.takes(Part.Slot.BLADE, SICKLE_BLADE)
                        && sickle.takes(Part.Slot.HANDLE, SHORT_GRIP)
                        && !sickle.takes(Part.Slot.HANDLE, POLE),
                "Parts of " + sickle);
        // Hands are those of the handle.
        helper.assertTrue(!sickle.twoHanded() && war.twoHanded(), "Hands");

        ItemStack made = weapon(sickle.item(), SICKLE_BLADE, SHORT_GRIP, COPPER);
        Weapons.refresh(made, registries);
        helper.assertTrue(made.getMaxDamage() == 600, "Durability " + made.getMaxDamage());
        helper.assertTrue(
                !made.get(DataComponents.ATTRIBUTE_MODIFIERS).modifiers().isEmpty(), "No damage");
        helper.assertTrue(
                made.canBeEnchantedWith(looting(registries), EnchantingContext.ACCEPTABLE),
                "Takes no enchantments");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherHandleMakesAnotherKindAndKeepsTheRest(GameTestHelper helper) {
        withMenu(
                helper,
                menu -> {
                    RegistryAccess registries = helper.getLevel().registryAccess();
                    ItemStack before = weapon(item("sickle"), SICKLE_BLADE, SHORT_GRIP, BONE);
                    before.setDamageValue(50);
                    before.set(DataComponents.CUSTOM_NAME, Component.literal("Reaper"));
                    before.enchant(looting(registries), 2);
                    Weapons.refresh(before, registries);
                    menu.getSlot(BenchMenu.ITEM).set(before.copy());
                    menu.getSlot(BenchMenu.MATERIAL).set(new ItemStack(Items.GOLD_INGOT, 5));

                    helper.assertTrue(BenchPresses.swap(menu, POLE), "Refused");
                    ItemStack after = menu.getSlot(BenchMenu.ITEM).getItem();
                    helper.assertTrue(after.is(item("war_sickle")), "Became " + after);
                    WeaponData data = Weapons.data(after);
                    helper.assertTrue(
                            data.equals(
                                    Weapons.data(before)
                                            .withPart(Part.Slot.HANDLE, POLE, Optional.of(COPPER))),
                            "More than the handle: " + data);
                    helper.assertTrue(
                            data.material().equals(Optional.of(BONE))
                                    && data.handleMaterial().equals(Optional.of(COPPER)),
                            "Materials: " + data);
                    helper.assertTrue(
                            after.getDamageValue() == 50
                                    && after.getHoverName().getString().equals("Reaper")
                                    && after.getEnchantments().equals(before.getEnchantments()),
                            "Lost something: " + after.getComponents());
                    // Two thirds of 900 and one third of 600.
                    helper.assertTrue(after.getMaxDamage() == 800, "Of " + after.getMaxDamage());
                    helper.assertTrue(
                            menu.getSlot(BenchMenu.MATERIAL).getItem().getCount() == 3, "Cost 2");
                    helper.assertTrue(
                            Weapons.twoHanded(registries, after)
                                    && !Weapons.twoHanded(registries, before),
                            "Hands");

                    // And back, with nothing left of the way there.
                    menu.getSlot(BenchMenu.MATERIAL).set(new ItemStack(Items.BONE, 4));
                    helper.assertTrue(BenchPresses.swap(menu, SHORT_GRIP), "Refused back");
                    ItemStack back = menu.getSlot(BenchMenu.ITEM).getItem();
                    helper.assertTrue(
                            ItemStack.matches(before, back),
                            before.getComponents() + " became " + back.getComponents());
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theBenchSaysWhatItBecomesAndWhatFallsAsleep(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack war =
                weapon(
                        item("war_sickle"),
                        SICKLE_BLADE,
                        POLE,
                        BONE,
                        List.of(new RolledEffect(test("only_war"), 0.1)));
        helper.assertTrue(
                Weapons.effects(war, registries).getFirst().asleep().isEmpty(), "Asleep before");
        BenchOffer offer =
                Rework.offer(
                        new BenchView(
                                registries,
                                war,
                                new ItemStack(Items.BONE, 4),
                                ItemStack.EMPTY,
                                false),
                        Part.Slot.HANDLE,
                        SHORT_GRIP.toString());
        if (!(offer instanceof BenchOffer.Change change)) {
            helper.fail("Refused: " + offer);
            return;
        }
        String says = change.says().toString();
        helper.assertTrue(
                says.contains("workbench.slop_weapons.becomes")
                        && says.contains("item.slop_weapons_test.sickle"),
                says);
        // What is lost comes first, because the screen only has room for two lines.
        String[] lines = change.says().getString().split("\n");
        helper.assertTrue(
                List.of(lines)
                                .subList(0, 5)
                                .equals(
                                        List.of(
                                                "The old handle breaks.",
                                                "Becomes a Sickle.",
                                                "Takes 4 Bone.",
                                                "Damage 7.48, was 6.28",
                                                "Reach 3, was 3.5"))
                        && lines.length == 6,
                "" + List.of(lines));
        helper.assertTrue(
                change.warning().toString().contains("workbench.slop_weapons.falls_asleep"),
                "" + change.warning());
        // Asleep, not gone.
        var effects = Weapons.effects(change.result(), registries);
        helper.assertTrue(
                effects.size() == 1
                        && effects.getFirst()
                                .asleep()
                                .toString()
                                .contains("tooltip.slop_weapons.asleep.kind"),
                "" + effects);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theSamePartOfAnotherMaterialIsASwapToo(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack sword = weapon(WeaponItems.SWORD, id("straight_blade"), SHORT_GRIP, BONE);
        Weapons.refresh(sword, registries);
        refused(helper, sword, new ItemStack(Items.BONE, 9), SHORT_GRIP, "already_fitted");

        ItemStack iron = new ItemStack(Items.IRON_INGOT, 4);
        var no = BenchPresses.swap(registries, sword, iron, SHORT_GRIP);
        helper.assertTrue(no.isEmpty() && iron.isEmpty(), "" + no);
        helper.assertTrue(sword.getMaxDamage() == 1000, "Durability " + sword.getMaxDamage());

        // Of one material again it is saved as it always was.
        no = BenchPresses.swap(registries, sword, new ItemStack(Items.BONE, 4), SHORT_GRIP);
        helper.assertTrue(no.isEmpty(), "" + no);
        String saved = sword.save(registries).toString();
        helper.assertFalse(saved.contains("handle_material"), saved);

        // More wear than the weaker weapon could have, and what makes no kind of weapon.
        sword.setDamageValue(880);
        refused(helper, sword, new ItemStack(Items.GOLD_INGOT, 4), SHORT_GRIP, "too_worn");
        refused(helper, sword, new ItemStack(Items.BONE, 9), id("long_handle"), "does_not_fit");
        helper.succeed();
    }

    /** The item says what a weapon is: parts of other kinds never change it by themselves. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void loadingNeverChangesTheKind(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack odd = weapon(WeaponItems.HAMMER, id("shiv_blade"), SHORT_GRIP, BONE);
        Weapons.refresh(odd, registries);
        ItemStack loaded = ItemStack.parse(registries, odd.save(registries)).orElseThrow();
        Weapons.refresh(loaded, registries);
        helper.assertTrue(
                loaded.is(WeaponItems.HAMMER) && ItemStack.matches(odd, loaded), "" + loaded);

        // This haft's ID says short, but it was always a hammer's.
        ItemStack hammer = weapon(WeaponItems.HAMMER, id("maul_head"), id("short_haft"), BONE);
        var refusal =
                BenchPresses.swap(
                        registries, hammer, new ItemStack(Items.BONE, 4), id("grave_slab"));
        helper.assertTrue(refusal.isEmpty(), "No hammer any more: " + refusal);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anOldPacksKindWithTagsStillWorks(GameTestHelper helper) {
        Kinds.Kind sabre = kind(helper, "old_sabre");
        helper.assertTrue(
                sabre.takes(Part.Slot.BLADE, test("old_blade")) && sabre.blades().size() == 1,
                "" + sabre);
        var refusal =
                BenchPresses.swap(
                        helper.getLevel().registryAccess(),
                        weapon(sabre.item(), test("old_blade"), SHORT_GRIP, BONE),
                        new ItemStack(Items.BONE, 4),
                        test("old_grip"));
        helper.assertTrue(refusal.isEmpty(), "" + refusal);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gapsAndMistakesAreNamed(GameTestHelper helper) {
        Kinds kinds = Kinds.of(helper.getLevel().registryAccess());
        helper.assertTrue(kinds == Kinds.of(helper.getLevel().registryAccess()), "Built twice");
        helper.assertTrue(
                kinds.gaps().contains("slop_weapons_test:curved + long")
                        && kinds.gaps().contains("straight + long")
                        && !kinds.gaps().contains("slop_weapons_test:curved + short"),
                "" + kinds.gaps());
        named(helper, kinds.problems(), "weapon_type/bare.json", "minecraft:shears");

        // The world runs, so none of these stopped the game from starting.
        List<String> items = PackItems.problems();
        helper.assertTrue(items.size() == 3, "" + items);
        String mod = "Slop Weapons tests (slop_weapons_test)";
        named(helper, items, mod, "\"sickle\", but there is");
        named(helper, items, mod, "\"Bad Name\"");
        named(helper, items, mod, "is no name");
        helper.succeed();
    }

    private static void named(GameTestHelper helper, List<String> lines, String... parts) {
        helper.assertTrue(
                lines.stream().anyMatch(line -> List.of(parts).stream().allMatch(line::contains)),
                List.of(parts) + " in " + lines);
    }

    /** Fabric's registry sync turns away players without the pack, and says whose items it is. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aPlayerWithoutThePackIsTurnedAway(GameTestHelper helper) {
        ResourceLocation items = Registries.ITEM.location();
        var sent = RegistrySyncManager.createAndPopulateRegistryMap();
        helper.assertTrue(sent.get(items).containsKey(test("sickle")), "Not told to players");
        try {
            RegistrySyncManager.checkRemoteRemap(sent);
        } catch (RemapException e) {
            helper.fail("With the same mods: " + e.getMessage());
        }

        // An item of a pack that this game lacks.
        var more = new Object2IntOpenHashMap<>(sent.get(items));
        more.put(ResourceLocation.fromNamespaceAndPath("glaive_pack", "glaive"), 1_000_000);
        String said = "";
        try {
            RegistrySyncManager.checkRemoteRemap(Map.of(items, more));
        } catch (RemapException e) {
            said = String.valueOf(e.getText());
        }
        helper.assertTrue(said.contains("glaive_pack"), "Let in, or not told why: " + said);
        helper.succeed();
    }

    private static void refused(
            GameTestHelper helper,
            ItemStack weapon,
            ItemStack payment,
            ResourceLocation part,
            String why) {
        ItemStack before = weapon.copy();
        int count = payment.getCount();
        Optional<Component> said =
                BenchPresses.swap(helper.getLevel().registryAccess(), weapon, payment, part);
        helper.assertTrue(
                said.toString().contains("workbench.slop_weapons." + why), why + ": " + said);
        helper.assertTrue(
                ItemStack.matches(before, weapon) && payment.getCount() == count, "Changed");
    }

    private static ItemStack weapon(
            Item item, ResourceLocation blade, ResourceLocation handle, ResourceLocation material) {
        return weapon(item, blade, handle, material, List.of());
    }

    private static ItemStack weapon(
            Item item,
            ResourceLocation blade,
            ResourceLocation handle,
            ResourceLocation material,
            List<RolledEffect> effects) {
        ItemStack stack = new ItemStack(item);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.5,
                                Optional.of(id("rare")),
                                Optional.of(material),
                                Optional.of(blade),
                                Optional.of(handle),
                                effects,
                                List.of(),
                                Optional.empty(),
                                1)));
        return stack;
    }

    private static Holder<Enchantment> looting(RegistryAccess registries) {
        return registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING);
    }

    private static Kinds.Kind kind(GameTestHelper helper, String name) {
        return Kinds.of(helper.getLevel().registryAccess()).of(test(name)).orElseThrow();
    }

    private static Item item(String name) {
        return BuiltInRegistries.ITEM.get(test(name));
    }

    @SuppressWarnings("removal")
    private static void withMenu(GameTestHelper helper, Consumer<BenchMenu> test) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            test.accept(
                    new BenchMenu(
                            Workbench.MENU, 1, player.getInventory(), ContainerLevelAccess.NULL));
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static ResourceLocation test(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons_test", path);
    }
}
