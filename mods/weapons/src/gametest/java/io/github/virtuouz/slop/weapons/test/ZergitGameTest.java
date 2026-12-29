package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.weapons.impl.NamedWeapons;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.zergit.Zergit;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

public final class ZergitGameTest implements FabricGameTest {
    private static final ResourceLocation OVERRUN = ResourceLocation.parse("slop_weapons:overrun");

    static {
        Stagger.ADDED.register((mob, by, points) -> {
            if (mob.getTags().contains("zergit_test") && points == 20) mob.addTag("staggered");
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "zergit_crowd")
    public void fiftyHostsAndTwoGivers(GameTestHelper h) {
        var first = player(h);
        var second = player(h);
        var hosts = new java.util.ArrayList<Mob>();
        for (int i = 0; i < 50; i++) {
            var mob = host(h, 1);
            // Keep the crowd above the structure walls and far enough apart to avoid cramming.
            mob.setPos(mob.getX() + i % 5, mob.getY() + 15, mob.getZ() + i / 5);
            hosts.add(mob);
            strike(first, mob, 5);
            strike(second, mob, 2);
        }
        h.runAfterDelay(
                5,
                () -> {
                    CombatSignals.ABILITY.invoker().onAbility(first, OVERRUN);
                    for (var mob : hosts) {
                        check(h, first, mob, 0);
                        check(h, second, mob, 2);
                        h.assertTrue(mob.getHealth() == 92.5, "Only the first player's five");
                        mob.discard();
                    }
                    h.getLevel().getServer().getPlayerList().remove(second);
                    done(h, first);
                });
    }

    private static ItemStack make(GameTestHelper h, long seed) {
        return NamedWeapons.create(
                        Zergit.ID, h.getLevel().registryAccess(), RandomSource.create(seed))
                .orElseThrow();
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, make(h, 607));
        p.doTick();
        p.doTick();
        return p;
    }

    private static void done(GameTestHelper h, ServerPlayer p) {
        h.getLevel().getServer().getPlayerList().remove(p);
        h.succeed();
    }

    private static Mob host(GameTestHelper h, int x) {
        Mob m = h.spawnWithNoFreeWill(EntityType.HUSK, x, 2, 1);
        m.setNoGravity(true);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        m.setHealth(100);
        return m;
    }

    private static void strike(ServerPlayer p, Mob host, int hits) {
        for (int i = 0; i < hits; i++) CombatSignals.HIT.invoker().onHit(p, host, 3, false, 1);
    }

    private static void check(GameTestHelper h, ServerPlayer p, Mob m, int expected) {
        int actual = Zergit.count(m, p);
        h.assertTrue(actual == expected, "Expected " + expected + " biters, got " + actual);
    }

    private static double speed(Mob m) {
        return m.getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 130)
    public void solo(GameTestHelper h) {
        var p = player(h);
        var m = host(h, 1);
        var other = host(h, 3);
        var base = speed(m);
        var stack = p.getMainHandItem();
        h.assertTrue(
                Abilities.own(p.registryAccess(), stack).getFirst().equals(OVERRUN), "Slot two");
        h.assertTrue(
                !Weapons.data(stack).score().equals(Weapons.data(make(h, 608)).score()),
                "Separate rolls");
        strike(p, m, 4);
        check(h, p, m, 4);
        h.assertTrue(speed(m) == base, "Too soon");
        strike(p, m, 2);
        check(h, p, m, 5);
        check(h, p, other, 0);
        h.assertTrue(speed(m) < base, "Slow");
        h.assertTrue(Zergit.outgoing(m.damageSources().mobAttack(m), 8) == 6, "Weak");
        h.runAfterDelay(58, () -> h.assertTrue(speed(m) < base, "Short slow"));
        h.runAfterDelay(62, () -> h.assertTrue(speed(m) == base, "Slow lingered"));
        h.runAfterDelay(78, () -> check(h, p, m, 5));
        h.runAfterDelay(82, () -> check(h, p, m, 4));
        h.runAfterDelay(
                102,
                () -> {
                    check(h, p, m, 3);
                    done(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160, batch = "zergit_jump")
    public void bothHandsJumpAndDecay(GameTestHelper h) {
        var p = player(h);
        var m = host(h, 1);
        var near = host(h, 2);
        var far = host(h, 4);
        var base = speed(m);
        var z = p.getMainHandItem();
        p.setItemInHand(InteractionHand.OFF_HAND, z);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        strike(p, m, 1);
        check(h, p, m, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WeaponItems.DAGGER));
        strike(p, m, 5);
        check(h, p, m, 5);
        h.assertTrue(speed(m) == base, "A pair needs ten");
        p.setItemInHand(InteractionHand.OFF_HAND, p.getMainHandItem());
        p.setItemInHand(InteractionHand.MAIN_HAND, z);
        strike(p, m, 5);
        check(h, p, m, 5);
        check(h, p, near, 5);
        check(h, p, far, 0);
        h.assertTrue(
                speed(m) < base && Zergit.outgoing(m.damageSources().mobAttack(m), 8) == 6,
                "Overwhelmed");
        h.runAfterDelay(62, () -> h.assertTrue(speed(m) == base, "Slow lingered"));
        h.runAfterDelay(118, () -> check(h, p, m, 5));
        h.runAfterDelay(122, () -> check(h, p, m, 4));
        h.runAfterDelay(
                142,
                () -> {
                    check(h, p, near, 3);
                    done(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "zergit_overrun")
    public void overrunAndSwap(GameTestHelper h) {
        var p = player(h);
        var m = host(h, 1);
        strike(p, m, 5);
        var z = p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        CombatSignals.ABILITY.invoker().onAbility(p, OVERRUN);
        check(h, p, m, 5);
        p.setItemInHand(InteractionHand.MAIN_HAND, z);
        CombatSignals.ABILITY.invoker().onAbility(p, OVERRUN);
        check(h, p, m, 0);
        float five = 100 - m.getHealth();
        h.assertTrue(five == 7.5, "Five dealt " + five);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(WeaponItems.DAGGER));
        strike(p, m, 11);
        check(h, p, m, 10);
        CombatSignals.ABILITY.invoker().onAbility(p, OVERRUN);
        CombatSignals.ABILITY.invoker().onAbility(p, OVERRUN);
        h.assertTrue(100 - m.getHealth() == 3 * five, "Exactly twice, once");
        check(h, p, m, 0);
        done(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoZergitsAndBoss(GameTestHelper h) {
        var p = player(h);
        p.setItemInHand(InteractionHand.OFF_HAND, make(h, 609));
        var m = host(h, 1);
        var other = host(h, 2);
        m.addTag("boss");
        m.addTag("zergit_test");
        var base = speed(m);
        strike(p, m, 1);
        strike(p, other, 1);
        check(h, p, m, 2);
        check(h, p, other, 2);
        strike(p, m, 1);
        check(h, p, m, 3);
        strike(p, m, 7);
        h.assertTrue(
                m.getTags().contains("staggered") && speed(m) == base, "Stagger instead of slow");
        m.kill();
        check(h, p, m, 0);
        done(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void saveUnloadAndReturn(GameTestHelper h) {
        var p = player(h);
        var m = host(h, 1);
        double base = speed(m);
        strike(p, m, 5);
        var saved = m.saveWithoutId(new CompoundTag());
        m.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        h.runAfterDelay(
                10,
                () -> {
                    var back = EntityType.HUSK.create(h.getLevel());
                    back.load(saved);
                    h.assertTrue(h.getLevel().addFreshEntity(back), "Return");
                    check(h, p, back, 5);
                    h.assertTrue(speed(back) < base, "Slow restored");
                    var again = back.saveWithoutId(new CompoundTag());
                    back.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                    h.runAfterDelay(
                            75,
                            () -> {
                                var last = EntityType.HUSK.create(h.getLevel());
                                last.load(again);
                                h.assertTrue(h.getLevel().addFreshEntity(last), "Second return");
                                check(h, p, last, 4);
                                h.assertTrue(speed(last) == base, "Expired while away");
                                done(h, p);
                            });
                });
    }
}
