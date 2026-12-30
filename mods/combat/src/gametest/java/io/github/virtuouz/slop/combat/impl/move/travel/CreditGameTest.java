package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class CreditGameTest implements FabricGameTest {
    private static final Map<ServerPlayer, Trial> ACTIVE = new HashMap<>();

    static {
        CombatSignals.COMBO.register((player, last, full) -> {
            var trial = ACTIVE.get(player);
            if (trial != null && full) {
                trial.last = last;
                trial.rewards++;
            }
        });
    }

    private static final class Trial {
        final Line line;
        final ServerPlayer player;
        final LivingEntity enemy;
        int number;
        int rewards;
        LivingEntity last;

        Trial(GameTestHelper test, int lane) {
            var at = new Vec3(1.5 + lane * 2, 2, 1.5);
            line = new Line(test, at, 0, false, (wire, tick) -> {});
            line.mute = true;
            player = line.player;
            ACTIVE.put(player, this);
            player.setItemInHand(
                    InteractionHand.MAIN_HAND, new ItemStack(Items.PRISMARINE_CRYSTALS));
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1.6);
            enemy = test.spawnWithNoFreeWill(EntityType.HUSK, at.add(-.35, 0, .85));
            enemy.setNoGravity(true);
            enemy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            Sync.pin(player, "exits", "", Double.NaN, List.of());
            tap(test, 0);
        }

        void tap(GameTestHelper test, int keys) {
            test.assertTrue(
                    Inbox.read(player, new InputMessage(++number, Kind.PRESS, keys, 0)),
                    "refused " + number);
        }

        void check(GameTestHelper test, int count) {
            double factor =
                    Swings.fullCombos(player, ResourceLocation.parse("slop_combat_test:credit"));
            test.assertTrue(enemy.getHealth() < enemy.getMaxHealth(), "no contact " + number);
            test.assertTrue(
                    rewards == count
                            && (count == 0 || last == enemy)
                            && Math.abs(factor - (1 + .1 * count)) < .001,
                    "keys " + number + " rewards " + rewards + " factor " + factor);
            ACTIVE.remove(player);
            line.close();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTheFullRoutePays(GameTestHelper test) {
        Trial full = new Trial(test, 0);
        Trial shortcut = new Trial(test, 1);
        Trial loop = new Trial(test, 2);
        test.runAfterDelay(
                5,
                () -> {
                    full.tap(test, 0);
                    shortcut.tap(test, 6);
                    loop.tap(test, 0);
                });
        test.runAfterDelay(
                13,
                () -> {
                    full.tap(test, 0);
                    loop.tap(test, 6);
                });
        test.runAfterDelay(21, () -> loop.tap(test, 0));
        test.runAfterDelay(
                36,
                () -> {
                    full.check(test, 1);
                    shortcut.check(test, 0);
                    loop.check(test, 0);
                    test.succeed();
                });
    }
}
