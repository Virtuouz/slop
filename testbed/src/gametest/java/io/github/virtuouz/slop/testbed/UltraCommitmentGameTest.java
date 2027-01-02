package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class UltraCommitmentGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void plainIronStack(GameTestHelper test) {
        var stack =
                new ItemStack(
                        BuiltInRegistries.ITEM.get(
                                ResourceLocation.parse("slop_weapons:ultra_greatsword")));
        double[] stats = {1, 4};
        stack.forEachModifier(
                EquipmentSlot.MAINHAND,
                (key, modifier) -> {
                    if (key.equals(Attributes.ATTACK_DAMAGE)) stats[0] += modifier.amount();
                    if (key.equals(Attributes.ATTACK_SPEED)) stats[1] += modifier.amount();
                });
        test.assertTrue(stats[0] == 9 && Math.abs(stats[1] - .8) < .0001, "iron kit stats");
        test.succeed();
    }

    private static ServerPlayer equip(GameTestHelper test, String item) {
        var stack =
                new ItemStack(
                        item.equals("sword")
                                ? net.minecraft.world.item.Items.IRON_SWORD
                                : BuiltInRegistries.ITEM.get(
                                        ResourceLocation.parse("slop_weapons:" + item)));
        test.assertTrue(!stack.isEmpty(), "missing " + item);
        var p = SwingEffectGameTest.player(test, stack);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        p.setHealth(200);
        return p;
    }

    private static void tap(ServerPlayer p, int tick) {
        if (PlayerMoves.input(p, new InputMessage(2 * tick + 1, Kind.PRESS, 0, 0)))
            PlayerMoves.input(p, new InputMessage(2 * tick + 2, Kind.RELEASE, 0, 0));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ultra_rules", timeoutTicks = 125)
    public void independentLinks(GameTestHelper test) {
        var a = equip(test, "ultra_greatsword");
        var b = equip(test, "ultra_greatsword");
        test.runAfterDelay(
                68,
                () -> {
                    tap(a, 4);
                    tap(b, 4);
                });
        test.runAfterDelay(
                74,
                () -> {
                    var r = Engine.of(a).orElseThrow();
                    test.assertTrue(
                            r.part().blows().getFirst().impact().committed(), "unprotected sweep");
                    a.invulnerableTime = 0;
                    var enemy = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(1, 2, 1));
                    a.setOnGround(true);
                    a.setDeltaMovement(Vec3.ZERO);
                    a.hurt(enemy.damageSources().mobAttack(enemy), 3);
                    test.assertTrue(
                            a.getDeltaMovement().lengthSqr() < 1e-8, "trade displaced feet");
                    enemy.discard();
                    test.assertTrue(a.getHealth() < 200, "trade caused no damage");
                    test.assertTrue(Engine.of(a).isPresent(), "trade stopped swing");
                });
        test.runAfterDelay(81, () -> tap(a, 17));
        test.runAfterDelay(
                87,
                () -> {
                    test.assertTrue(
                            Engine.of(a).map(r -> r.node().equals("wrap")).orElse(false),
                            "miss failed to link");
                    test.assertTrue(
                            Engine.of(b).stream().noneMatch(r -> r.node().equals("wrap")),
                            "other player linked");
                    a.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                });
        test.runAfterDelay(
                92,
                () -> {
                    test.assertTrue(Engine.of(a).isEmpty(), "stowed swing");
                    a.server.getPlayerList().remove(a);
                    b.server.getPlayerList().remove(b);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ultra_rules", timeoutTicks = 125)
    public void interruptionAndDeath(GameTestHelper test) {
        var a = equip(test, "ultra_greatsword");
        var b = equip(test, "ultra_greatsword");
        test.runAfterDelay(
                4,
                () -> {
                    tap(a, 4);
                    tap(b, 4);
                });
        test.runAfterDelay(
                10,
                () -> {
                    test.assertTrue(
                            Engine.of(a).isPresent() && Engine.of(b).isPresent(),
                            "swings never began");
                    Engine.stop(a);
                    a.setOnGround(true);
                    a.setDeltaMovement(Vec3.ZERO);
                    a.knockback(.4, 1, 0);
                    test.assertTrue(a.getDeltaMovement().y > 0, "brace survived interruption");
                    b.kill();
                });
        test.runAfterDelay(
                18,
                () -> {
                    test.assertTrue(
                            Engine.of(a).isEmpty() && Engine.of(b).isEmpty(), "stale swing");
                    a.server.getPlayerList().remove(a);
                    b.server.getPlayerList().remove(b);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ultra_rules", timeoutTicks = 125)
    public void repeatedEarlyPressesPayRecovery(GameTestHelper test) {
        var player = equip(test, "ultra_greatsword");
        for (int at : new int[] {4, 7, 10, 13, 17}) {
            test.runAfterDelay(at, () -> tap(player, at));
        }
        test.runAfterDelay(
                12,
                () -> {
                    var nodes = Engine.of(player).orElseThrow().plan().graph().nodes();
                    double radius = 0;
                    double points = 0;
                    for (String name : java.util.List.of("main", "wrap", "scoop", "drop", "dash")) {
                        var blow = nodes.get(name).blows().getFirst();
                        test.assertTrue(
                                blow.radius() > radius && blow.impact().knockPoints() > points,
                                "No wider or heavier at " + name);
                        test.assertTrue(
                                !blow.interrupts() && blow.impact().committed(), name + " trade");
                        radius = blow.radius();
                        points = blow.impact().knockPoints();
                    }
                    test.assertTrue(
                            nodes.get("dash").steer().size() == 4, "Missing dash direction");
                });
        test.runAfterDelay(
                21,
                () -> {
                    var run = Engine.of(player).orElseThrow();
                    test.assertTrue(
                            run.node().equals("brake_main"), "Repeated presses got " + run.node());
                    player.server.getPlayerList().remove(player);
                    test.succeed();
                });
    }
}
