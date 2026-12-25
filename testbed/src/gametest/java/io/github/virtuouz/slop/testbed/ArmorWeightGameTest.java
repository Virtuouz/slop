package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Weights;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Light, medium and heavy armor of Slop Armor in the fights of Slop Combat. */
public final class ArmorWeightGameTest implements FabricGameTest {
    private static final List<Item> NOTHING = List.of(Items.AIR, Items.AIR, Items.AIR, Items.AIR);

    private static void near(GameTestHelper helper, double found, double wanted, String what) {
        helper.assertTrue(
                Math.abs(found - wanted) < 0.01, what + ": " + found + " instead of " + wanted);
    }

    /**
     * What a player in this armor has and pays.
     *
     * @param back stamina that has come back 20 ticks after the roll
     * @param leak what a sword's block lets through of a hit of 10, before armor
     */
    private record Expected(
            double armor,
            double knockback,
            double roll,
            double back,
            double leak,
            double block,
            double shield) {}

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void light(GameTestHelper helper) {
        check(helper, Wearer.LIGHT, new Expected(6.3, 0, 20, 6, 4, 11, 7.5));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void netheriteIsAsItAlwaysWas(GameTestHelper helper) {
        check(helper, Wearer.MEDIUM, new Expected(20, 0.4, 25, 0, 4, 11, 7.5));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void heavy(GameTestHelper helper) {
        check(helper, Wearer.HEAVY, new Expected(15, 0.3, 32.5, 0, 3, 9.6, 6));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void aMixedSetIsMedium(GameTestHelper helper) {
        check(
                helper,
                List.of(
                        Items.LEATHER_HELMET,
                        Items.IRON_CHESTPLATE,
                        Items.IRON_LEGGINGS,
                        Items.LEATHER_BOOTS),
                new Expected(1 + 6 + 5 + 1, 0, 25, 0, 4, 11, 7.5));
    }

    private static void check(GameTestHelper helper, List<Item> worn, Expected expected) {
        Wearer wearer = Wearer.join(helper, worn);
        ServerPlayer player = wearer.player();
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, Wearer.SPOT.add(0, 0, 2));
        husk.setNoAi(true);
        helper.runAfterDelay(
                Wearer.SAFE,
                () -> {
                    near(
                            helper,
                            player.getAttributeValue(Attributes.ARMOR),
                            expected.armor(),
                            "Armor");
                    near(
                            helper,
                            player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),
                            expected.knockback(),
                            "Knockback resistance");
                    player.setDeltaMovement(Vec3.ZERO);
                    player.knockback(1, 0, 1);
                    near(helper, -player.getDeltaMovement().z, 1 - expected.knockback(), "Pushed");
                    player.setDeltaMovement(Vec3.ZERO);
                    helper.assertTrue(Rolls.roll(player, 1, 0, 1), "Roll refused");
                    near(helper, Stamina.get(player), 100 - expected.roll(), "After a roll");
                });
        helper.runAfterDelay(
                Wearer.SAFE + 20,
                () ->
                        near(
                                helper,
                                Stamina.get(player),
                                100 - expected.roll() + expected.back(),
                                "A second later"));
        helper.runAfterDelay(
                Wearer.SAFE + 140,
                () -> {
                    near(helper, Stamina.get(player), 100, "Full");
                    helper.assertTrue(Blocks.raise(player, 1), "Block refused");
                });
        helper.runAfterDelay(
                Wearer.SAFE + 150,
                () -> {
                    near(
                            helper,
                            hit(player, husk),
                            afterArmor(player, husk, expected.leak()),
                            "Through a block");
                    near(helper, Stamina.get(player), 100 - expected.block(), "After a block");
                    Blocks.lower(player);
                });
        helper.runAfterDelay(
                Wearer.SAFE + 200,
                () -> {
                    player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                    player.startUsingItem(InteractionHand.OFF_HAND);
                });
        helper.runAfterDelay(
                Wearer.SAFE + 215,
                () -> {
                    near(helper, hit(player, husk), 0, "Through a shield");
                    near(helper, Stamina.get(player), 100 - expected.shield(), "After a shield");
                    wearer.leave();
                    helper.succeed();
                });
    }

    /** Takes a hit of 10 and returns the health it took. */
    private static double hit(ServerPlayer player, Mob husk) {
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().mobAttack(husk), 10);
        return player.getMaxHealth() - player.getHealth();
    }

