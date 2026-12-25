package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.ArmorWorkbench;
import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** With both mods, either bench takes weapons and armor. */
public final class BenchesTogetherGameTest implements FabricGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final ResourceLocation ANYWHERE = id("testbed_anywhere");
    private static final ResourceLocation DEBT = id("blood_debt");

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWeaponWorkbenchTakesBoth(GameTestHelper helper) {
        both(helper, Workbench.BLOCK);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theArmorWorkbenchTakesBoth(GameTestHelper helper) {
        both(helper, ArmorWorkbench.BLOCK);
    }

    @SuppressWarnings("removal")
    private static void both(GameTestHelper helper, Block bench) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            helper.setBlock(AT, bench);
            Vec3 beside = helper.absoluteVec(new Vec3(1.5, 2, 2.5));
            player.teleportTo(beside.x, beside.y, beside.z);
            BlockPos pos = helper.absolutePos(AT);
            player.openMenu(helper.getBlockState(AT).getMenuProvider(helper.getLevel(), pos));
            BenchMenu menu = (BenchMenu) player.containerMenu;

            player.getInventory().setItem(0, new ItemStack(WeaponItems.SWORD));
            player.getInventory().getItem(0).set(WeaponComponent.TYPE, WeaponComponent.of(sword()));
            player.getInventory().setItem(1, new ItemStack(Items.BONE, 4));
            player.getInventory().setItem(2, GemItem.of(ANYWHERE).copyWithCount(3));
            for (int i = 0; i < 3; i++) {
                menu.clicked(BenchMenu.OWN_SLOTS + 27 + i, 0, ClickType.QUICK_MOVE, player);
            }
            tabs(helper, menu, Workbench.BLADE_TAB, Workbench.HANDLE_TAB, Workbench.GEM_TAB);
            press(helper, menu, Workbench.HANDLE_TAB, id("long_grip").toString());
            press(helper, menu, Workbench.GEM_TAB, "0");
            WeaponData after = Weapons.data(menu.getSlot(BenchMenu.ITEM).getItem());
            helper.assertTrue(
                    after.handle().equals(Optional.of(id("long_grip")))
                            && after.gems().equals(List.of(ANYWHERE)),
                    "" + after);

            ItemStack plate = new ItemStack(Items.NETHERITE_CHESTPLATE);
            new ArmorRoll(
                            Optional.of(4),
                            Optional.of(ResourceLocation.parse("slop_armor:epic")),
                            List.of(),
                            List.of())
                    .write(plate);
            menu.getSlot(BenchMenu.ITEM).set(ItemStack.EMPTY);
            helper.assertTrue(menu.getSlot(BenchMenu.ITEM).mayPlace(plate), "Takes no armor");
            menu.getSlot(BenchMenu.ITEM).set(plate);
            tabs(helper, menu, ArmorWorkbench.GEM_TAB);
            press(helper, menu, ArmorWorkbench.GEM_TAB, "0");
            gems(helper, menu, ANYWHERE);
            // A gem for weapons stays out, and the tabs of weapons do nothing to armor.
            menu.getSlot(BenchMenu.PART).set(GemItem.of(DEBT));
            for (ResourceLocation tab : BenchTabs.all().keySet()) {
                helper.assertFalse(menu.rework(tab, "0", Optional.of(ANYWHERE)), "Set by " + tab);
            }
            gems(helper, menu, ANYWHERE);
        } finally {
            player.getInventory().clearContent();
            player.containerMenu = player.inventoryMenu;
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void press(
            GameTestHelper helper, BenchMenu menu, ResourceLocation tab, String row) {
        BenchOffer offer = BenchTabs.all().get(tab).offer(menu.view(), row);
        helper.assertTrue(
                offer instanceof BenchOffer.Change change && menu.rework(tab, row, change.breaks()),
                tab + " " + row + ": " + offer);
    }

    private static void tabs(GameTestHelper helper, BenchMenu menu, ResourceLocation... wanted) {
        List<ResourceLocation> found =
                BenchMenu.tabs(menu.view()).stream().map(entry -> entry.getKey()).toList();
        helper.assertTrue(found.equals(List.of(wanted)), "Tabs " + found);
    }

    private static void gems(GameTestHelper helper, BenchMenu menu, ResourceLocation gem) {
        List<ResourceLocation> found =
                ArmorRoll.read(menu.getSlot(BenchMenu.ITEM).getItem()).orElseThrow().gems();
        helper.assertTrue(found.equals(List.of(gem)), "Gems " + found);
    }

    private static WeaponData sword() {
        return new WeaponData(
                0.5,
                Optional.of(id("epic")),
                Optional.of(id("bone")),
                Optional.of(id("straight_blade")),
                Optional.of(id("short_grip")),
                List.of(),
                List.of(),
                Optional.empty(),
                1);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }
}
