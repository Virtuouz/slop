package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.weapons.impl.LesserSpells;
import io.github.virtuouz.slop.weapons.impl.Trades;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponGear;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.data.Trade;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;

/**
 * What materials give and take, without Slop Combat: bone gives armor and a firm stand. The tests
 * of the testbed have the blocks.
 */
public final class TradeGameTest implements FabricGameTest {
    private static final ResourceLocation WARM = ResourceLocation.parse("slop_weapons_test:copper");
    private static final ResourceLocation WARM_TRAIT =
            ResourceLocation.parse("slop_weapons_test:warm");

    @GameTest(template = EMPTY_STRUCTURE)
    @SuppressWarnings("removal")
    public void boneHitsSofterAndProtectsOnlyInTheMainHand(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().selected = 0;
            player.getInventory().setItem(0, sword(helper, "bone", "bone"));
            player.getInventory().setItem(1, sword(helper, "iron", "iron"));
            player.getInventory().setItem(2, sword(helper, "iron", "bone"));
            player.getInventory().setItem(3, new ItemStack(Items.NETHERITE_SWORD));

            has(helper, player, 7.2, 4, 0.1, "Bone");
            // However fast one switches, it never adds up nor stays.
            for (int i = 0; i < 6; i++) {
                player.getInventory().selected = i % 2 == 0 ? 1 : 0;
                has(
                        helper,
                        player,
                        i % 2 == 0 ? 8 : 7.2,
                        i % 2 == 0 ? 0 : 4,
                        i % 2 == 0 ? 0 : 0.1,
                        "Switch " + i);
            }
            player.getInventory().selected = 2;
            has(helper, player, 8 * 2.9 / 3, 4.0 / 3, 0.1 / 3, "Iron on bone");

            player.setItemSlot(EquipmentSlot.OFFHAND, sword(helper, "bone", "bone"));
            player.getInventory().selected = 0;
            has(helper, player, 7.2, 4, 0.1, "Bone in both hands");
            player.getInventory().selected = 1;
            has(helper, player, 8, 0, 0, "Bone in the off hand");
            player.getInventory().selected = 3;
            has(helper, player, 8, 0, 0, "Vanilla's sword");

            ItemStack broken = sword(helper, "bone", "bone");
            broken.setDamageValue(broken.getMaxDamage());
            Weapons.refresh(broken, player.registryAccess());
            player.getInventory().setItem(4, broken);
            player.getInventory().selected = 4;
            has(helper, player, 1, 0, 0, "Broken");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void has(
            GameTestHelper helper,
            ServerPlayer player,
            double damage,
            double armor,
            double knockback,
            String what) {
        // Only then does vanilla see what is in the hand.
        player.doTick();
        near(helper, damage, player.getAttributeValue(Attributes.ATTACK_DAMAGE), what + ": damage");
        near(helper, armor, player.getAttributeValue(Attributes.ARMOR), what + ": armor");
        near(
                helper,
                knockback,
                player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),
                what + ": knockback resistance");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bladeAndHandleBringTheirMetalsTrait(GameTestHelper helper) {
        ItemStack stack = sword(helper, "iron", "iron");
        metals(helper, Map.of(), stack, "Iron");
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data(WARM, id("iron"))));
        metals(helper, Map.of(WARM_TRAIT, 2.0 / 3), stack, "Blade");
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data(id("iron"), WARM)));
        metals(helper, Map.of(WARM_TRAIT, 1.0 / 3), stack, "Handle");
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data(WARM, WARM)));
        metals(helper, Map.of(WARM_TRAIT, 1.0), stack, "Both");
        Weapons.refresh(stack, helper.getLevel().registryAccess());
        stack.setDamageValue(stack.getMaxDamage());
        metals(helper, Map.of(), stack, "Broken");
        helper.succeed();
    }

    private static void metals(
            GameTestHelper helper,
            Map<ResourceLocation, Double> want,
            ItemStack stack,
            String what) {
        Map<ResourceLocation, Double> got =
                new WeaponGear().metals(stack, helper.getLevel().registryAccess());
        helper.assertTrue(got.keySet().equals(want.keySet()), what + " is of " + got);
        want.forEach((metal, share) -> near(helper, share, got.get(metal), what));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void arcanePaysForAnEmptySlotToo(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        WeaponData lapis = data("lapis", "lapis");
        Trade later = Trades.of(registries, lapis, true, true);
        near(helper, 0.88, later.damage(), "Damage with spells");
        helper.assertTrue(later.spellChance() > 0, "No spells for it");
        helper.assertTrue(
                Trades.of(registries, data("lapis", "iron"), true, true).spellChance()
                        < later.spellChance(),
                "A lapis blade alone finds as many");

        helper.assertTrue(LesserSpells.exist(), "Missing spells");
        near(helper, 0.5, LesserSpells.chance(registries, lapis), "Chance");
        near(
                helper,
                1.0 / 6,
                LesserSpells.chance(registries, data("iron", "lapis")),
                "Arcane handle");
        near(helper, 0, LesserSpells.chance(registries, data("iron", "iron")), "Metal");
        ItemStack sword = sword(helper, "lapis", "lapis");
        ItemStack iron = sword(helper, "iron", "iron");
        helper.assertTrue(
                !sword.get(DataComponents.ATTRIBUTE_MODIFIERS)
                                .equals(iron.get(DataComponents.ATTRIBUTE_MODIFIERS))
                        && sword.getMaxDamage() == 804,
                "Missing price for lapis: " + sword.getComponents());
        String lines = lines(helper, sword);
        helper.assertTrue(lines.contains("tooltip.slop_weapons.spell.empty"), lines);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theTooltipAndTheBenchSayBothSides(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack bone = sword(helper, "bone", "bone");
        String lines = lines(helper, bone);
        helper.assertTrue(
                lines.contains("tooltip.slop_weapons.base.reach")
                        && lines.contains("attribute.name.generic.armor"),
                lines);
        // There is nothing to block with.
        helper.assertFalse(lines.contains("base.block"), lines);

        BenchView view =
                new BenchView(
                        registries,
                        bone,
                        new ItemStack(Items.IRON_INGOT, 4),
                        ItemStack.EMPTY,
                        false);
        var tab = BenchTabs.all().get(Workbench.HANDLE_TAB);
        List<String> expected =
                List.of(
                        "Iron instead of Bone:",
                        "Damage 7.47, was 7.2",
                        "Durability 1000, was 900",
                        "Armor 2.67, was 4",
                        "Knockback resistance 0.67, was 1");
        String row =
                tab.rows(view).stream()
                        .filter(found -> found.fitted())
                        .findFirst()
                        .orElseThrow()
                        .about()
                        .getString();
        helper.assertTrue(row.endsWith(String.join("\n", expected)), "The row says: " + row);
        BenchOffer offer = tab.offer(view, "slop_weapons:short_grip");
        helper.assertTrue(
                offer instanceof BenchOffer.Change change
                        && change.says().getString().startsWith("The old handle breaks.\nTakes 4")
                        && change.says().getString().endsWith(String.join("\n", expected)),
                "The button says: " + offer);
        helper.assertFalse(row.contains("%") || offer.toString().contains("%%"), "A percentage");
        helper.succeed();
    }

    /** A weapon whose material became weaker is worn, but not broken by it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void weakerDataDoesNotBreakAWeapon(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack bone = sword(helper, "bone", "bone");
        bone.set(DataComponents.MAX_DAMAGE, 2000);
        bone.setDamageValue(1500);
        Weapons.refresh(bone, registries);
        helper.assertTrue(
                bone.getMaxDamage() == 900
                        && bone.getDamageValue() == 899
                        && !Weapons.isBroken(bone),
                "" + bone.getDamageValue());
        ItemStack broken = sword(helper, "bone", "bone");
        broken.set(DataComponents.MAX_DAMAGE, 2000);
        broken.setDamageValue(2000);
        Weapons.refresh(broken, registries);
        helper.assertTrue(Weapons.isBroken(broken), "Repaired by nothing");
        helper.succeed();
    }

    private static String lines(GameTestHelper helper, ItemStack stack) {
        return stack.getTooltipLines(
                        Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
                .toString();
    }

    private static ItemStack sword(GameTestHelper helper, String blade, String handle) {
        ItemStack stack = new ItemStack(WeaponItems.SWORD);
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data(blade, handle)));
        Weapons.refresh(stack, helper.getLevel().registryAccess());
        return stack;
    }

    private static WeaponData data(String blade, String handle) {
        return data(id(blade), id(handle));
    }

    private static WeaponData data(ResourceLocation blade, ResourceLocation handle) {
        return new WeaponData(
                0.5,
                Optional.empty(),
                Optional.of(blade),
                Optional.of(handle),
                Optional.of(id("straight_blade")),
                Optional.of(id("short_grip")),
                List.of(),
                List.of(),
                Optional.empty(),
                1);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static void near(GameTestHelper helper, double want, double got, String what) {
        helper.assertTrue(
                Math.abs(want - got) < 1e-4, what + ": expected " + want + ", got " + got);
    }
}
