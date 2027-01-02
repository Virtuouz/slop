package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.move.engine.*;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.combat.impl.weapon.flail.Flail;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;

public final class FlailGameTest implements FabricGameTest {
    private static final ResourceLocation HOOK = ResourceLocation.parse("slop_combat:flail");

    private static ServerPlayer actor(GameTestHelper h) {
        var p =
                SwingEffectGameTest.player(
                        h,
                        new ItemStack(
                                BuiltInRegistries.ITEM.get(
                                        ResourceLocation.parse("slop_weapons:flail"))));
        h.assertTrue(WeaponRule.held(p) instanceof Flail, "Missing flail rule");
        return p;
    }

    private static void tap(GameTestHelper h, ServerPlayer p) {
        h.assertTrue(
                PlayerMoves.input(p, new InputMessage(1, InputMessage.Kind.PRESS, 0, 0)), "press");
        h.assertTrue(
                PlayerMoves.input(p, new InputMessage(2, InputMessage.Kind.RELEASE, 0, 0)),
                "release");
        h.assertTrue(Engine.of(p).isPresent(), "missing opener");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void rhythm(GameTestHelper h) {
        var p = actor(h);
        tap(h, p);
        var r = Engine.of(p).orElseThrow();
        var rule = WeaponRule.held(p);
        h.assertTrue(rule.window(r).buffer() == 1, "buffer");
        rule.pressed(p, r, WeaponRule.PressResult.ACCEPTED);
        var next = r.linked("left1", r.ask().held(), r.end());
        rule.entered(p, next);
        h.assertTrue(rule.force(p, next, p) > 1, "follow");
        var target = h.spawn(EntityType.ZOMBIE, 3, 2, 3);
        target.setNoAi(true);
        p.setYRot(0);
        target.moveTo(p.position().add(0, 0, 2));
        double direct = rule.force(p, next, target);
        target.moveTo(p.position().add(.9, 0, 2));
        h.assertTrue(rule.force(p, next, target) < direct, "off-centre catch");
        rule.hit(p, next, next.part().blows().getFirst(), p);
        h.assertTrue(rule.force(p, next, p) < .4, "cleave spent");
        rule.pressed(p, next, WeaponRule.PressResult.DISCARDED);
        h.assertTrue(rule.force(p, next, p) < 1, "mashing");
        var spoiled = next.linked("main2", next.ask().held(), next.end());
        rule.entered(p, spoiled);
        h.assertTrue("right2".equals(rule.redirect(p, spoiled)), "early press must go round");
        h.assertTrue(rule.redirect(p, spoiled) == null, "detour repeated");
        rule.over(p, next);
        h.assertTrue(rule.force(p, r, p) == 1, "interrupt");
        rule.pressed(p, r, WeaponRule.PressResult.ACCEPTED);
        rule.entered(p, r.linked("back1", r.ask().held(), r.end()));
        h.assertTrue(rule.force(p, r, p) == 1, "reverse");
        p.getServer().getPlayerList().remove(p);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fullBarOnly(GameTestHelper h) {
        var p = actor(h);
        var z = h.spawn(EntityType.ZOMBIE, 3, 2, 3);
        z.setNoAi(true);
        z.setOnGround(true);
        var rule = WeaponRule.held(p);
        h.assertFalse(rule.canBegin(p, HOOK), "fresh Hook");
        Stagger.add(z, p, 20);
        h.assertFalse(Flail.eligible(z), "one crash");
        Stagger.add(z, p, Knockdown.capacity(z));
        h.assertTrue(Flail.eligible(z), "full stagger");
        z.kill();
        h.assertFalse(Flail.eligible(z), "dead victim");
        p.getServer().getPlayerList().remove(p);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void separateGrips(GameTestHelper h) {
        var p = actor(h);
        var q = actor(h);
        tap(h, p);
        var r = Engine.of(p).orElseThrow();
        var rule = WeaponRule.held(p);
        rule.pressed(p, r, WeaponRule.PressResult.DISCARDED);
        h.assertTrue(rule.force(q, r, p) == 1, "other player");
        var old = WeaponSession.of(p);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.assertFalse(old.active(), "unequipped");
        h.assertTrue(WeaponSession.of(q).active(), "unrelated grip");
        p.getServer().getPlayerList().remove(p);
        q.getServer().getPlayerList().remove(q);
        h.succeed();
    }

    private static io.github.virtuouz.slop.combat.impl.move.Run hook(ServerPlayer p, double age) {
        var plan =
                io.github.virtuouz.slop.combat.impl.move.MoveData.plan(
                                p.registryAccess(),
                                ResourceLocation.parse("slop_combat:flail/hook"))
                        .orElseThrow();
        var active = Engine.of(p).orElseThrow();
        var run =
                io.github.virtuouz.slop.combat.impl.move.Run.opening(
                        2, plan, active.ask(), "hook", 0, 0);
        return io.github.virtuouz.slop.combat.impl.move.Run.opening(
                2, plan, active.ask(), "hook", p.getServer().getTickCount() - run.time(age), 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void captive(GameTestHelper h) {
        var p = actor(h);
        var q = actor(h);
        tap(h, p);
        var rule = WeaponRule.held(p);
        var z = h.spawn(EntityType.ZOMBIE, 3, 2, 3);
        z.setNoAi(true);
        z.setOnGround(true);
        var run = hook(p, 8);
        var blow = run.part().blows().getFirst();
        h.assertTrue(
                rule.beforeHit(p, run, blow, null, z) == WeaponRule.Resolution.MISS,
                "fresh victim");
        Stagger.add(z, p, Knockdown.capacity(z));
        h.assertTrue(rule.beforeHit(p, run, blow, null, z) == WeaponRule.Resolution.STORED, "wrap");
        var bite = p.damageSources().mobAttack(z);
        h.assertTrue(rule.incoming(p, bite, 3) == 0, "captive attacked holder");
        h.assertFalse(WeaponSession.of(q).hold(z, 2, 0), "second owner stole captive");
        rule.over(p, run);
        h.assertTrue(rule.incoming(p, bite, 3) == 3, "free enemy still suppressed");
        h.assertTrue(WeaponSession.of(q).hold(z, 2, 0), "interrupted hold");
        WeaponSession.of(q).release(z);
        // The next subcase measures an unobstructed launch. A surviving first
        // victim in the sweep can intercept the driven body before it flies.
        z.discard();
        var second = h.spawn(EntityType.ZOMBIE, 3, 2, 4);
        second.setNoAi(true);
        second.setOnGround(true);
        Stagger.add(second, p, Knockdown.capacity(second));
        h.assertTrue(
                rule.beforeHit(p, run, blow, null, second) == WeaponRule.Resolution.STORED,
                "second wrap");
        p.setYRot(90);
        rule.tick(p, hook(p, 30));
        h.assertTrue(second.getDeltaMovement().x < -.9, "aimed release");
        h.assertTrue(WeaponSession.of(q).hold(second, 2, 0), "release still pinned");
        WeaponSession.of(q).release(second);
        p.getServer().getPlayerList().remove(p);
        q.getServer().getPlayerList().remove(q);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bossAnchor(GameTestHelper h) {
        var p = actor(h);
        tap(h, p);
        var rule = WeaponRule.held(p);
        var mob = h.spawn(EntityType.WITHER, 3, 2, 3);
        mob.setNoAi(true);
        var at = mob.position();
        var run = hook(p, 8);
        h.assertTrue(WeaponSession.fixed(mob), "boss can move");
        h.assertTrue(
                rule.beforeHit(p, run, run.part().blows().getFirst(), null, mob)
                        == WeaponRule.Resolution.STORED,
                "wrap boss");
        rule.tick(p, hook(p, 30));
        h.assertTrue(
                mob.position().equals(at) && mob.getDeltaMovement().length() < .001,
                "boss dragged");
        p.getServer().getPlayerList().remove(p);
        h.succeed();
    }
}
