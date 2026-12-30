package io.github.virtuouz.slop.magic.test;

import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class MagicGemGameTest implements FabricGameTest {
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void booksAndWand(GameTestHelper h) {
        var found = new ItemStack(MagicItems.SPELL_BOOK);
        found.set(MagicItems.PAGES, List.of(ResourceLocation.parse("slop_magic:corpse_candle")));
        var access = h.getLevel().registryAccess();
        var tab = BenchTabs.all().get(Workbench.GEM_TAB);
        var player = h.makeMockServerPlayerInLevel();
        try {
            var menu =
                    new BenchMenu(
                            Workbench.MENU, 1, player.getInventory(), ContainerLevelAccess.NULL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagicItems.WAND));
            for (var stack :
                    List.of(
                            found,
                            new ItemStack(MagicItems.SPELL_BOOK),
                            new ItemStack(MagicItems.WAND),
                            FocusGameTest.epic(new ItemStack(MagicItems.PART_WAND)),
                            FocusGameTest.epic(new ItemStack(MagicItems.STAFF)))) {
                var gem = GemItem.of(ResourceLocation.parse("slop_weapons:left_behind_shade"));
                var view = new BenchView(access, stack, ItemStack.EMPTY, gem, false);
                h.assertTrue(
                        Gems.slots(access, stack, 2) == 1
                                && tab.isFor(view)
                                && tab.rows(view).size() == 1,
                        "No slot " + stack);
                menu.getSlot(BenchMenu.ITEM).set(stack.copy());
                for (String wrong : List.of("giants_grip", "blood_debt")) {
                    var refused = GemItem.of(ResourceLocation.parse("slop_weapons:" + wrong));
                    menu.getSlot(BenchMenu.PART).set(refused);
                    h.assertTrue(
                            tab.offer(menu.view(), "0") instanceof BenchOffer.Refused
                                    && !menu.rework(Workbench.GEM_TAB, "0", Optional.empty())
                                    && refused.getCount() == 1,
                            "Took " + wrong);
                }
                menu.getSlot(BenchMenu.PART).set(gem);
                h.assertTrue(
                        menu.rework(Workbench.GEM_TAB, "0", Optional.empty())
                                && menu.getSlot(BenchMenu.PART).getItem().isEmpty(),
                        "Did not set " + stack);
                var set = ItemStack.parse(access, menu.view().item().save(access)).orElseThrow();
                var shade = ResourceLocation.parse("slop_weapons:left_behind_shade");
                h.assertTrue(
                        Weapons.data(set).equals(Weapons.data(stack).withGems(List.of(shade)))
                                && java.util.Objects.equals(
                                        set.get(MagicItems.PAGES), stack.get(MagicItems.PAGES)),
                        "Lost pages or roll");
                var hand =
                        !stack.is(MagicItems.SPELL_BOOK)
                                ? InteractionHand.MAIN_HAND
                                : InteractionHand.OFF_HAND;
                player.setItemInHand(hand, set);
                h.assertTrue(ActiveGems.of(player).size() == 1, "No active Shade");
                var lines =
                        set.getTooltipLines(
                                Item.TooltipContext.of(h.getLevel()), player, TooltipFlag.NORMAL);
                h.assertTrue(
                        lines.stream()
                                .anyMatch(line ->
                                        line.getString()
                                                .equals(GearTooltip.gemName(shade).getString())),
                        "Missing gem " + lines);
                if (hand == InteractionHand.OFF_HAND)
                    h.assertTrue(
                            MagicItems.pages(player).equals(stack.get(MagicItems.PAGES)),
                            "No longer castable");
                player.setItemInHand(hand, ItemStack.EMPTY);
            }
        } finally {
            h.getLevel().getServer().getPlayerList().remove(player);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void explicitRaritySetsTheLimit(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        for (var item :
                List.of(
                        MagicItems.WAND,
                        MagicItems.SPELL_BOOK,
                        MagicItems.PART_WAND,
                        MagicItems.STAFF)) {
            for (var rarity : List.of("rare", "legendary")) {
                var stack = new ItemStack(item);
                var data =
                        new WeaponData(
                                0,
                                Optional.of(ResourceLocation.parse("slop_weapons:" + rarity)),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                WeaponData.VERSION);
                stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
                var view = new BenchView(access, stack, ItemStack.EMPTY, ItemStack.EMPTY, false);
                h.assertTrue(
                        Gems.slots(access, stack, 1) == (rarity.equals("rare") ? 0 : 1),
                        "Weapon cap ignored");
                if (rarity.equals("rare")) {
                    var requested =
                            new BenchView(
                                    access,
                                    stack,
                                    ItemStack.EMPTY,
                                    GemItem.of(
                                            ResourceLocation.parse(
                                                    "slop_weapons:left_behind_shade")),
                                    false);
                    h.assertTrue(
                            BenchTabs.all().get(Workbench.GEM_TAB).offer(requested, "0")
                                    instanceof BenchOffer.Refused,
                            "Set above rarity");
                }
                h.assertTrue(
                        BenchTabs.all().get(Workbench.GEM_TAB).rows(view).size()
                                == (rarity.equals("rare") ? 0 : 2),
                        "Wrong slots for " + rarity);
            }
        }
        h.succeed();
    }
}
