package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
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

public class RopeDartGameTest implements FabricGameTest {
    private static ItemStack dart() {
        return new ItemStack(
                BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:rope_dart")));
    }

    private static Run at(ServerPlayer p, String graph, String node, int clip) {
        var id = ResourceLocation.parse("slop_combat:rope_dart/" + graph);
        var plan = MoveData.plan(p.registryAccess(), id).orElseThrow();
        var ask = Wish.of(p, id, Steering.NONE, false, false).orElseThrow();
        var run = Run.opening(1, plan, ask, node, p.level().getGameTime(), clip);
        var rule = WeaponRule.of(run);
        rule.entered(p, run);
        rule.tick(p, run);
        return run;
    }

    private static boolean far(ServerPlayer p) {
        return WeaponRule.held(p).choose(p, null, Steering.NONE).tap() != null;
    }

    private static void remove(ServerPlayer p) {
        p.getServer().getPlayerList().remove(p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void manualAndIndependent(GameTestHelper t) {
        var a = SwingEffectGameTest.player(t, dart());
        var b = SwingEffectGameTest.player(t, dart(), new Vec3(1, 2, 1));
        try {
            t.assertTrue(!far(a) && !far(b), "start short");
            var rule = WeaponRule.held(a);
            rule.over(a, at(a, "switch", "switchout", 4));
            t.assertTrue(!far(a), "interrupted before release");
            rule.over(a, at(a, "switch", "switchout", 12));
            t.assertTrue(far(a) && !far(b), "shared stance");
            rule.over(a, at(a, "special", "stab", 2));
            t.assertTrue(far(a), "flight switched stance");
            rule.over(a, at(a, "switch", "switchin", 17));
            t.assertTrue(!far(a), "manual return");
            rule.over(a, at(a, "switch", "switchout", 12));
            a.setItemSlot(EquipmentSlot.MAINHAND, dart());
            t.assertTrue(!far(a), "replacement grip kept stale state");
        } finally {
            remove(a);
            remove(b);
        }
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void pullAndRelease(GameTestHelper t) {
        var p = SwingEffectGameTest.player(t, dart());
        var foe = t.spawn(EntityType.HUSK, 3, 2, 5);
        foe.setNoAi(true);
        try {
            var rule = WeaponRule.held(p);
            double gap = p.distanceTo(foe);
            var miss = at(p, "special", "pull", 8);
            t.assertTrue(p.distanceTo(foe) == gap, "unearned pull");
            rule.over(p, miss);
            var shot = at(p, "long", "long", 15);
            rule.hit(p, shot, shot.part().blows().getFirst(), foe);
            rule.over(p, shot);
            var run = at(p, "special", "pull", 8);
            t.assertTrue(p.distanceTo(foe) < gap, "pull missed mobile target");
            rule.over(p, run);
            var push = WeaponSession.of(p).drive(foe, p.position(), .1, 0, 0);
            t.assertTrue(push.travel().lengthSqr() == 0, "interrupted hold remains");
            var hook = at(p, "special", "stab", 10);
            t.assertTrue(Tether.of(p) != null, "hook did not latch");
            rule.over(p, hook);
            t.assertTrue(Tether.of(p) == null, "stopped hook still attached");
            var session = WeaponSession.of(p);
            p.kill();
            t.assertTrue(!session.active(), "dead owner has live session");
        } finally {
            remove(p);
        }
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void undersideIsASwingNotAMantle(GameTestHelper t) {
        var p = SwingEffectGameTest.player(t, dart());
        try {
            t.setBlock(3, 5, 4, net.minecraft.world.level.block.Blocks.STONE);
            p.setXRot(-25);
            var cast = at(p, "terrain", "ledge", 8);
            var cable = Tether.of(p);
            t.assertTrue(cable != null && !cable.mantle(), "Tried to climb through beam");
            t.assertTrue(
                    Math.abs(cable.pin().y - t.absoluteVec(new Vec3(3, 5, 4)).y) < .001,
                    "Head missed the underside");
            WeaponRule.of(cast).over(p, cast);
            t.assertTrue(Tether.of(p) == null, "Stopped swing kept the pin");
        } finally {
            remove(p);
        }
        t.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void pullCannotMoveBossEvenAfterHit(GameTestHelper t) {
        var p = SwingEffectGameTest.player(t, dart());
        try {
            var boss =
                    (net.minecraft.world.entity.Mob)
                            BuiltInRegistries.ENTITY_TYPE
                                    .get(ResourceLocation.parse("slop_bosses:aveline"))
                                    .create(t.getLevel());
            boss.setNoAi(true);
            boss.setPos(t.absoluteVec(new Vec3(3.5, 2, 4.5)));
            t.getLevel().addFreshEntity(boss);
            var before = boss.position();
            var rule = WeaponRule.held(p);
            var shot = at(p, "long", "long", 15);
            rule.hit(p, shot, shot.part().blows().getFirst(), boss);
            rule.over(p, shot);
            var pull = at(p, "special", "pull", 8);
            t.assertTrue(
                    WeaponSession.fixed(boss) && boss.position().equals(before),
                    "Boss moved after a long hit");
            t.assertTrue(Cables.view(p).isEmpty(), "Boss stayed on the pull line");
            rule.over(p, pull);
        } finally {
            remove(p);
        }
        t.succeed();
    }
}
