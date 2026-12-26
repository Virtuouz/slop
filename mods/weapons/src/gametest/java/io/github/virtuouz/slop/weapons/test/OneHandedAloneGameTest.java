package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.weapons.impl.TwoHanded;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.WeaponRoller;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Without Slop Combat nothing makes a two-handed weapon one-handed. */
public final class OneHandedAloneGameTest implements FabricGameTest {
    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", name);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void featherweightNeitherRollsNorWorks(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var request =
                new LootRequest(
                        new ScoreRange(0, 265),
                        Optional.of(id("hammer")),
                        Optional.empty(),
                        Optional.empty());
        for (int i = 0; i < 600; i++) {
            ItemStack stack =
                    WeaponRoller.roll(request, registries, helper.getLevel().getRandom())
                            .orElseThrow();
            helper.assertTrue(
                    Weapons.data(stack).effects().stream()
                            .noneMatch(effect -> effect.id().equals(id("featherweight"))),
                    "Rolled: " + Weapons.data(stack));
        }

        ItemStack hammer = new ItemStack(WeaponItems.HAMMER);
        hammer.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.5,
                                Optional.of(id("epic")),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                List.of(new RolledEffect(id("featherweight"), 0.15)),
                                List.of(id("giants_grip")),
                                Optional.empty(),
                                1)));
        Weapons.refresh(hammer, registries);
        helper.assertTrue(!Weapons.oneHanded(registries, hammer), "One-handed without the engine");
        LivingEntity holder = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        holder.setItemSlot(EquipmentSlot.MAINHAND, hammer);
        helper.assertTrue(TwoHanded.blocksOffHand(holder), "The off hand is free");
        helper.succeed();
    }
}
