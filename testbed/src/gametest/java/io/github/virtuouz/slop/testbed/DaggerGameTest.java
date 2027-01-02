package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import java.util.Set;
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

public final class DaggerGameTest implements FabricGameTest {
    private static ItemStack dagger() {
        return new ItemStack(
                BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:dagger")));
    }

    private static Run start(ServerPlayer player, String graph, int direction) {
        var id = ResourceLocation.parse("slop_combat:dagger/" + graph);
        var plan = MoveData.plan(player.registryAccess(), id).orElseThrow();
        var ask = new Ask(id, 2, 1, 1, false, Set.of(), Steering.of(direction));
        return Run.begin(1, plan, ask, player.getServer().getTickCount(), r -> true).orElseThrow();
    }

    private static void remove(ServerPlayer player) {
        Leaving.leave(player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mainContact(GameTestHelper test) {
        contact(test, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void dashContact(GameTestHelper test) {
        contact(test, true);
    }

    // The run-in thrust and the banking dodge have different starting ranges.
    static void contact(GameTestHelper test, boolean hold) {
        var player = SwingEffectGameTest.player(test, dagger());
        var body = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, hold ? 2.82 : 4.45));
        body.setNoAi(true);
        body.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                .setBaseValue(1000);
        body.setHealth(1000);
        test.runAfterDelay(
                1,
                () -> {
                    if (hold) Cuts.hold(test, player);
                    else test.assertTrue(Cuts.tap(player), "Main refused");
                });
        int start = hold ? 7 : 1;
        test.runAfterDelay(
                start + 7, () -> test.assertTrue(body.getHealth() == 1000, "Early dagger hit"));
        test.runAfterDelay(
                start + 12,
                () -> {
                    Leaving.leave(player);
                    test.assertTrue(
                            body.getHealth() < 1000, "No dagger contact in the first window");
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void spinWindow(GameTestHelper test) {
        var player = SwingEffectGameTest.player(test, dagger());
        try {
            player.setItemSlot(EquipmentSlot.OFFHAND, dagger());
            var spin = start(player, "main", 1);
            var rule = WeaponRule.of(spin);
            var now = player.getServer().getTickCount();
            test.assertTrue(
                    Math.abs(
                                    io.github.virtuouz.slop.combat.impl.move.engine.Rules.open(spin)
                                            - spin.time(14))
                            < .001,
                    "spin must open after six ticks of turn");
            var catchPose =
                    Run.begin(1, spin.plan(), spin.ask(), now - 17, r -> true).orElseThrow();
            double clean = rule.force(player, spin, player);
            rule.pressed(player, spin, WeaponRule.PressResult.DISCARDED);
            test.assertTrue(
                    rule.force(player, spin, player) < .6 * clean, "early tap retained full force");
            test.assertTrue(
                    rule.redirect(player, catchPose) == null, "discarded press changed attack");
            var turn = Run.begin(1, spin.plan(), spin.ask(), now - 14, r -> true).orElseThrow();
            rule.pressed(player, turn, WeaponRule.PressResult.ACCEPTED);
            test.assertTrue(rule.redirect(player, turn) == null, "lost the landing");
            test.assertTrue("spin_exit".equals(rule.redirect(player, catchPose)), "no exit");
            test.assertTrue(rule.redirect(player, catchPose) == null, "exit spent twice");
        } finally {
            remove(player);
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gripAndDirection(GameTestHelper test) {
        var player = SwingEffectGameTest.player(test, dagger());
        try {
            test.assertTrue(
                    Weapon.of(player)
                            .orElseThrow()
                            .moves()
                            .light()
                            .getPath()
                            .equals("dagger/single"),
                    "single");
            test.assertTrue(start(player, "single", 0).part().blows().size() == 5, "five blows");
            player.setItemSlot(EquipmentSlot.OFFHAND, dagger());
            test.assertTrue(
                    Weapon.of(player).orElseThrow().moves().light().getPath().equals("dagger/main"),
                    "pair");
            var pass = start(player, "main", 0);
            test.assertTrue(
                    pass.part().links().stream().anyMatch(link -> link.when().isEmpty()),
                    "a miss broke the chain");
            test.assertTrue(
                    pass.part().blows().stream()
                                    .filter(b -> b.track().equals("off") && b.swing().isPresent())
                                    .count()
                            == 2,
                    "missing left strikes");
            test.assertTrue(start(player, "main", 1).node().equals("spin_left"), "left");
            test.assertTrue(start(player, "main", 2).node().equals("spin_right"), "right");
            test.assertTrue(start(player, "main", 6).node().equals("wheel_back"), "back");
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            test.assertTrue(
                    Weapon.of(player)
                            .orElseThrow()
                            .moves()
                            .light()
                            .getPath()
                            .equals("dagger/single"),
                    "return");
        } finally {
            remove(player);
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hookOwnership(GameTestHelper test) {
        var first = SwingEffectGameTest.player(test, dagger());
        var second = SwingEffectGameTest.player(test, dagger());
        try {
            first.setItemSlot(EquipmentSlot.OFFHAND, dagger());
            second.setItemSlot(EquipmentSlot.OFFHAND, dagger());
            var run = start(first, "special", 0);
            var rule =
                    (io.github.virtuouz.slop.combat.impl.weapon.dagger.Daggers) WeaponRule.of(run);
            var zombie = test.spawn(EntityType.HUSK, new Vec3(3, 2, 3));
            var boss = test.spawn(EntityType.RAVAGER, new Vec3(5, 2, 5));
            var other = WeaponSession.of(second);
            test.assertTrue(!other.hold(boss, 10, 6), "boss grabbed");
            rule.hit(first, run, run.part().blows().get(1), zombie);
            test.assertTrue(other.hold(zombie, 2, 0), "hammer blow grabbed");
            other.release(zombie);
            zombie.swinging = true;
            zombie.swingTime = 3;
            zombie.setDeltaMovement(new Vec3(.3, .4, -.2));
            var original = zombie.position();
            rule.hit(first, run, run.part().blows().getFirst(), zombie);
            double gap = first.distanceTo(zombie);
            test.assertTrue(
                    zombie.isNoAi() && zombie.isNoGravity() && !zombie.swinging,
                    "swing still active");
            for (int i = 0; i < 12; i++) {
                zombie.setPos(original.add(.1, -.1, .1));
                first.setPos(first.position().add(.12, 0, 0));
                rule.tick(first, run);
                test.assertTrue(original.distanceTo(zombie.position()) < 1e-5, "hold moved victim");
                test.assertTrue(Math.abs(gap - first.distanceTo(zombie)) <= .05, "drift at " + i);
            }
            test.assertTrue(!other.hold(zombie, 2, 0), "second player stole hook");
            test.assertTrue(
                    rule.intercept(
                            first,
                            new WeaponRule.Impact(
                                    zombie.damageSources().mobAttack(zombie),
                                    null,
                                    first.position(),
                                    0,
                                    2)),
                    "victim struck holder");
            test.assertTrue(
                    !rule.intercept(
                            first,
                            new WeaponRule.Impact(
                                    second.damageSources().playerAttack(second),
                                    null,
                                    first.position(),
                                    0,
                                    2)),
                    "third party ignored");
            test.assertTrue(
                    !zombie.isNoAi() && !zombie.isNoGravity(), "captivity survived release");
            rule.over(first, run);
            test.assertTrue(other.hold(zombie, 2, 0), "interruption kept hook");
            other.release(zombie);
            rule.hook(first, run, zombie);
            first.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            rule.tick(first, run);
            test.assertTrue(other.hold(zombie, 2, 0), "unequip kept hook");
            other.release(zombie);
            first.setItemSlot(EquipmentSlot.OFFHAND, dagger());
            rule.hook(first, run, zombie);
            zombie.kill();
            rule.tick(first, run);
            test.assertTrue(!other.hold(zombie, 2, 0), "dead victim held");
        } finally {
            remove(first);
            remove(second);
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "dagger_pin")
    public void shoulderToRelease(GameTestHelper test) {
        var player = SwingEffectGameTest.player(test, dagger());
        player.setItemSlot(EquipmentSlot.OFFHAND, dagger());
        var victim = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.6));
        victim.setNoAi(true);
        victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                .setBaseValue(200);
        victim.setHealth(200);
        class Trace {
            double distance, previous = 200;
            Vec3 spot;
            int held, hits;

            void sample(int tick) {
                if (victim.getHealth() < previous) hits++;
                previous = victim.getHealth();
                if (!victim.isNoGravity()) return;
                if (held++ == 0) {
                    distance = player.distanceTo(victim);
                    spot = victim.position();
                }
                double gap = player.distanceTo(victim);
                System.out.printf(
                        java.util.Locale.ROOT,
                        "DAGGER_PIN,%d,%.5f,%.5f,%d%n",
                        tick,
                        gap,
                        spot.distanceTo(victim.position()),
                        hits);
                test.assertTrue(
                        Math.abs(distance - gap) <= .05
                                && spot.distanceTo(victim.position()) < .001,
                        "drift at " + tick + " gap " + gap);
            }
        }
        var trace = new Trace();
        test.runAfterDelay(1, () -> Cuts.hold(test, player));
        for (int i = 2; i <= 38; i++) {
            int tick = i;
            test.runAfterDelay(i, () -> trace.sample(tick));
        }
        test.runAfterDelay(
                39,
                () -> {
                    remove(player);
                    test.assertTrue(
                            trace.held >= 11 && !victim.isNoGravity() && victim.isNoAi(),
                            "hold duration or restoration " + trace.held);
                    test.assertTrue(
                            trace.hits == 4, "hook and three blows expected, saw " + trace.hits);
                    test.succeed();
                });
    }
}
