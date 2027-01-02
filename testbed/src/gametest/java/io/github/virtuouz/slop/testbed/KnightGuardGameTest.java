package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.ShieldRules;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import java.util.Random;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** A fifth policy. Use the same arena, seeds and warnings, but close behind the guard. */
public final class KnightGuardGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void equippedSword(GameTestHelper test) {
        var actor = SwingEffectGameTest.player(test, new ItemStack(WeaponItems.SWORD));
        var graph = Weapon.of(actor).orElseThrow().moves();
        actor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        test.assertTrue(
                Weapon.of(actor)
                        .orElseThrow()
                        .moves()
                        .light()
                        .toString()
                        .equals("slop_combat:knight"),
                "explicit sword assignment");
        actor.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        test.assertTrue(Weapon.of(actor).orElseThrow().moves().equals(graph), "sword graph");
        Leaving.leave(actor);
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void otherShieldPartnersKeepTheirMoves(GameTestHelper test) {
        var actor = SwingEffectGameTest.player(test, new ItemStack(Items.IRON_AXE));
        for (String name :
                java.util.List.of(
                        "minecraft:iron_axe",
                        "minecraft:mace",
                        "slop_weapons:battle_axe",
                        "slop_weapons:mace",
                        "slop_weapons:rapier",
                        "slop_weapons:lance",
                        "slop_weapons:chain_blade",
                        "slop_weapons:chain_saber",
                        "slop_weapons:anchor_chain")) {
            var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(name));
            if (item.isEmpty()) continue;
            actor.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item.get()));
            actor.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            var moves = Weapon.of(actor).map(Weapon::moves);
            var slots = AbilityData.slots(actor);
            actor.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            test.assertFalse(ShieldRules.equipped(actor), name + " claimed the shield");
            test.assertTrue(
                    Weapon.of(actor).map(Weapon::moves).equals(moves), name + " changed moves");
            test.assertTrue(AbilityData.slots(actor).equals(slots), name + " changed slots");
        }
        Leaving.leave(actor);
        test.succeed();
    }

    private static void fight(GameTestHelper test, boolean boss, int seed) {
        var random = new Random(seed);
        int first = 25 + random.nextInt(10);
        var item = Items.IRON_SWORD;
        var actor = SwingEffectGameTest.player(test, new ItemStack(item));
        // Embedded players have no inbound movement packets to tick equipment.
        // Settle spawn protection and apply the held item's real modifiers.
        for (int i = 0; i < 61; i++) actor.tick();
        actor.getMainHandItem()
                .forEachModifier(
                        EquipmentSlot.MAINHAND,
                        (type, modifier) -> {
                            var attribute = actor.getAttribute(type);
                            if (attribute != null && !attribute.hasModifier(modifier.id()))
                                attribute.addTransientModifier(modifier);
                        });
        actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        actor.setHealth(100);
        actor.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        // Random affixes can regenerate above the baseline or displace a stationary fighter.
        var target = EntityType.HUSK.create(test.getLevel());
        target.moveTo(test.absoluteVec(new Vec3(3.5, 2, 3.5)));
        target.setNoAi(true);
        AffixedMobs.assign(target, Tier.NONE, java.util.List.of(), false);
        test.getLevel().addFreshEntity(target);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        target.getAttribute(Attributes.ARMOR).setBaseValue(15);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        target.setHealth(500);
        KnightFightsGameTest.measure(test, actor, target, true, boss, "GUARD", seed);
        class Policy {
            int next = first, sequence, counters, release = -1;

            void step(int tick) {
                Vec3 delta = target.position().subtract(actor.position()).multiply(1, 0, 1);
                actor.setYRot((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
                actor.setYHeadRot(actor.getYRot());
                double gap = delta.length() - (target.getBbWidth() / 2 + 1.32);
                actor.move(MoverType.SELF, delta.normalize().scale(Math.clamp(gap, -.19, .19)));
                if (tick == release) actor.stopUsingItem();
                if (tick == next - 3) actor.startUsingItem(InteractionHand.OFF_HAND);
                if (tick == next) {
                    if (delta.length() <= 2.65) {
                        actor.hurt(target.damageSources().mobAttack(target), 5);
                        if (PlayerMoves.input(
                                actor,
                                new InputMessage(
                                        ++sequence, Kind.STEER, 0, InputMessage.SHIELD_ATTACK)))
                            counters++;
                    }
                    release = tick + 19;
                    next += 30 + random.nextInt(12);
                }
            }
        }
        var bot = new Policy();
        for (int tick = 0; tick < 160; tick++) {
            int at = tick;
            test.runAfterDelay(5 + tick, () -> bot.step(at));
        }
        test.runAfterDelay(
                166,
                () -> {
                    Leaving.leave(actor);
                    test.assertTrue(bot.counters > 0, "No braced reply");
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "knight_reply", timeoutTicks = 210)
    public void bossGuard0(GameTestHelper test) {
        fight(test, true, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "knight_reply", timeoutTicks = 210)
    public void bossGuard1(GameTestHelper test) {
        fight(test, true, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "knight_reply", timeoutTicks = 210)
    public void bossGuard2(GameTestHelper test) {
        fight(test, true, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "knight_reply", timeoutTicks = 210)
    public void bossGuard3(GameTestHelper test) {
        fight(test, true, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "knight_reply", timeoutTicks = 210)
    public void bossGuard4(GameTestHelper test) {
        fight(test, true, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "knight_reply", timeoutTicks = 210)
    public void groupGuard0(GameTestHelper test) {
        fight(test, false, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "knight_reply", timeoutTicks = 210)
    public void groupGuard1(GameTestHelper test) {
        fight(test, false, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "knight_reply", timeoutTicks = 210)
    public void groupGuard2(GameTestHelper test) {
        fight(test, false, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "knight_reply", timeoutTicks = 210)
    public void groupGuard3(GameTestHelper test) {
        fight(test, false, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "knight_reply", timeoutTicks = 210)
    public void groupGuard4(GameTestHelper test) {
        fight(test, false, 4);
    }
}
