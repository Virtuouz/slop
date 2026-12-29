package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.bench.GemRules;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.weapons.impl.NamedWeapons;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import io.github.virtuouz.slop.weapons.impl.gem.Seed;
import io.github.virtuouz.slop.weapons.impl.zergit.Zergit;
import java.util.List;
import java.util.Optional;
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
    private static ResourceLocation own(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", name);
    }

    private static ItemStack plain(GameTestHelper h, String rarity, String material) {
        var stack = new ItemStack(WeaponItems.DAGGER);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                .5,
                                Optional.of(own(rarity)),
                                Optional.of(own(material)),
                                Optional.of(own("shiv_blade")),
                                Optional.of(own("short_grip")),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                WeaponData.VERSION)));
        Weapons.refresh(stack, h.getLevel().registryAccess());
        return stack;
    }

    private static boolean socket(GameTestHelper h, ItemStack weapon, String gem, int slot) {
        var stone = GemItem.of(own(gem));
        var view =
                new BenchView(
                        h.getLevel().registryAccess(),
                        weapon.copy(),
                        ItemStack.EMPTY,
                        stone.copy(),
                        false);
        var offer = BenchTabs.all().get(Workbench.GEM_TAB).offer(view, Integer.toString(slot));
        var result = Rework.setGem(h.getLevel().registryAccess(), weapon, stone, slot);
        h.assertTrue(stone.isEmpty() == result.isEmpty(), "Only a successful setting costs a gem");
        h.assertTrue(
                (offer instanceof BenchOffer.Change) == result.isEmpty(),
                "Bench and direct setting disagree");
        if (offer instanceof BenchOffer.Change change) {
            h.assertTrue(
                    ItemStack.isSameItemSameComponents(weapon, change.result()),
                    "Preview differs from result");
            if (gem.equals("hungerseed"))
                h.assertTrue(change.warning().isPresent(), "Missing transformation warning");
        }
        return result.isEmpty();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void seedRequirements(GameTestHelper h) {
        for (var weapon :
                List.of(
                        plain(h, "epic", "iron"),
                        plain(h, "rare", "diamond"),
                        make(h, 693),
                        new ItemStack(WeaponItems.SWORD)))
            h.assertTrue(!socket(h, weapon, "hungerseed", 0), "Invalid blade accepted");
        var epic = plain(h, "epic", "diamond");
        h.assertTrue(socket(h, epic, "hungerseed", 0), "Diamond epic refused");
        epic.set(Seed.FED, 74);
        h.assertTrue(
                socket(h, epic, "blood_debt", 0) && !epic.has(Seed.FED),
                "Seed survived replacement");
        h.assertTrue(
                socket(h, epic, "hungerseed", 0) && !epic.has(Seed.FED),
                "New seed inherited kills");
        h.assertTrue(
                GemItem.data(h.getLevel().registryAccess(), GemItem.of(Seed.ID))
                                .orElseThrow()
                                .weight()
                        == 0,
                "Seed in chests");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void seedUsesSharedGemRules(GameTestHelper h) {
        var regs = h.getLevel().registryAccess();
        for (var kind : GearSlot.values()) {
            var refusal = GemRules.refusal(regs, List.of(), 2, kind, GemItem.of(Seed.ID), 0);
            h.assertTrue(refusal.isEmpty() == (kind == GearSlot.WEAPON), "Wrong fit for " + kind);
        }
        var blade = plain(h, "legendary", "diamond");
        h.assertTrue(socket(h, blade, "hungerseed", 0), "First seed refused");
        h.assertTrue(!socket(h, blade, "hungerseed", 1), "Duplicate seed accepted");

        // A saved dagger can carry more gems than its current slot limit.
        var epic = plain(h, "epic", "diamond");
        var data = Weapons.data(epic).withGems(List.of(own("blood_debt"), Seed.ID));
        epic.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        epic.set(Seed.FED, 24);
        var p = player(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, epic);
        host(h, 1).hurt(p.damageSources().playerAttack(p), 500);
        h.assertTrue(epic.getOrDefault(Seed.FED, 0) == 24, "Sleeping seed fed or lost progress");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void turning(GameTestHelper h) {
        var p = player(h);
        var blade = plain(h, "legendary", "netherite");
        var regs = h.getLevel().registryAccess();
        h.assertTrue(
                socket(h, blade, "blood_debt", 0) && socket(h, blade, "hungerseed", 1), "Two gems");
        h.assertTrue(Seed.goal(regs) == 250 && Seed.stage(regs, blade) == 0, "Empty seed");
        p.setItemInHand(InteractionHand.MAIN_HAND, blade);
        var baby = h.spawnWithNoFreeWill(EntityType.COW, 1, 2, 1);
        baby.setBaby(true);
        baby.hurt(p.damageSources().playerAttack(p), 500);
        h.assertTrue(!blade.has(Seed.FED), "Baby fed seed");
        blade.setDamageValue(blade.getMaxDamage());
        host(h, 1).hurt(p.damageSources().playerAttack(p), 500);
        h.assertTrue(!blade.has(Seed.FED), "Broken blade fed");
        blade.setDamageValue(0);
        host(h, 1).hurt(p.damageSources().playerAttack(p), 500);
        h.assertTrue(blade.getOrDefault(Seed.FED, 0) == 1, "First kill missing");
        blade.set(Seed.FED, 125);
        h.assertTrue(Seed.stage(regs, blade) == 1, "Half full");
        blade.set(Seed.FED, 248);
        blade.setDamageValue(blade.getMaxDamage() / 2);
        blade.enchant(
                regs.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                        .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS),
                2);
        var enchantments = blade.getEnchantments();
        var second = player(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var dropped = p.drop(blade, false);
        var chest = new net.minecraft.world.SimpleContainer(27);
        chest.setItem(0, ItemStack.parse(regs, dropped.getItem().save(regs)).orElseThrow());
        dropped.discard();
        blade = chest.removeItemNoUpdate(0);
        second.setItemInHand(InteractionHand.MAIN_HAND, blade);
        host(h, 1).hurt(second.damageSources().playerAttack(second), 500);
        h.assertTrue(
                blade.getOrDefault(Seed.FED, 0) == 249 && Seed.stage(regs, blade) == 2,
                "Transfer or last stage");
        host(h, 1).hurt(second.damageSources().playerAttack(second), 500);
        var data = Weapons.data(blade);
        h.assertTrue(
                Zergit.held(blade) && data.gems().isEmpty() && !blade.has(Seed.FED),
                "Still hungry");
        h.assertTrue(
                data.material().orElseThrow().equals(own("iron"))
                        && data.rarity().orElseThrow().equals(own("uncommon"))
                        && data.effects().equals(Weapons.data(make(h, 693)).effects()),
                "Recipe");
        h.assertTrue(
                blade.getEnchantments().equals(enchantments)
                        && Math.abs(blade.getMaxDamage() / 2 - blade.getDamageValue()) <= 1,
                "Wear and enchantments");
        h.getLevel().getServer().getPlayerList().remove(second);
        done(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 170)
    public void hostInfection(GameTestHelper h) {
        var p = player(h);
        var q = player(h);
        for (int i = 0; i < 70; i++) {
            p.tick();
            q.tick();
        }
        var body = host(h, 1);
        body.addTag("slop_events.host");
        for (int i = 0; i < 5; i++) {
            p.invulnerableTime = 0;
            p.hurt(body.damageSources().mobAttack(body), 1);
        }
        q.hurt(body.damageSources().mobAttack(body), 1);
        h.assertTrue(Zergit.infection(p) == 5 && Zergit.infection(q) == 1, "Independent players");
        h.assertTrue(
                p.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(Zergit.ID)
                        && !q.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(Zergit.ID),
                "Slow");
        h.assertTrue(Zergit.outgoing(p.damageSources().playerAttack(p), 4) == 3, "Weak");
        var saved = p.saveWithoutId(new CompoundTag());
        h.getLevel().getServer().getPlayerList().remove(p);
        var back = player(h);
        back.load(saved);
        Zergit.restore(back);
        h.assertTrue(Zergit.infection(back) == 5, "Logout cleared brood early");
        q.kill();
        h.assertTrue(Zergit.infection(q) == 0, "Death left brood");
        h.getLevel().getServer().getPlayerList().remove(q);
        body.hurt(back.damageSources().playerAttack(back), 500);
        var drops =
                h.getLevel()
                        .getEntitiesOfClass(
                                net.minecraft.world.entity.item.ItemEntity.class,
                                body.getBoundingBox().inflate(2),
                                drop -> Seed.ID.equals(drop.getItem().get(GemItem.GEM)));
        h.assertTrue(drops.size() == 1, "Host drop");
        h.runAfterDelay(
                86,
                () -> {
                    h.assertTrue(
                            Zergit.infection(back) == 4
                                    && !back.getAttribute(Attributes.MOVEMENT_SPEED)
                                            .hasModifier(Zergit.ID),
                            "Decay on return");
                    done(h, back);
                });
    }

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
