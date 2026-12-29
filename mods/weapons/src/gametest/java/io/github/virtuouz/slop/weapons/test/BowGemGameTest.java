package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.weapons.impl.LooseBlade;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponGear;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

public final class BowGemGameTest implements FabricGameTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static ItemStack make(String limbs, String rarity, boolean loose, Base base) {
        boolean big = List.of("long", "ribcage", "harp", "spine", "gallows").contains(limbs);
        var stack =
                new ItemStack(
                        loose
                                ? LooseBlade.ITEM
                                : big ? WeaponItems.LONG_BOW : WeaponItems.SHORT_BOW);
        var data =
                new WeaponData(
                                0,
                                Optional.of(id(rarity)),
                                Optional.of(id("diamond")),
                                Optional.of(id(limbs + "_limbs")),
                                loose ? Optional.empty() : Optional.of(id("bow_grip")),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                WeaponData.VERSION)
                        .withBase(base);
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        return stack;
    }

    private static BenchView view(GameTestHelper h, ItemStack stack, String gem) {
        return new BenchView(
                h.getLevel().registryAccess(), stack, ItemStack.EMPTY, GemItem.of(id(gem)), false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everyShapeTakesGemsByRarity(GameTestHelper h) {
        var tab = BenchTabs.all().get(Workbench.GEM_TAB);
        var access = h.getLevel().registryAccess();
        var shapes =
                access.registryOrThrow(WeaponRegistries.PARTS).keySet().stream()
                        .map(ResourceLocation::getPath)
                        .filter(s -> s.endsWith("_limbs"))
                        .map(s -> s.substring(0, s.length() - 6))
                        .toList();
        h.assertTrue(shapes.size() >= 10, "Missing shapes " + shapes);
        for (String shape : shapes) {
            for (Base base : List.of(Base.CRAFTED, new Base(1.05, 1, 1, 1, 1))) {
                if (base.crafted() && !List.of("short", "long").contains(shape)) continue;
                var rarities = List.of("rare", "epic", "legendary");
                for (int slots = 0; slots < rarities.size(); slots++) {
                    String rarity = rarities.get(slots);
                    var bow = make(shape, rarity, false, base);
                    var debt = view(h, bow, "blood_debt");
                    h.assertTrue(
                            tab.isFor(debt) && tab.rows(debt).size() == slots,
                            shape + " " + rarity);
                    h.assertTrue(
                            tab.offer(debt, Integer.toString(slots)) instanceof BenchOffer.Refused,
                            "Excess slot");
                    if (slots == 0) continue;
                    h.assertTrue(
                            tab.offer(view(h, bow, "giants_grip"), "0")
                                    instanceof BenchOffer.Refused,
                            "Grip " + shape);
                    var set = ((BenchOffer.Change) tab.offer(debt, "0")).result();
                    if (slots == 2)
                        set =
                                ((BenchOffer.Change)
                                                tab.offer(view(h, set, "left_behind_shade"), "1"))
                                        .result();
                    var gems = List.of(id("blood_debt"), id("left_behind_shade")).subList(0, slots);
                    h.assertTrue(
                            Weapons.data(set).equals(Weapons.data(bow).withGems(gems)),
                            shape + " lost its roll");
                    var lines =
                            set.getTooltipLines(
                                    Item.TooltipContext.of(h.getLevel()), null, TooltipFlag.NORMAL);
                    for (var id : gems)
                        h.assertTrue(
                                lines.stream()
                                        .anyMatch(line ->
                                                line.getString()
                                                        .equals(
                                                                GearTooltip.gemName(id)
                                                                        .getString())),
                                "Missing gem " + shape);
                    var sockets = Gems.sockets(access, List.of(set), 2, 2).getFirst();
                    h.assertTrue(
                            sockets.size() == gems.size()
                                    && sockets.stream().allMatch(s -> s.asleep().isEmpty()),
                            shape + " " + sockets);
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void stringingAndUpgradingKeepGems(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        for (String shape : List.of("short", "long")) {
            var limbs = make(shape, "epic", true, Base.CRAFTED);
            var gems = List.of(id("blood_debt"));
            var tab = BenchTabs.all().get(Workbench.GEM_TAB);
            var debt = view(h, limbs, "blood_debt");
            h.assertTrue(tab.isFor(debt) && tab.rows(debt).size() == 1, "Loose gem tab");
            h.assertTrue(
                    tab.offer(view(h, limbs, "giants_grip"), "0") instanceof BenchOffer.Refused,
                    "Grip on loose limbs");
            limbs = ((BenchOffer.Change) tab.offer(debt, "0")).result();
            h.assertTrue(
                    Gems.sockets(access, List.of(limbs), 2, 2).getFirst().isEmpty(),
                    "Active before stringing");
            var view =
                    new BenchView(
                            access,
                            limbs,
                            new ItemStack(Items.STRING, 3),
                            new ItemStack(Items.LEATHER),
                            false);
            var bow =
                    ((BenchOffer.Change)
                                    BenchTabs.all()
                                            .get(Workbench.STRING_TAB)
                                            .offer(view, id("bow_grip").toString()))
                            .result();
            h.assertTrue(Weapons.data(bow).gems().equals(gems), "Lost on stringing");
            for (var stack : List.of(limbs, bow)) {
                var upgraded =
                        new WeaponGear()
                                .withMaterial(stack.copy(), id("netherite"), access)
                                .orElseThrow();
                h.assertTrue(
                        Weapons.data(upgraded)
                                .equals(Weapons.data(stack).withMaterial(id("netherite"))),
                        "Lost on upgrade");
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oldGripStaysButSleeps(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        var bow = make("long", "legendary", false, Base.CRAFTED);
        var grip = GemItem.of(id("giants_grip"));
        h.assertTrue(
                Rework.setGem(access, bow, grip, 0).isPresent() && grip.getCount() == 1,
                "Set a melee gem");
        var old = Weapons.data(bow).withGems(List.of(id("giants_grip")));
        bow.set(WeaponComponent.TYPE, WeaponComponent.of(old));
        var loaded = ItemStack.parse(access, bow.save(access)).orElseThrow();
        var socket = Gems.sockets(access, List.of(loaded), 2, 2).getFirst().getFirst();
        h.assertTrue(
                Weapons.data(loaded).equals(old)
                        && socket.asleep()
                                .orElseThrow()
                                .equals(
                                        net.minecraft.network.chat.Component.translatable(
                                                "tooltip.slop_weapons.asleep.wrong_slot", 2)),
                "Lost or active " + socket);
        h.succeed();
    }
}
