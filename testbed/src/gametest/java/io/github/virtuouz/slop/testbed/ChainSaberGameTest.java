package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.weapon.LivePass;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class ChainSaberGameTest implements FabricGameTest {
    private static ServerPlayer player(GameTestHelper t) {
        return SwingEffectGameTest.player(
                t,
                new ItemStack(
                        BuiltInRegistries.ITEM.get(
                                ResourceLocation.parse("slop_weapons:chain_saber"))));
    }

    private void check(GameTestHelper t, String stop) {
        var p = player(t);
        var front = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 4.25));
        var near = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 2.35));
        t.runAfterDelay(
                4,
                () -> {
                    t.assertTrue(
                            WeaponRule.held(p).kind().equals("slop_combat:chain_saber"),
                            "Missing rule");
                    t.assertTrue(Cuts.tap(p), "Press refused");
                });
        t.runAfterDelay(
                6,
                () -> {
                    t.assertTrue(Engine.of(p).isPresent(), "No live stroke");
                    switch (stop) {
                        case "interrupt" -> Engine.stop(p);
                        case "death" -> p.kill();
                        case "stow" -> p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    }
                });
        t.runAfterDelay(
                17,
                () -> {
                    p.getServer().getPlayerList().remove(p);
                    t.assertTrue(
                            (front.getHealth() < front.getMaxHealth()) == stop.isEmpty(),
                            "Front hit " + stop);
                    t.assertTrue(
                            near.getHealth() == near.getMaxHealth(),
                            "Chain cut through the inside");
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void liveEdge(GameTestHelper t) {
        check(t, "");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interrupted(GameTestHelper t) {
        check(t, "interrupt");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ownerDies(GameTestHelper t) {
        check(t, "death");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void unequip(GameTestHelper t) {
        check(t, "stow");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void independentPlayers(GameTestHelper t) {
        var a = player(t);
        var b = player(t);
        t.runAfterDelay(
                4,
                () -> {
                    t.assertTrue(Cuts.tap(a) && Cuts.tap(b), "Independent presses");
                    Engine.stop(a);
                });
        t.runAfterDelay(
                7,
                () -> {
                    boolean separate = Engine.of(a).isEmpty() && Engine.of(b).isPresent();
                    for (var actor : java.util.List.of(a, b))
                        actor.getServer().getPlayerList().remove(actor);
                    t.assertTrue(separate, "One stop canceled both");
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shroud(GameTestHelper t) {
        var p = player(t);
        var arrows = new java.util.ArrayList<net.minecraft.world.entity.projectile.AbstractArrow>();
        for (int i = 0; i < 5; i++) {
            var arrow = t.spawn(EntityType.ARROW, new Vec3(3, 3, 4));
            arrow.setNoGravity(true);
            arrows.add(arrow);
        }
        var rear = t.spawn(EntityType.ARROW, new Vec3(3, 3, 1));
        rear.setNoGravity(true);
        t.runAfterDelay(
                4,
                () ->
                        t.assertTrue(
                                PlayerMoves.input(
                                        p, new InputMessage(1, InputMessage.Kind.ABILITY, 0, 1)),
                                "Shroud refused"));
        t.runAfterDelay(
                12,
                () -> {
                    var run = Engine.of(p).orElseThrow();
                    t.assertTrue(run.node().equals("abilities"), "Wrong ability");
                    Vec3 front = Vec3.directionFromRotation(0, p.getYRot());
                    for (int i = 0; i < 5; i++) {
                        var arrow = arrows.get(i);
                        var delta = front.scale(3).add((i - 2) * .64, 0, 0);
                        arrow.setPos(p.position().add(0, 1, 0).add(delta));
                        arrow.setDeltaMovement(delta.scale(-.45));
                    }
                    rear.setPos(p.position().add(0, 1, 0).subtract(front.scale(3)));
                    rear.setDeltaMovement(front.scale(.45));
                });
        t.runAfterDelay(
                16,
                () -> {
                    boolean turned =
                            rear.getOwner() != p
                                    && arrows.stream()
                                            .allMatch(arrow ->
                                                    arrow.getOwner() == p
                                                            && arrow.getBaseDamage() == 0
                                                            && arrow.getDeltaMovement().z > 0);
                    p.getServer().getPlayerList().remove(p);
                    t.assertTrue(turned, "Front volley or rear exposure failed");
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void heldRelease(GameTestHelper t) {
        var p = player(t);
        t.runAfterDelay(4, () -> Cuts.hold(t, p));
        t.runAfterDelay(
                19,
                () -> {
                    t.assertTrue(Engine.of(p).orElseThrow().charge() != null, "Not winding");
                    t.assertTrue(
                            PlayerMoves.input(
                                    p, new InputMessage(5000, InputMessage.Kind.RELEASE, 0, 1)),
                            "Release refused");
                });
        // The first wind plays to its authored crossing even on early release.
        t.runAfterDelay(
                42,
                () -> {
                    var run = Engine.of(p).orElseThrow();
                    p.getServer().getPlayerList().remove(p);
                    t.assertTrue(run.node().equals("release"), "No long cut");
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void passRearmsAndClips(GameTestHelper t) {
        var p = player(t);
        var target = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 4.5));
        t.runAfterDelay(
                4,
                () -> {
                    Vec3 centre = target.position().add(0, 1, 0);
                    var start = centre.add(-1.25, 0, 0);
                    var end = centre.add(1.25, 0, 0);
                    var edge = new LivePass.Part("edge", 1, .029, 1, 1);
                    var swept =
                            java.util.List.of(
                                    new LivePass.Segment(
                                            edge,
                                            start.add(0, 0, .1),
                                            start,
                                            end.add(0, 0, .1),
                                            end));
                    var pass = new LivePass();
                    t.assertTrue(pass.sweep(p, swept).size() == 1, "Missed mid-tick tip");
                    t.assertTrue(pass.sweep(p, swept).isEmpty(), "Double hit");
                    t.assertTrue(new LivePass().sweep(p, swept).size() == 1, "Next pass spent");
                    for (int x = 2; x <= 4; x++)
                        for (int y = 2; y <= 4; y++)
                            t.setBlock(
                                    new net.minecraft.core.BlockPos(x, y, 3),
                                    net.minecraft.world.level.block.Blocks.STONE);
                    t.assertTrue(new LivePass().sweep(p, swept).isEmpty(), "Through wall");
                    p.getServer().getPlayerList().remove(p);
                    t.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sixTimedCuts(GameTestHelper t) {
        var p = player(t);
        int[] beats = {4, 14, 21, 28, 35, 42};
        for (int i = 0; i < beats.length; i++) {
            String node = i == 0 ? "main" : "main_" + i;
            t.runAfterDelay(
                    beats[i], () -> t.assertTrue(Cuts.tap(p), "Tap refused entering " + node));
            t.runAfterDelay(
                    beats[i] + 3,
                    () -> {
                        var run = Engine.of(p).orElseThrow();
                        t.assertTrue(
                                run.node().equals(node), "Expected " + node + " got " + run.node());
                    });
        }
        t.runAfterDelay(
                51,
                () -> {
                    p.getServer().getPlayerList().remove(p);
                    t.succeed();
                });
    }
}
