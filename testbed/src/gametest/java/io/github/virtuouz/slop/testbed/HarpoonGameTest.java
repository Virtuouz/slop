package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.weapon.BodyPose;
import io.github.virtuouz.slop.combat.impl.weapon.Cables;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.harpoon.AirHooks;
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

/** Follow shots from the real input handler. No test injects a hooked entity. */
public final class HarpoonGameTest implements FabricGameTest {
    private static ServerPlayer hunter(GameTestHelper t, double x) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:harpoon"));
        var player = SwingEffectGameTest.player(t, new ItemStack(item), new Vec3(x, 2, 2.5));
        t.assertTrue(
                WeaponRule.held(player).kind().equals("slop_combat:harpoon"), "Missing provider");
        t.runAfterDelay(3, () -> t.assertTrue(Cuts.tap(player), "Shot refused"));
        return player;
    }

    private static void finish(GameTestHelper t, ServerPlayer... owners) {
        for (var owner : owners) t.getLevel().getServer().getPlayerList().remove(owner);
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aerialLimitSurvivesRelease(GameTestHelper t) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:harpoon"));
        var p = SwingEffectGameTest.player(t, new ItemStack(item));
        var gun = WeaponRule.held(p);
        var hook = ResourceLocation.parse("slop_combat:harpoon/hook");
        p.setOnGround(false);
        for (int i = 0; i < 3; i++) {
            t.assertTrue(gun.canBegin(p, hook), "Legitimate aerial latch refused");
            AirHooks.latched(p);
            AirHooks.released(p, i);
        }
        t.assertTrue(!gun.canBegin(p, hook), "A fourth latch was possible");
        p.setOnGround(true);
        t.runAfterDelay(
                2,
                () -> {
                    p.setOnGround(false);
                    t.assertTrue(gun.canBegin(p, hook), "Landing failed to reset the aerial limit");
                    finish(t, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void independentOwners(GameTestHelper t) {
        var a = hunter(t, 2.5);
        var b = hunter(t, 5.5);
        for (double x : new double[] {2.5, 5.5})
            t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x, 2, 5.5));
        t.runAfterDelay(
                13,
                () -> {
                    t.assertTrue(
                            !Cables.view(a).isEmpty() && !Cables.view(b).isEmpty(), "Missing end");
                    t.assertTrue(
                            Cables.view(a).getFirst().start().socket().equals("muzzle"),
                            "Wrong socket");
                    a.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                });
        t.runAfterDelay(
                15,
                () -> {
                    t.assertTrue(
                            Cables.view(a).isEmpty() && !Cables.view(b).isEmpty(), "Stow leaked");
                    finish(t, a, b);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interruption(GameTestHelper t) {
        var a = hunter(t, 3.5);
        var victim = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 5.5));
        t.runAfterDelay(7, () -> Engine.stop(a));
        t.runAfterDelay(
                21,
                () -> {
                    t.assertTrue(
                            victim.getHealth() == victim.getMaxHealth(), "Interrupted shot hit");
                    finish(t, a);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void deathDropsEnd(GameTestHelper t) {
        var a = hunter(t, 3.5);
        t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 5.5));
        t.runAfterDelay(
                13,
                () -> {
                    t.assertTrue(!Cables.view(a).isEmpty(), "Nothing to release");
                    a.kill();
                });
        t.runAfterDelay(
                16,
                () -> {
                    t.assertTrue(Cables.view(a).isEmpty(), "Cable survived owner");
                    finish(t, a);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void pairedImpactAndRecall(GameTestHelper t) {
        var a = hunter(t, 3.5);
        var one = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 5.5));
        var two = t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(6.5, 2, 5.5));
        t.runAfterDelay(15, () -> t.assertTrue(Cuts.tap(a), "Blue refused"));
        for (int tick = 20; tick < 31; tick++)
            t.runAfterDelay(
                    tick,
                    () ->
                            a.lookAt(
                                    net.minecraft.commands.arguments.EntityAnchorArgument.Anchor
                                            .EYES,
                                    two.getBoundingBox().getCenter()));
        boolean[] seen = new boolean[3];
        for (int tick = 26; tick <= 51; tick++)
            t.runAfterDelay(
                    tick,
                    () -> {
                        seen[0] |=
                                Cables.view(a).stream()
                                        .anyMatch(
                                                e -> e.slot() == 1 && e.start().socket().isEmpty());
                        double pitch = BodyPose.sample(one, 0).y;
                        seen[1] |= pitch < -5 && pitch > -80;
                        seen[2] |= pitch <= -85;
                    });
        t.runAfterDelay(
                39,
                () -> {
                    t.assertTrue(
                            one.getHealth() < one.getMaxHealth()
                                    && two.getHealth() < two.getMaxHealth(),
                            "Two bites");
                    t.assertTrue(
                            !WeaponRule.held(a)
                                    .canBegin(a, ResourceLocation.parse("slop_combat:harpoon")),
                            "Third shot");
                });
        t.runAfterDelay(
                52,
                () -> {
                    t.assertTrue(seen[0], "No free span");
                    t.assertTrue(seen[1] && seen[2], "Missing reel or prone");
                    t.assertTrue(one.distanceTo(two) < 1.7, "Failed to wind");
                    t.assertTrue(Cuts.tap(a), "Recall refused");
                });
        t.runAfterDelay(
                69,
                () -> {
                    t.assertTrue(Cables.view(a).isEmpty(), "Recall unfinished");
                    t.assertTrue(BodyPose.sample(one, 0).equals(Vec3.ZERO), "Still prone");
                    finish(t, a);
                });
    }
}
