package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.rolled;

import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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
    public void raisedArmorSaysWhatItIsWorth(GameTestHelper helper) {
        ItemStack five =
                rolled(
                        Items.NETHERITE_HELMET,
                        "{tier:5,rarity:'slop_armor:epic',"
                                + "effects:[{id:'slop_armor:fresh_blood',share:0.03d}]}");
        List<Component> lines = lines(helper, five);
        Object[] worth =
                lines.stream()
                        .map(Component::getContents)
                        .filter(c ->
                                c instanceof TranslatableContents t
                                        && t.getKey().equals("tooltip.slop_armor.worth"))
                        .map(c -> ((TranslatableContents) c).getArgs())
                        .findFirst()
                        .orElseThrow();
        // One point is a twenty-fifth of a hit.
        helper.assertTrue(List.of(worth).equals(List.of("1", "1.6", "40")), "" + List.of(worth));
        String all = lines.toString();
        for (String key :
                List.of(
                        "rarity.slop_armor.epic",
                        "effect.slop_armor.fresh_blood",
                        "tooltip.slop_armor.worth.why",
                        "tooltip.slop_armor.cost")) {
            helper.assertTrue(all.contains(key), "No " + key + " in " + all);
        }
        helper.assertFalse(all.contains("tooltip.slop_weapons.tier"), "The tier in " + all);
        helper.assertTrue(
                ArmorTooltip.frames(five).getFirst().getPath().equals("tier/5"), "The frame");
        helper.assertFalse(
                lines(helper, rolled(Items.NETHERITE_HELMET, "{rarity:'slop_armor:common'}"))
                        .toString()
                        .contains("worth"),
                "Netherite itself claims to be worth more");
        helper.succeed();
    }
}
