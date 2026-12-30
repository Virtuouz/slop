package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.impl.gear.AnvilRerolls;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.TwoHanded;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.WeaponRoller;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A two-handed weapon in one hand, by an effect or a gem, with Slop Combat installed. */
public final class TwoHandedPairGameTest implements FabricGameTest {
    private static final String LIGHT = "featherweight";
    private static final String GRIP = "giants_grip";

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", name);
    }

    private static ItemStack weapon(
            GameTestHelper helper, Item item, List<String> effects, List<String> gems) {
        ItemStack stack = new ItemStack(item);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.5,
                                Optional.of(id("epic")),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                effects.stream()
                                        .map(name -> new RolledEffect(id(name), 0.15))
                                        .toList(),
                                gems.stream().map(TwoHandedPairGameTest::id).toList(),
                                Optional.empty(),
                                1)));
        Weapons.refresh(stack, helper.getLevel().registryAccess());
        return stack;
    }

    private static ServerPlayer player(GameTestHelper helper, ItemStack main, ItemStack off) {
        ServerPlayer player = SwingEffectGameTest.player(helper, main);
        player.setItemSlot(EquipmentSlot.OFFHAND, off);
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static boolean paired(ServerPlayer player) {
        return DualWielding.of(player).isPresent();
    }

    private static void set(GameTestHelper helper, ItemStack weapon, String gem, int slot) {
        Rework.setGem(helper.getLevel().registryAccess(), weapon, GemItem.of(id(gem)), slot)
                .ifPresent(why -> helper.fail(why.getString()));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theEffectOrTheGemEachLetsAHammerPair(GameTestHelper helper) {
        ItemStack sword = weapon(helper, WeaponItems.SWORD, List.of(), List.of());
        ServerPlayer player =
                player(helper, weapon(helper, WeaponItems.HAMMER, List.of(), List.of()), sword);
        helper.assertTrue(!paired(player), "A plain hammer pairs");
        helper.assertTrue(TwoHanded.blocksOffHand(player), "A plain hammer leaves the hand free");
        for (ItemStack hammer :
                List.of(
                        weapon(helper, WeaponItems.HAMMER, List.of(LIGHT), List.of()),
                        weapon(helper, WeaponItems.HAMMER, List.of(), List.of(GRIP)),
                        // A pack's own effect and gem.
                        weapon(helper, WeaponItems.HAMMER, List.of("testbed_light"), List.of()),
                        weapon(helper, WeaponItems.HAMMER, List.of(), List.of("testbed_grip")))) {
            player.setItemSlot(EquipmentSlot.MAINHAND, hammer);
            helper.assertTrue(paired(player), "No pair: " + Weapons.data(hammer));
            helper.assertTrue(!TwoHanded.blocksOffHand(player), "Off hand blocked");
            player.setItemSlot(EquipmentSlot.MAINHAND, sword.copy());
            player.setItemSlot(EquipmentSlot.OFFHAND, hammer);
            helper.assertTrue(paired(player), "No pair from the off hand: " + Weapons.data(hammer));
            player.setItemSlot(EquipmentSlot.OFFHAND, sword);
        }
        // The same gem works once for a player, but it lets each of two hammers into a hand.
        ItemStack one = weapon(helper, WeaponItems.HAMMER, List.of(), List.of(GRIP));
        player.setItemSlot(EquipmentSlot.MAINHAND, one);
        player.setItemSlot(EquipmentSlot.OFFHAND, one.copy());
        helper.assertTrue(paired(player), "Two hammers with the gem don't pair");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theEffectCostsDamageAndTheGemDoesNot(GameTestHelper helper) {
        double plain = damage(weapon(helper, WeaponItems.HAMMER, List.of(), List.of()));
        double light = damage(weapon(helper, WeaponItems.HAMMER, List.of(LIGHT), List.of()));
        double grip = damage(weapon(helper, WeaponItems.HAMMER, List.of(), List.of(GRIP)));
        helper.assertTrue(light < plain - 0.1, "Featherweight is free: " + light + " " + plain);
        helper.assertTrue(grip == plain, "The gem costs damage: " + grip + " " + plain);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachGreatswordMustQualifyForThePair(GameTestHelper helper) {
        Item item = WeaponItems.ULTRA_GREATSWORD;
        ItemStack effect = weapon(helper, item, List.of(LIGHT), List.of());
        ItemStack gem = weapon(helper, item, List.of(), List.of(GRIP));
        ItemStack plain = weapon(helper, item, List.of(), List.of());
        ServerPlayer player = player(helper, effect, effect.copy());
        helper.assertTrue(paired(player), "Two Featherweights refused");
        player.setItemSlot(EquipmentSlot.MAINHAND, plain);
        helper.assertTrue(!paired(player), "Plain main hand paired");
        player.setItemSlot(EquipmentSlot.MAINHAND, gem.copy());
        player.setItemSlot(EquipmentSlot.OFFHAND, gem);
        helper.assertTrue(paired(player), "Two Giant's Grips refused");
        set(helper, gem, "blood_debt", 0);
        helper.assertTrue(!paired(player), "Removed gem still counts");
        set(helper, gem, GRIP, 0);
        helper.assertTrue(paired(player), "Replaced gem ignored");
        gem.setDamageValue(gem.getMaxDamage());
        player.getAttribute(DualWielding.grip()).setBaseValue(10);
        helper.assertTrue(!paired(player), "Grip revived a broken offhand");
        done(helper, player);
    }

    private static double damage(ItemStack stack) {
        double[] sum = {0};
        stack.forEachModifier(
                EquipmentSlot.MAINHAND,
                (attribute, modifier) -> {
                    if (attribute.equals(Attributes.ATTACK_DAMAGE)) {
                        sum[0] += modifier.amount();
                    }
                });
        return sum[0];
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void takingTheGemOutEndsItWhileHeld(GameTestHelper helper) {
        ItemStack hammer = weapon(helper, WeaponItems.HAMMER, List.of(LIGHT), List.of(GRIP));
        ServerPlayer player = player(helper, hammer, new ItemStack(Items.IRON_SWORD));
        helper.assertTrue(paired(player), "Both together");
        set(helper, hammer, "blood_debt", 0);
        helper.assertTrue(paired(player), "The effect alone");

        ItemStack other = weapon(helper, WeaponItems.HAMMER, List.of(), List.of(GRIP));
        player.setItemSlot(EquipmentSlot.MAINHAND, other);
        helper.assertTrue(paired(player), "The gem alone");
        set(helper, other, "blood_debt", 0);
        helper.assertTrue(!paired(player), "The gem is gone");
        set(helper, other, GRIP, 0);
        helper.assertTrue(paired(player), "The gem is back");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aReRollEndsAndGivesItWhileHeld(GameTestHelper helper) {
        ItemStack hammer = weapon(helper, WeaponItems.HAMMER, List.of(LIGHT), List.of());
        // A mace swung as a hammer stands for another mod's two-handed weapon.
        ItemStack mace = new ItemStack(Items.MACE);
        ServerPlayer player = player(helper, hammer, new ItemStack(Items.IRON_SWORD));
        for (ItemStack weapon : List.of(hammer, mace)) {
            player.setItemSlot(EquipmentSlot.MAINHAND, weapon);
            Set<Boolean> seen = new HashSet<>();
            for (int i = 0; i < 400 && seen.size() < 2; i++) {
                weapon.set(WeaponComponent.PREVIEW, Unit.INSTANCE);
                AnvilRerolls.reveal(player, weapon);
                boolean light =
                        Weapons.data(weapon).effects().stream()
                                .anyMatch(effect ->
                                        effect.id().getPath().endsWith("light")
                                                || effect.id().getPath().equals(LIGHT));
                helper.assertTrue(paired(player) == light, "Wrong: " + Weapons.data(weapon));
                seen.add(light);
            }
            helper.assertTrue(seen.size() == 2, "The re-rolls only gave " + seen);
        }
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTwoHandedWeaponsRollIt(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var random = net.minecraft.util.RandomSource.create(361);
        for (String type : new String[] {"hammer", "sword", "dagger", "ultra_greatsword"}) {
            boolean rolled = false;
            for (int i = 0; i < 600; i++) {
                ItemStack stack =
                        WeaponRoller.roll(
                                        new LootRequest(
                                                new ScoreRange(0, 265),
                                                Optional.of(id(type)),
                                                Optional.empty(),
                                                Optional.empty()),
                                        registries,
                                        random)
                                .orElseThrow();
                rolled |=
                        Weapons.data(stack).effects().stream()
                                .anyMatch(effect -> effect.id().equals(id(LIGHT)));
            }
            helper.assertTrue(
                    rolled == (type.equals("hammer") || type.equals("ultra_greatsword")),
                    type + ": " + rolled);
        }
        helper.succeed();
    }
}
