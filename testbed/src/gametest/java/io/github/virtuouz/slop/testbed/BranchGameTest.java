package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class BranchGameTest implements FabricGameTest {
    private static final ResourceLocation TAP = ResourceLocation.parse("slop_combat:sword/probe");
    private static final ResourceLocation HOLD = ResourceLocation.parse("slop_combat:sword_heavy");

    /** This provider is only on the combined game test classpath. */
    public static final class Probe implements WeaponRule {
        @Override
        public boolean canRaise(ServerPlayer player, Run active) {
            if (!player.getTags().contains("veto") || active == null) return true;
            player.addTag("veto_seen");
            return false;
        }

        @Override
        public boolean intercept(ServerPlayer player, Impact hit) {
            if (!player.getTags().contains("veto")) return false;
            if (hit.source().getDirectEntity() == hit.shot()
                    && hit.point().equals(player.getEyePosition())
                    && hit.amount() == 4
                    && hit.pierce() == 0) player.addTag("arrow_seen");
            return true;
        }

        public String kind() {
            return "slop_combat:sword";
        }

        @Override
        public Choice choose(ServerPlayer player, Run run, Steering keys) {
            if (!player.getTags().contains("branch_test")) return null;
            return new Choice(
                    player.getOffhandItem().is(Items.SHIELD) ? new Branch(TAP, 80, true) : null,
                    new Branch(HOLD, 60, true));
        }

        @Override
        public String redirect(ServerPlayer player, Run run) {
            return run.plan().id().equals(TAP) && run.node().equals("wrath") && player.onGround()
                    ? "middle"
                    : null;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "branch")
    public void choicesSurviveReleaseAndRedirect(GameTestHelper test) {
        var player = SwingEffectGameTest.player(test, new ItemStack(WeaponItems.SWORD));
        player.addTag("branch_test");
        test.runAfterDelay(
                4,
                () -> {
                    player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                    test.assertTrue(Cuts.press(player), "No press");
                    player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                    test.assertTrue(send(player, Kind.RELEASE), "No tap");
                    test.assertTrue(
                            Engine.of(player).orElseThrow().plan().id().equals(TAP),
                            "Choice changed");
                });
        test.runAfterDelay(
                7,
                () ->
                        test.assertTrue(
                                Engine.of(player).orElseThrow().node().equals("middle"),
                                "Ground redirect failed"));
        test.runAfterDelay(
                35,
                () -> {
                    player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                    test.assertFalse(Cuts.tap(player), "Reused cooling tap");
                    test.assertTrue(Cuts.press(player), "Charged main locked out");
                });
        test.runAfterDelay(42, () -> test.assertTrue(send(player, Kind.HOLD), "No hold"));
        test.runAfterDelay(
                44,
                () -> {
                    boolean started =
                            Engine.of(player).map(r -> r.plan().id().equals(HOLD)).orElse(false);
                    player.getServer().getPlayerList().remove(player);
                    test.assertTrue(started, "Wrong charged branch");
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "branch")
    public void vetoBeforeGuardAndProjectileDamage(GameTestHelper test) {
        var p = SwingEffectGameTest.player(test, new ItemStack(WeaponItems.SWORD));
        // ServerPlayer ignores ordinary arrows during the first 60 ticks after spawning.
        test.runAfterDelay(
                65,
                () -> {
                    try {
                        p.addTag("veto");
                        test.assertTrue(Cuts.tap(p), "No swing");
                        var before = Engine.of(p).orElseThrow();
                        test.assertFalse(
                                io.github.virtuouz.slop.combat.impl.Blocks.raise(p, 1),
                                "Guard raised");
                        test.assertTrue(
                                p.getTags().contains("veto_seen")
                                        && Engine.of(p).orElseThrow() == before,
                                "Guard interrupted the cut");
                        var arrow =
                                new net.minecraft.world.entity.projectile.Arrow(
                                        net.minecraft.world.entity.EntityType.ARROW, p.level());
                        var hp = p.getHealth();
                        io.github.virtuouz.slop.combat.impl.weapon.ProjectileContact.around(
                                p,
                                arrow,
                                p.getEyePosition(),
                                () -> p.hurt(p.damageSources().arrow(arrow, null), 4));
                        test.assertTrue(
                                p.getTags().contains("arrow_seen"), "Missing impact metadata");
                        test.assertTrue(p.getHealth() == hp, "Impact leaked");
                        test.succeed();
                    } finally {
                        p.getServer().getPlayerList().remove(p);
                    }
                });
    }

    private static boolean send(ServerPlayer player, Kind kind) {
        return io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves.input(
                player,
                new io.github.virtuouz.slop.combat.impl.move.net.InputMessage(
                        player.tickCount, kind, 0));
    }
}
