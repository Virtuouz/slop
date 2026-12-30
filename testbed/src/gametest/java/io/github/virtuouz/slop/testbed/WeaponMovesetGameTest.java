package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.move.Calibration;
import io.github.virtuouz.slop.weapons.impl.Sizes;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The weapon mod gives its weapons movesets by data only, so only both mods together show it. */
public final class WeaponMovesetGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void trialHammerBorrowsOnlyTheSwings(GameTestHelper helper) {
        var data = helper.getLevel().registryAccess();
        var id = ResourceLocation.parse("slop_weapons:great_hammer");
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
        var shape = Calibration.find(data, id).orElseThrow();
        helper.assertTrue(
                shape.sections().keySet().equals(java.util.Set.of("face", "head", "haft")),
                "Missing hammer sections");
        helper.assertTrue(Sizes.length(stack, data, null).orElseThrow() == 1.875, "Trial length");
        helper.assertTrue(
                Math.abs(Sizes.factor(stack, data).orElseThrow() * .85 - 4) < .00001,
                "Trial scale");
        helper.assertTrue(
                Movesets.of(data, stack).orElseThrow().id().toString().equals("slop_combat:hammer"),
                "Stand-in");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWeaponsHaveTheirMovesets(GameTestHelper helper) {
        for (String name : new String[] {"sword", "dagger", "hammer", "ultra_greatsword"}) {
            ItemStack stack =
                    new ItemStack(
                            BuiltInRegistries.ITEM.get(
                                    ResourceLocation.fromNamespaceAndPath("slop_weapons", name)));
            String moveset =
                    Movesets.of(helper.getLevel().registryAccess(), stack)
                            .map(found -> found.id().toString())
                            .orElse("none");
            String namespace = name.equals("ultra_greatsword") ? "slop_weapons:" : "slop_combat:";
            helper.assertTrue(moveset.equals(namespace + name), name + " has " + moveset);
        }
        helper.succeed();
    }
}
