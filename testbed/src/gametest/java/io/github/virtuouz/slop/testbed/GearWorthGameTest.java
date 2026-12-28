package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.GearWorth;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A set of our gear against the mark of diamond, judged as Slop Graves will. */
public final class GearWorthGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void ourCraftedDiamondReachesTheMarkAndIronDoesNot(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        double mark = GearWorth.diamondSet(registries);
        RandomSource random = RandomSource.create(508);
        // Crafted pieces roll now and then, so more than one crafting.
        for (int i = 0; i < 200; i++) {
            double diamond =
                    GearWorth.set(
                            set(
                                    helper,
                                    "diamond",
                                    random,
                                    Items.DIAMOND_HELMET,
                                    Items.DIAMOND_CHESTPLATE,
                                    Items.DIAMOND_LEGGINGS,
                                    Items.DIAMOND_BOOTS),
                            registries);
            double iron =
                    GearWorth.set(
                            set(
                                    helper,
                                    "iron",
                                    random,
                                    Items.IRON_HELMET,
                                    Items.IRON_CHESTPLATE,
                                    Items.IRON_LEGGINGS,
                                    Items.IRON_BOOTS),
                            registries);
            helper.assertTrue(diamond >= mark - 1e-9, "Diamond " + diamond + " of " + mark);
            helper.assertTrue(iron < mark - 5, "Iron " + iron + " of " + mark);
        }
        helper.succeed();
    }

    private static List<ItemStack> set(
            GameTestHelper helper, String material, RandomSource random, Item... armor) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        List<ItemStack> set = new ArrayList<>();
        ItemStack sword = new ItemStack(WeaponItems.SWORD);
        sword.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                        0.5,
                                        Optional.of(id("common")),
                                        Optional.of(id(material)),
                                        Optional.of(id(material)),
                                        Optional.of(id("straight_blade")),
                                        Optional.of(id("short_grip")),
                                        List.of(),
                                        List.of(),
                                        Optional.empty(),
                                        1)
                                .withBase(Base.CRAFTED)));
        Weapons.refresh(sword, registries);
        set.add(sword);
        for (Item item : armor) {
            ItemStack piece = new ItemStack(item);
            Gear.draw(piece, GearSource.CRAFTED, registries, random);
            set.add(piece);
        }
        return set;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }
}
