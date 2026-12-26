package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.rolled;

import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

/** What the tooltip says. A server has no language, so lines are told by their keys. */
public final class ArmorTooltipGameTest implements FabricGameTest {
    private static List<Component> lines(GameTestHelper helper, ItemStack stack) {
        return ArmorTooltip.lines(stack, helper.getLevel().registryAccess(), Optional.empty());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void plainArmorSaysNothing(GameTestHelper helper) {
        ItemStack plain = new ItemStack(Items.NETHERITE_HELMET);
        helper.assertTrue(lines(helper, plain).isEmpty(), "Lines on plain armor");
        helper.assertTrue(
                ArmorTooltip.lines(
                                        plain,
                                        helper.getLevel().registryAccess(),
                                        Optional.of(GearSource.CRAFTED))
                                .size()
                        == 1,
                "Nothing about a roll to come");
        helper.assertTrue(
                ArmorTooltip.lines(
                                new ItemStack(Items.ELYTRA),
                                helper.getLevel().registryAccess(),
                                Optional.of(GearSource.CRAFTED))
                        .isEmpty(),
                "An elytra may roll");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTotalsShowEvenOnOlderArmor(GameTestHelper helper) {
        ItemStack five =
                rolled(
                        Items.NETHERITE_HELMET,
                        "{tier:5,rarity:'slop_armor:epic',"
                                + "effects:[{id:'slop_armor:fresh_blood',share:0.03d}]}");
        List<Component> lines = lines(helper, five);
        String all = lines.toString();
        for (String key : List.of("rarity.slop_armor.epic", "effect.slop_armor.fresh_blood")) {
            helper.assertTrue(all.contains(key), "No " + key + " in " + all);
        }
        for (String key : List.of("tier", "score", "worth", "slop_armor.cost")) {
            helper.assertFalse(all.contains(key), key + " in " + all);
        }
        helper.assertTrue(
                ArmorTooltip.frames(five).getFirst().getPath().equals("rarity/epic"), "The frame");
        helper.assertFalse(
                lines(helper, rolled(Items.NETHERITE_HELMET, "{rarity:'slop_armor:common'}"))
                        .toString()
                        .contains("worth"),
                "Netherite itself claims to be worth more");
        ItemStack fresh =
                rolled(
                        Items.NETHERITE_HELMET,
                        "{base:{score:3.15d,factor:1.05d},rarity:'slop_armor:epic',"
                                + "effects:[{id:'slop_armor:fresh_blood',share:0.03d}]}");
        helper.assertTrue(lines(helper, fresh).equals(lines), "A hint about the base");
        for (TooltipFlag flag : List.of(TooltipFlag.NORMAL, TooltipFlag.ADVANCED)) {
            Item.TooltipContext context = Item.TooltipContext.of(helper.getLevel());
            List<Component> older = five.getTooltipLines(context, null, flag);
            total(helper, older, Attributes.ARMOR, "3.85");
            total(helper, older, Attributes.ARMOR_TOUGHNESS, "3");
            List<Component> now = fresh.getTooltipLines(context, null, flag);
            total(helper, now, Attributes.ARMOR, "3.35");
            total(helper, now, Attributes.ARMOR_TOUGHNESS, "3.15");
            total(helper, now, Attributes.KNOCKBACK_RESISTANCE, "1");
        }
        helper.succeed();
    }

    private static void total(
            GameTestHelper helper,
            List<Component> lines,
            Holder<Attribute> attribute,
            String value) {
        List<String> amounts =
                lines.stream()
                        .map(Component::getContents)
                        .filter(TranslatableContents.class::isInstance)
                        .map(TranslatableContents.class::cast)
                        .filter(line -> line.getKey().startsWith("attribute.modifier."))
                        .filter(line ->
                                line.getArgs()[1].equals(
                                        Component.translatable(
                                                attribute.value().getDescriptionId())))
                        .map(line -> line.getKey() + " " + line.getArgs()[0])
                        .toList();
        helper.assertTrue(
                amounts.equals(List.of("attribute.modifier.plus.0 " + value)),
                attribute + ": " + amounts);
    }
}
