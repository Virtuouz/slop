package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.weapon.WeaponActions;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.rapier.Rapier;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.HashSet;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class RapierGameTest implements FabricGameTest {
    private static ServerPlayer player(GameTestHelper h) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_weapons:rapier"));
        return SwingEffectGameTest.player(h, new ItemStack(item));
    }

    private record Arena(ServerPlayer p, Husk mob, Rapier rule) {
        void hit(Vec3 point, String node) {
            mob.invulnerableTime = 0;
            rule.strike(p, mob, point, node, 1, 6);
        }

        void end(GameTestHelper h) {
            p.getServer().getPlayerList().remove(p);
            h.succeed();
        }
    }

    private static Arena start(GameTestHelper h) {
        var p = player(h);
        var m = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 4.5));
        m.setBaby(false);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(150);
        m.setHealth(150);
        m.setYBodyRot(180);
        var r = (Rapier) WeaponRule.held(p);
        r.acquire(p);
        h.assertTrue(r.progress(p) == 0, "First aim missed");
        return new Arena(p, m, r);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sequence(GameTestHelper h) {
        var a = start(h);
        var r = a.rule;
        var points = new HashSet<Vec3>();
        for (int i = 0; i < 3; i++) {
            var q = r.point(a.p);
            h.assertTrue(points.add(q), "Repeated point");
            a.hit(q.add(0, .19, 0), "main");
            h.assertTrue(r.progress(a.p) == i, "Wrong height paid");
            a.hit(q.add(.36, 0, 0), "main");
            h.assertTrue(r.progress(a.p) == i, "Wrong point paid");
            a.hit(q, "main");
            h.assertTrue(r.progress(a.p) == i + 1, "Real point failed");
        }
        var heart = r.point(a.p);
        a.hit(heart, "left");
        h.assertTrue(r.progress(a.p) == 3, "Side check spent heart");
        float before = a.mob.getHealth();
        a.hit(heart, "follow_3");
        h.assertTrue(r.progress(a.p) == -1 && before - a.mob.getHealth() > 20, "Heart");
        a.hit(heart, "follow_3");
        h.assertTrue(before - a.mob.getHealth() < 34, "Double payment");
        a.end(h);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void independent(GameTestHelper h) {
        var a = start(h);
        var b = player(h);
        a.rule.acquire(b);
        h.assertTrue(a.rule.progress(b) == 0, "Second owner");
        a.p.getInventory().setItem(a.p.getInventory().selected, ItemStack.EMPTY);
        h.assertTrue(a.rule.progress(a.p) == -1 && a.rule.progress(b) == 0, "Grip isolation");
        a.mob.kill();
        h.assertTrue(a.rule.progress(b) == -1, "Dead enemy");
        b.getServer().getPlayerList().remove(b);
        a.end(h);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 145)
    public void expiry(GameTestHelper h) {
        var a = start(h);
        h.runAfterDelay(90, () -> a.hit(a.rule.point(a.p), "main"));
        h.runAfterDelay(
                121,
                () -> {
                    h.assertTrue(a.rule.progress(a.p) == -1, "Hit refreshed expiry");
                    a.end(h);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interrupted(GameTestHelper h) {
        var a = start(h);
        Stagger.fill(a.p, a.mob.damageSources().mobAttack(a.mob), 10);
        h.assertTrue(a.rule.progress(a.p) == -1, "Stagger kept points");
        a.end(h);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ownerDeath(GameTestHelper h) {
        var a = start(h);
        a.p.kill();
        h.assertTrue(a.rule.progress(a.p) == -1, "Dead owner");
        a.end(h);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void delayed(GameTestHelper h) {
        var a = start(h);
        a.hit(a.rule.point(a.p), "release_special");
        h.assertTrue(a.mob.getHealth() == 150, "Paid early");
        h.runAfterDelay(
                9,
                () -> {
                    h.assertTrue(a.mob.getHealth() < 150, "No delayed payment");
                    a.end(h);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void parry(GameTestHelper h) {
        var a = start(h);
        WeaponActions.guard(a.p, 0, 2, 7);
        h.assertTrue(WeaponActions.catchHit(a.p, a.mob.getUUID()), "Bind");
        a.hit(a.rule.point(a.p), "signature");
        h.assertTrue(
                a.rule.progress(a.p) == 1 && !WeaponActions.counter(a.p, a.mob.getUUID()),
                "Riposte");
        a.end(h);
    }
}