    private static double afterArmor(ServerPlayer player, Mob husk, double damage) {
        return CombatRules.getDamageAfterAbsorb(
                player,
                (float) damage,
                player.damageSources().mobAttack(husk),
                player.getArmorValue(),
                (float) player.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatIsNotListedChangesNothingAtAll(GameTestHelper helper) {
        List<List<Item>> sets =
                List.of(
                        NOTHING,
                        Wearer.MEDIUM,
                        List.of(
                                Items.DIAMOND_HELMET,
                                Items.DIAMOND_CHESTPLATE,
                                Items.DIAMOND_LEGGINGS,
                                Items.DIAMOND_BOOTS),
                        List.of(
                                Items.TURTLE_HELMET,
                                Items.ELYTRA,
                                Items.GOLDEN_LEGGINGS,
                                Items.GOLDEN_BOOTS));
        List<Wearer> wearers = sets.stream().map(set -> Wearer.join(helper, set)).toList();
        helper.runAfterDelay(
                3,
                () -> {
                    for (Wearer wearer : wearers) {
                        ServerPlayer player = wearer.player();
                        helper.assertTrue(
                                ArmorWeight.of(player) == ArmorWeight.NONE, "It weighs something");
                        for (var attribute :
                                List.of(Attributes.ARMOR, Attributes.KNOCKBACK_RESISTANCE)) {
                            helper.assertTrue(
                                    player.getAttribute(attribute).getModifier(Weights.ID) == null,
                                    "A modifier on " + attribute);
                        }
                        wearer.leave();
                    }
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void changingArmorNeitherGivesNorTakesStamina(GameTestHelper helper) {
        Wearer toHeavy = Wearer.join(helper, Wearer.LIGHT);
        Wearer toLight = Wearer.join(helper, Wearer.HEAVY);
        Wearer often = Wearer.join(helper, Wearer.MEDIUM);
        helper.runAfterDelay(
                2,
                () -> {
                    for (Wearer wearer : List.of(toHeavy, toLight, often)) {
                        helper.assertTrue(Rolls.roll(wearer.player(), 1, 0, 1), "Roll refused");
                    }
                });
        for (int tick = 1; tick <= 60; tick++) {
            int since = tick;
            helper.runAfterDelay(
                    2 + tick,
                    () -> {
                        if (since == 5) {
                            swap(helper, toHeavy, Wearer.HEAVY);
                        }
                        // Light armor's shorter wait would be over by now.
                        if (since == 16) {
                            swap(helper, toLight, Wearer.LIGHT);
                        }
                        swap(helper, often, since % 2 == 0 ? Wearer.HEAVY : Wearer.LIGHT);
                        stamina(helper, toHeavy, Math.min(100, 80 + Math.max(0, since - 14)));
                        stamina(helper, toLight, Math.min(100, 67.5 + Math.max(0, since - 20)));
                        stamina(helper, often, Math.min(100, 75 + Math.max(0, since - 20)));
                    });
        }
        helper.runAfterDelay(
                2 + 62,
                () -> {
                    // What is paid next goes by what is worn then.
                    helper.assertTrue(Rolls.roll(toHeavy.player(), 2, 0, 1), "Roll refused");
                    helper.assertTrue(Rolls.roll(toLight.player(), 2, 0, 1), "Roll refused");
                    stamina(helper, toHeavy, 100 - 32.5);
                    stamina(helper, toLight, 100 - 20);
                    near(
                            helper,
                            toHeavy.player().getAttributeValue(Attributes.ARMOR),
                            15,
                            "Armor after the change");
                    toHeavy.leave();
                    toLight.leave();
                    often.leave();
                    helper.succeed();
                });
    }

    private static void swap(GameTestHelper helper, Wearer wearer, List<Item> armor) {
        double before = Stamina.get(wearer.player());
        wearer.wear(armor);
        stamina(helper, wearer, before);
    }

    private static void stamina(GameTestHelper helper, Wearer wearer, double wanted) {
        near(helper, Stamina.get(wearer.player()), wanted, "Stamina");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theTooltipSaysIt(GameTestHelper helper) {
        says(helper, Items.LEATHER_BOOTS, "weight.slop_armor.light");
        says(helper, Items.NETHERITE_BOOTS, "weight.slop_armor.medium");
        says(helper, Items.IRON_BOOTS, "weight.slop_armor.heavy");
        for (Item item : List.of(Items.ELYTRA, Items.IRON_SWORD, Items.STICK)) {
            helper.assertTrue(lines(helper, item).isEmpty(), "Lines on " + item);
        }
        String light = lines(helper, Items.LEATHER_BOOTS).toString();
        for (String part : List.of("roll_cost.less", "stamina_delay.less", "armor.less")) {
            helper.assertTrue(light.contains(part), "No " + part + " in " + light);
        }
        helper.assertFalse(light.contains("block"), "It speaks of blocks: " + light);
        helper.succeed();
    }

    private static void says(GameTestHelper helper, Item item, String key) {
        String all = lines(helper, item).toString();
        helper.assertTrue(all.contains(key), "No " + key + " in " + all);
    }

    private static List<Component> lines(GameTestHelper helper, Item item) {
        return ArmorTooltip.lines(
                new ItemStack(item), helper.getLevel().registryAccess(), Optional.empty());
    }
}
