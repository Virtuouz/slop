package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponActions;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class SwordHandsGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void independentGuards(GameTestHelper test) {
        var a = SwingEffectGameTest.player(test, new ItemStack(Items.IRON_SWORD));
        var b =
                SwingEffectGameTest.player(
                        test, new ItemStack(Items.STONE_SWORD), new Vec3(2, 2, 3));
        try {
            var id = ResourceLocation.parse("slop_combat:sword_kit/answer");
            test.assertTrue(
                    WeaponRule.forMove(id).kind().equals("slop_combat:sword_kit"), "missing sword");
            for (var player : java.util.List.of(a, b)) {
                test.assertTrue(
                        AbilityData.slot(player, 1).orElseThrow().getPath().equals("passing_cut"),
                        "lost Passing Cut");
                test.assertTrue(
                        AbilityData.slot(player, 2).orElseThrow().getPath().equals("answer"),
                        "missing Answer");
                test.assertTrue(
                        AbilityData.slot(player, 3).orElseThrow().getPath().equals("feint"),
                        "missing Feint");
                WeaponActions.guard(player, 0, 10, 14);
            }
            UUID source = UUID.randomUUID();
            test.assertTrue(WeaponActions.catchHit(a, source), "no catch");
            test.assertTrue(!WeaponActions.counter(b, source), "another player took the counter");
            test.assertTrue(!WeaponActions.counter(a, b.getUUID()), "wrong victim");
            test.assertTrue(WeaponActions.counter(a, source), "lost counter");
            test.assertTrue(!WeaponActions.counter(a, source), "repeated counter");
            WeaponActions.cancelGuard(b);
            test.assertTrue(!WeaponActions.catchHit(b, source), "interrupted guard");
            WeaponActions.guard(b, 0, 10, 14);
            b.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            test.assertTrue(!WeaponActions.guarding(b), "guard survived unequip");
            WeaponActions.guard(a, 0, 10, 14);
            a.setHealth(0);
            test.assertTrue(!WeaponActions.guarding(a), "guard survived death");
        } finally {
            a.getServer().getPlayerList().remove(a);
            b.getServer().getPlayerList().remove(b);
        }
        test.succeed();
    }
}
