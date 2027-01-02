package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.SwingTimer;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.dual.Dual;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/**
 * Enchantments of our weapons through Slop Combat. A sword with Sharpness V does 11/8 of a plain
 * one and a dagger with Sharpness III 1.25 times, whatever the attack and the hand.
 */
public final class EnchantedSwingGameTest implements FabricGameTest {
    private static final double SWORD = 11.0 / 8;

    private static ItemStack weapon(GameTestHelper helper, Item item, int sharpness) {
        ItemStack stack = new ItemStack(item);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.5,
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                1)));
        Weapons.refresh(stack, helper.getLevel().registryAccess());
        if (sharpness > 0) {
            stack.enchant(
                    helper.getLevel()
                            .registryAccess()
                            .lookupOrThrow(Registries.ENCHANTMENT)
                            .getOrThrow(Enchantments.SHARPNESS),
                    sharpness);
        }
        return stack;
    }

    /** One player with their own cow, and what each of their attacks took from it. */
    private static final class Fighter {
        final ServerPlayer player;
        final Mob cow;
        final List<Float> lost = new ArrayList<>();

        Fighter(GameTestHelper helper, ItemStack main, ItemStack off) {
            this(helper, main, off, 3.5);
        }

        Fighter(GameTestHelper helper, ItemStack main, ItemStack off, double x) {
            player = SwingEffectGameTest.player(helper, main, new Vec3(x, 2, 1.5));
            player.setItemSlot(EquipmentSlot.OFFHAND, off);
            cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(x, 2, 3.5));
            cow.setNoAi(true);
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            cow.setHealth(1000);
        }

        /** Attack number {@code number}, which lands on this player's cow only. */
        void attack(GameTestHelper helper, int number, int kind) {
            helper.assertTrue(Swings.attack(player, number, kind), "Swing refused");
        }

        void land(GameTestHelper helper, int number) {
            float before = cow.getHealth();
            helper.assertTrue(Swings.hits(player, number, List.of(cow.getId())), "Hit refused");
            lost.add(before - cow.getHealth());
        }
    }

    /**
     * Makes {@code ratio.length} attacks in a row with a plain sword and an enchanted one, and
     * checks by how much each did more.
     */
    private static void compare(
            GameTestHelper helper, int kind, ItemStack plainOff, ItemStack off, double... ratio) {
        boolean paired = !off.isEmpty();
        if (!paired) {
            cuts(helper, kind == AttackMessage.HEAVY, ratio[0]);
            return;
        }
        Fighter plain = new Fighter(helper, weapon(helper, WeaponItems.SWORD, 0), plainOff.copy());
        Fighter enchanted = new Fighter(helper, weapon(helper, WeaponItems.SWORD, 5), off.copy());
        Optional<DualWielding.Pair> pair = DualWielding.of(plain.player);
        Moveset moveset =
                pair.map(DualWielding.Pair::weapon)
                        .or(() ->
                                Movesets.of(
                                        plain.player.registryAccess(),
                                        plain.player.getMainHandItem()))
                        .orElseThrow()
                        .moveset();
        double speed = pair.map(DualWielding.Pair::speed).orElse(1.6);
        // Each follows as soon as the one before has ended, or the combo would start over.
        int start = 2;
        for (int i = 0; i < ratio.length; i++) {
            int number = i + 1;
            Attack attack =
                    kind == AttackMessage.HEAVY
                            ? moveset.heavy().orElseThrow()
                            : moveset.light().get(i);
            double length = SwingTimer.length(attack, speed);
            helper.runAfterDelay(
                    start,
                    () -> {
                        plain.attack(helper, number, kind);
                        enchanted.attack(helper, number, kind);
                    });
            helper.runAfterDelay(
                    start + attack.hitTick(length),
                    () -> {
                        plain.land(helper, number);
                        enchanted.land(helper, number);
                    });
            start += (int) Math.ceil(length) + 1;
        }
        helper.runAfterDelay(
                start,
                () -> {
                    for (int i = 0; i < ratio.length; i++) {
                        double got = enchanted.lost.get(i) / plain.lost.get(i);
                        helper.assertTrue(
                                Math.abs(got - ratio[i]) < 0.005,
                                (paired ? "Pair, " : "") + "attack " + (i + 1) + ": " + got);
                    }
                    for (Fighter fighter : List.of(plain, enchanted)) {
                        fighter.cow.discard();
                        helper.getLevel().getServer().getPlayerList().remove(fighter.player);
                    }
                    helper.succeed();
                });
    }

    /**
     * A sword alone fights with moves: the three cuts of its phrase, or its heavy cut. The two
     * stand apart, as a blade hurts whatever it passes.
     */
    private static void cuts(GameTestHelper helper, boolean heavy, double ratio) {
        Fighter plain =
                new Fighter(helper, weapon(helper, WeaponItems.SWORD, 0), ItemStack.EMPTY, 1.5);
        Fighter enchanted =
                new Fighter(helper, weapon(helper, WeaponItems.SWORD, 5), ItemStack.EMPTY, 6.5);
        List<Fighter> both = List.of(plain, enchanted);
        // When each cut is over: the phrase's begin at 0, 14, 22 and 30, the heavy one after the
        // hold.
        int[] over = heavy ? new int[] {6 + 14} : new int[] {14, 22, 30, 44};
        if (heavy) {
            helper.runAfterDelay(2, () -> both.forEach(one -> Cuts.hold(helper, one.player)));
        } else {
            for (int tick = 0; tick < 31; tick++) {
                helper.runAfterDelay(2 + tick, () -> both.forEach(one -> Cuts.tap(one.player)));
            }
        }
        float[] before = {1000, 1000};
        for (int at : over) {
            helper.runAfterDelay(
                    2 + at,
                    () -> {
                        for (int i = 0; i < 2; i++) {
                            Fighter one = both.get(i);
                            one.lost.add(before[i] - one.cow.getHealth());
                            before[i] = one.cow.getHealth();
                        }
                    });
        }
        helper.runAfterDelay(
                2 + over[over.length - 1] + 1,
                () -> {
                    for (int i = 0; i < over.length; i++) {
                        helper.assertTrue(plain.lost.get(i) > 0, "Cut " + (i + 1) + " missed");
                        double got = enchanted.lost.get(i) / plain.lost.get(i);
                        helper.assertTrue(
                                Math.abs(got - ratio) < 0.005, "Cut " + (i + 1) + ": " + got);
                    }
                    for (Fighter fighter : both) {
                        fighter.cow.discard();
                        helper.getLevel().getServer().getPlayerList().remove(fighter.player);
                    }
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aLightAttack(GameTestHelper helper) {
        compare(helper, AttackMessage.LIGHT, ItemStack.EMPTY, ItemStack.EMPTY, SWORD);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aHeavyAttack(GameTestHelper helper) {
        compare(helper, AttackMessage.HEAVY, ItemStack.EMPTY, ItemStack.EMPTY, SWORD);
    }

    // Where both hands strike, each has its share of its own damage.
    private static double ratio(DualWielding.Pair pair, Hand struck) {
        double main = Dual.lightFactor(1, pair, Hand.MAIN) * Hand.MAIN.share(struck);
        double off = Dual.lightFactor(1, pair, Hand.OFF) * Hand.OFF.share(struck);
        if (struck == Hand.BOTH) {
            // The third sword cut and the third dagger cut land together.
            main *= 1.3;
            off *= 0.9;
        }
        return (11 * main + 7.2 * off) / (8 * main + 5.76 * off);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void eachHandWithItsOwn(GameTestHelper helper) {
        ItemStack plain = weapon(helper, WeaponItems.DAGGER, 0);
        ServerPlayer player =
                SwingEffectGameTest.player(helper, weapon(helper, WeaponItems.SWORD, 0));
        player.setItemSlot(EquipmentSlot.OFFHAND, plain.copy());
        DualWielding.Pair pair = DualWielding.of(player).orElseThrow();
        helper.getLevel().getServer().getPlayerList().remove(player);
        double[] ratios = pair.hands().stream().mapToDouble(hand -> ratio(pair, hand)).toArray();
        helper.assertTrue(
                pair.hands().contains(Hand.OFF) && pair.hands().contains(Hand.MAIN),
                "Hands " + pair.hands());
        compare(helper, AttackMessage.LIGHT, plain, weapon(helper, WeaponItems.DAGGER, 3), ratios);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aHeavyAttackWithBoth(GameTestHelper helper) {
        // Both hands strike, each with half its own damage and by its own speed.
        double sword = 1.6 * 1.7;
        double dagger = 2 * 1.6;
        double both = (11 * sword + 7.2 * dagger) / (8 * sword + 5.76 * dagger);
        compare(
                helper,
                AttackMessage.HEAVY,
                weapon(helper, WeaponItems.DAGGER, 0),
                weapon(helper, WeaponItems.DAGGER, 3),
                both);
    }
}
