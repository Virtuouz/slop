package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.weapon.*;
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

public final class ChainSickleGameTest implements FabricGameTest {
    private static ServerPlayer equip(GameTestHelper h) {
        return SwingEffectGameTest.player(
                h,
                new ItemStack(
                        BuiltInRegistries.ITEM.get(
                                ResourceLocation.parse("slop_weapons:chain_sickle"))));
    }

    private static void leave(ServerPlayer p) {
        p.getServer().getPlayerList().remove(p);
    }

    private static boolean cast(ServerPlayer p, int seq) {
        return PlayerMoves.input(p, new InputMessage(seq, InputMessage.Kind.ABILITY, 0, 1));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ownership(GameTestHelper h) {
        var p = equip(h);
        var q = equip(h);
        var mob = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        var a = WeaponSession.of(p);
        var b = WeaponSession.of(q);
        h.assertTrue(a.hold(mob, 20, 0) && !b.hold(mob, 20, 0), "second hook stole target");
        a.release(mob);
        h.assertTrue(b.hold(mob, 20, 0), "could not claim released target");
        q.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        h.runAfterDelay(
                3,
                () -> {
                    h.assertTrue(!b.active() && a.hold(mob, 10, 0), "stowing retained grip");
                    mob.kill();
                    h.assertTrue(!a.hold(mob, 20, 0), "held dead victim");
                    leave(p);
                    leave(q);
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fixedTargets(GameTestHelper h) {
        var p = equip(h);
        var boss = h.spawnWithNoFreeWill(EntityType.RAVAGER, new Vec3(3.5, 2, 4.5));
        h.assertTrue(WeaponSession.fixed(p), "player movable");
        var session = WeaponSession.of(p);
        h.assertTrue(!session.hold(boss, 20, 1), "held large body");
        h.assertTrue(
                session.drive(boss, p.position(), 1, 0, 0).travel().length() == 0,
                "moved large body");
        leave(p);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void miss(GameTestHelper h) {
        var p = equip(h);
        h.runAfterDelay(
                4,
                () -> {
                    h.assertTrue(
                            AbilityData.slot(p, 1)
                                    .orElseThrow()
                                    .toString()
                                    .equals("slop_combat:chain_sickle"),
                            "slot");
                    h.assertTrue(cast(p, 1), "cast");
                });
        h.runAfterDelay(
                30,
                () ->
                        h.assertTrue(
                                Engine.of(p).orElseThrow().node().equals("reap_miss"),
                                "empty return"));
        h.runAfterDelay(
                65,
                () -> {
                    h.assertTrue(!cast(p, 2), "cooldown");
                    leave(p);
                    h.succeed();
                });
    }

    private static void haul(GameTestHelper h, boolean interrupt) {
        var p = equip(h);
        var mob = target(h, 6.6);
        h.runAfterDelay(4, () -> h.assertTrue(cast(p, 1), "ability refused"));
        h.runAfterDelay(
                31,
                () -> {
                    h.assertTrue(!Cables.view(p).isEmpty(), "no live cable");
                    if (interrupt) Engine.stop(p);
                });
        h.runAfterDelay(
                41,
                () -> {
                    if (interrupt)
                        h.assertTrue(Cables.view(p).isEmpty(), "interruption retained cable");
                    else
                        h.assertTrue(
                                mob.distanceTo(p) < 3.5,
                                "haul did not close distance " + mob.distanceTo(p));
                    leave(p);
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interruption(GameTestHelper h) {
        haul(h, true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void reel(GameTestHelper h) {
        haul(h, false);
    }

    private static net.minecraft.world.entity.monster.Husk target(GameTestHelper h, double z) {
        var mob = EntityType.HUSK.create(h.getLevel());
        mob.moveTo(h.absoluteVec(new Vec3(3.5, 2, z)));
        mob.setNoAi(true);
        // A randomly affixed target can blink out of a successful catch.
        io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs.assign(
                mob, io.github.virtuouz.slop.mobaffixes.mob.Tier.NONE, java.util.List.of(), false);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void branch(GameTestHelper h, int direction) {
        var p = equip(h);
        target(h, 6.6);
        h.runAfterDelay(4, () -> h.assertTrue(cast(p, 1), "cast"));
        for (int i = 34; i <= 48; i++)
            h.runAfterDelay(
                    i,
                    () -> {
                        var r = Engine.of(p).orElse(null);
                        if (r != null
                                && r.node().equals("reap_cut")
                                && r.tick(p.getServer().getTickCount()) >= 34
                                && r.tick(p.getServer().getTickCount()) < 35) {
                            PlayerMoves.input(
                                    p, new InputMessage(2, InputMessage.Kind.PRESS, direction, 0));
                            PlayerMoves.input(
                                    p,
                                    new InputMessage(3, InputMessage.Kind.RELEASE, direction, 0));
                        }
                    });
        h.runAfterDelay(
                49,
                () -> {
                    var node = Engine.of(p).map(r -> r.node()).orElse("ended");
                    h.assertTrue(
                            node.equals(direction == 0 ? "reap_swing" : "reap_slam"),
                            "catch went to " + node);
                    leave(p);
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swing(GameTestHelper h) {
        branch(h, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void slam(GameTestHelper h) {
        branch(h, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ownerDeath(GameTestHelper h) {
        var p = equip(h);
        var q = equip(h);
        var mob = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        h.assertTrue(WeaponSession.of(p).hold(mob, 60, 0), "first grip");
        p.kill();
        h.runAfterDelay(
                3,
                () -> {
                    h.assertTrue(WeaponSession.of(q).hold(mob, 20, 0), "dead owner retained hook");
                    leave(p);
                    leave(q);
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void cover(GameTestHelper h) {
        var p = equip(h);
        var mob = target(h, 6.6);
        h.setBlock(
                new net.minecraft.core.BlockPos(3, 3, 4),
                net.minecraft.world.level.block.Blocks.STONE);
        h.runAfterDelay(4, () -> h.assertTrue(cast(p, 1), "cast"));
        h.runAfterDelay(
                32,
                () -> {
                    h.assertTrue(
                            Engine.of(p).orElseThrow().node().equals("reap_miss"),
                            "hook through cover");
                    h.assertTrue(mob.getHealth() == mob.getMaxHealth(), "damaged through cover");
                    leave(p);
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void tow(GameTestHelper h) {
        var p = equip(h);
        var boss = h.spawnWithNoFreeWill(EntityType.RAVAGER, new Vec3(3.5, 2, 6));
        Vec3 start = boss.position();
        h.runAfterDelay(4, () -> h.assertTrue(cast(p, 1), "cast"));
        h.runAfterDelay(28, () -> h.assertTrue(Tether.of(p) != null, "missing tow line"));
        h.runAfterDelay(
                42,
                () -> {
                    h.assertTrue(Tether.of(p) == null, "tow line survived the landing");
                    h.assertTrue(
                            start.subtract(boss.position()).horizontalDistance() < .1,
                            "moved anchor " + boss.position().subtract(start));
                    h.assertTrue(
                            p.distanceTo(boss) < 3 && p.distanceTo(boss) > 1.1,
                            "tow gap " + p.distanceTo(boss));
                    leave(p);
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 135)
    public void special(GameTestHelper h) {
        var p = equip(h);
        var m = target(h, 7.1);
        m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)
                .setBaseValue(1);
        h.runAfterDelay(
                3,
                () ->
                        h.assertTrue(
                                PlayerMoves.input(
                                        p, new InputMessage(1, InputMessage.Kind.PRESS, 0)),
                                "press"));
        h.runAfterDelay(
                9,
                () ->
                        h.assertTrue(
                                PlayerMoves.input(
                                        p, new InputMessage(2, InputMessage.Kind.HOLD, 0, 1)),
                                "hold"));
        // Same 36 ticks of held input as the recorded full windup.
        h.runAfterDelay(
                45,
                () -> {
                    h.assertTrue(Engine.of(p).orElseThrow().charge() != null, "early release");
                    h.assertTrue(
                            PlayerMoves.input(
                                    p, new InputMessage(3, InputMessage.Kind.RELEASE, 0, 1)),
                            "release");
                });
        h.runAfterDelay(66, () -> h.assertTrue(!Cables.view(p).isEmpty(), "weight missed"));
        h.runAfterDelay(
                103,
                () -> {
                    h.assertTrue(Cables.view(p).isEmpty(), "grip lasted past the slam");
                    h.assertTrue(p.distanceTo(m) < 2.5, "slam failed to close");
                    float before = m.getHealth();
                    h.runAfterDelay(
                            12,
                            () -> {
                                h.assertTrue(m.getHealth() < before, "returning blade missed");
                                leave(p);
                                h.succeed();
                            });
                });
    }
}
