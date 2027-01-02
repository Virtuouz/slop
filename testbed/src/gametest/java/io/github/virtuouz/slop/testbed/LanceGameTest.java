package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import io.github.virtuouz.slop.combat.impl.weapon.BodyPose;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class LanceGameTest implements FabricGameTest {
    private static ServerPlayer lancer(GameTestHelper test) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:lance"));
        return SwingEffectGameTest.player(test, new ItemStack(item));
    }

    private static void finish(GameTestHelper test, ServerPlayer... players) {
        for (var player : players) player.getServer().getPlayerList().remove(player);
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_checks")
    public void rimGripUsesServerOffhand(GameTestHelper test) {
        var p = lancer(test);
        p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.APPLE));
        test.assertTrue(
                io.github.virtuouz.slop.weapons.impl.TwoHanded.blocksOffHand(p),
                "Lance left the off hand free");
        p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        test.assertFalse(
                io.github.virtuouz.slop.weapons.impl.TwoHanded.blocksOffHand(p), "Shield blocked");
        test.runAfterDelay(
                5,
                () -> {
                    test.assertTrue(Cuts.tap(p), "Shield tap rejected");
                    var run = Engine.of(p).orElseThrow();
                    test.assertTrue(
                            run.plan().id().getPath().equals("lance/shield_main"), "Wrong grip");
                    finish(test, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_checks")
    public void lateHoldIsSpent(GameTestHelper test) {
        var p = lancer(test);
        test.runAfterDelay(
                5,
                () ->
                        test.assertTrue(
                                PlayerMoves.input(p, new InputMessage(1, Kind.PRESS, 0)),
                                "Lance press rejected"));
        test.runAfterDelay(
                12,
                () ->
                        test.assertTrue(
                                PlayerMoves.input(p, new InputMessage(2, Kind.HOLD, 0, 1)),
                                "Lance hold rejected"));
        test.runAfterDelay(
                33,
                () -> {
                    test.assertTrue(
                            PlayerMoves.input(p, new InputMessage(3, Kind.RELEASE, 0, 1)),
                            "Release rejected");
                });
        // Input records the key-up. The next engine advance settles the charge.
        test.runAfterDelay(
                35,
                () -> {
                    test.assertTrue(
                            Engine.of(p).map(r -> r.node().equals("spent")).orElse(true),
                            "Late launch");
                    finish(test, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_checks")
    public void repeatedEarlyTapsKeepOnlyTheStamp(GameTestHelper test) {
        var p = lancer(test);
        for (int tick : new int[] {5, 8, 11}) test.runAfterDelay(tick, () -> Cuts.tap(p));
        test.runAfterDelay(
                21,
                () -> {
                    test.assertTrue(
                            Engine.of(p).map(r -> r.node().equals("withdraw")).orElse(false),
                            "Mashing failed to exit after the stamp");
                    finish(test, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_checks")
    public void anOwnerCannotStealOrKeepAStowedLoad(GameTestHelper test) {
        var p = lancer(test);
        var other = lancer(test);
        var m = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 5.5));
        test.runAfterDelay(
                5,
                () -> {
                    test.assertTrue(WeaponSession.of(p).hold(m, 20, 0), "First grip lost");
                    BodyPose.reel(m, 20);
                    test.assertFalse(WeaponSession.of(other).hold(m, 20, 0), "Stolen load");
                    p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                });
        test.runAfterDelay(
                12,
                () -> {
                    test.assertTrue(BodyPose.sample(m, 0).lengthSqr() == 0, "Pose after stow");
                    test.assertTrue(WeaponSession.of(other).hold(m, 20, 0), "Grip after stow");
                    m.kill();
                    test.assertFalse(WeaponSession.of(other).hold(m, 20, 0), "Captured corpse");
                    finish(test, p, other);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lance_checks")
    public void damageDropsTheDrivenBody(GameTestHelper test) {
        var player = lancer(test);
        var mob = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 5.6));
        float[] beforeHit = new float[1];
        test.runAfterDelay(65, () -> PlayerMoves.input(player, new InputMessage(1, Kind.PRESS, 0)));
        test.runAfterDelay(
                72, () -> PlayerMoves.input(player, new InputMessage(2, Kind.HOLD, 0, 1)));
        test.runAfterDelay(
                79, () -> PlayerMoves.input(player, new InputMessage(3, Kind.RELEASE, 0, 1)));
        test.runAfterDelay(
                89,
                () -> {
                    var pose = BodyPose.sample(mob, 0);
                    test.assertTrue(pose.y < -20 && pose.z > .8, "Missing folded pose " + pose);
                    beforeHit[0] = mob.getHealth();
                    player.invulnerableTime = 0;
                    test.assertTrue(
                            player.hurt(player.damageSources().generic(), 2),
                            "Interrupt did not hit");
                    test.assertTrue(
                            io.github.virtuouz.slop.combat.impl.weapon.lance.Carry.seat(mob) < 0,
                            "Seat after damage");
                });
        test.runAfterDelay(
                95,
                () -> {
                    test.assertTrue(
                            BodyPose.sample(mob, 0).lengthSqr() == 0, "Hold after interruption");
                    test.assertTrue(
                            mob.getHealth() >= beforeHit[0], "Interrupted carry paid damage");
                    finish(test, player);
                });
    }
}
