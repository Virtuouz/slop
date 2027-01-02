package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.ScytheGrip;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Inbox;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class PairPlayersGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void gripAndCooldownBelongToEachFighter(GameTestHelper test) {
        var scythe = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:scythe"));
        var first = SwingEffectGameTest.player(test, new ItemStack(scythe));
        var second = SwingEffectGameTest.player(test, new ItemStack(scythe), new Vec3(1.5, 2, 1.5));
        var switchGrip = new InputMessage(1, InputMessage.Kind.ABILITY, 0, 1);
        test.runAfterDelay(6, () -> Inbox.read(first, switchGrip));
        test.runAfterDelay(
                10,
                () -> {
                    test.assertTrue(
                            ScytheGrip.wide(first.getMainHandItem()), "First grip did not change");
                    test.assertTrue(!ScytheGrip.wide(second.getMainHandItem()), "Grip leaked");
                    Inbox.read(first, new InputMessage(2, InputMessage.Kind.ABILITY, 0, 1));
                    Inbox.read(second, switchGrip);
                });
        test.runAfterDelay(
                15,
                () -> {
                    test.assertTrue(
                            ScytheGrip.wide(first.getMainHandItem()),
                            "Early switch bypassed cooldown");
                    test.assertTrue(ScytheGrip.wide(second.getMainHandItem()), "Cooldown leaked");
                    var players = first.getServer().getPlayerList();
                    players.remove(second);
                    players.remove(first);
                    test.succeed();
                });
    }
}
