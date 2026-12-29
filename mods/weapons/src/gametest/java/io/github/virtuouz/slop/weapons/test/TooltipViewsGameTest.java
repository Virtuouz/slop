package io.github.virtuouz.slop.weapons.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.weapons.impl.OtherTooltip;
import io.github.virtuouz.slop.weapons.impl.TooltipFrames;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

/** The short and the details view of a weapon's tooltip, and the frame it wears. */
public final class TooltipViewsGameTest implements FabricGameTest {
    // Stands in for the mark of a tooltip mod, which a server doesn't have.
    private static final String DETAIL = "slop_weapons_test:detail";

    @GameTest(template = EMPTY_STRUCTURE)
    public void theCoulterNamesItsPartsInTheDetails(GameTestHelper helper) {
        ItemStack stack = new ItemStack(WeaponItems.ULTRA_GREATSWORD);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.72,
                                Optional.of(id("rare")),
                                Optional.of(id("iron")),
                                Optional.of(id("coulter")),
                                Optional.of(id("long_handle")),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                WeaponData.VERSION)));
        Weapons.refresh(stack, helper.getLevel().registryAccess());
        marked(() -> {
            List<Component> lines =
                    stack.getTooltipLines(
                            Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
            String shown = view(lines, false);
            String details = view(lines, true);
            for (String part :
                    List.of(
                            "item.slop_weapons.ultra_greatsword",
                            "rarity.slop_weapons.rare",
                            "tooltip.slop_weapons.two_handed")) {
                helper.assertTrue(shown.contains(part), "Missing " + part + " in " + shown);
            }
            for (String part :
                    List.of(
                            "part.slop_weapons.coulter",
                            "part.slop_weapons.long_handle",
                            "material.slop_weapons.iron")) {
                helper.assertTrue(
                        details.contains(part) && !shown.contains(part), "Missing detail " + part);
            }
        });
        frames(helper, stack, "rarity/rare");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theShortViewNamesThingsAndTheDetailsExplainThem(GameTestHelper helper) {
        ItemStack hammer = new ItemStack(WeaponItems.HAMMER);
        hammer.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.95,
                                Optional.of(id("legendary")),
                                Optional.of(id("bone")),
                                Optional.of(id("grave_slab")),
                                Optional.of(id("long_handle")),
                                List.of(new RolledEffect(id("gravemaker"), 0.15)),
                                List.of(id("blood_debt")),
                                Optional.of(id("gravemaker")),
                                WeaponData.VERSION)));
        Weapons.refresh(hammer, helper.getLevel().registryAccess());

        marked(() -> {
            List<Component> all =
                    hammer.getTooltipLines(
                            Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
            String shown = view(all, false);
            String details = view(all, true);
            for (String part :
                    List.of(
                            "rarity.slop_weapons.legendary",
                            "named.slop_weapons.gravemaker.lore",
                            "effect.slop_weapons.gravemaker",
                            "gem.slop_weapons.blood_debt",
                            "tooltip.slop_weapons.empty_slot",
                            "tooltip.slop_weapons.two_handed",
                            // Damage and speed are vanilla's lines.
                            "attribute.name.generic.attack_damage",
                            "attribute.name.generic.attack_speed")) {
                helper.assertTrue(shown.contains(part), part + " is hidden: " + shown);
            }
            for (String part :
                    List.of(
                            "part.slop_weapons.grave_slab",
                            "part.slop_weapons.long_handle",
                            "material.slop_weapons.bone",
                            "trigger.slop_weapons.every_n_hits.same_enemy")) {
                helper.assertTrue(
                        details.contains(part) && !shown.contains(part),
                        part + " is no detail: " + shown + " / " + details);
            }
        });
        frames(helper, hammer, "named/gravemaker", "rarity/legendary");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherWeaponsRollHasTheSameViews(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        frames(helper, sword);
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                sword,
                tag -> {
                    try {
                        tag.put(
                                "slop_weapons:roll",
                                TagParser.parseTag(
                                        "{rarity:'slop_weapons:rare',"
                                                + "effects:[{id:'slop_weapons:vitality',share:0.1d}],"
                                                + "gems:['slop_weapons:blood_debt']}"));
                    } catch (CommandSyntaxException e) {
                        throw new IllegalStateException(e);
                    }
                });

        marked(() -> {
            List<Component> added =
                    OtherTooltip.lines(sword, helper.getLevel().registryAccess(), Optional.empty());
            String shown = view(added, false);
            String details = view(added, true);
            for (String part :
                    List.of(
                            "rarity.slop_weapons.rare",
                            "effect.slop_weapons.vitality",
                            "gem.slop_weapons.blood_debt")) {
                helper.assertTrue(shown.contains(part), part + " is hidden: " + shown);
            }
            helper.assertTrue(
                    details.contains("tooltip.slop_weapons.boost")
                            && !shown.contains("tooltip.slop_weapons.boost"),
                    "The effect's numbers are no detail: " + shown + " / " + details);
        });
        frames(helper, sword, "rarity/rare");
        helper.succeed();
    }

    private static void marked(Runnable test) {
        TooltipLines.markWith(line -> line.copy().withStyle(style -> style.withInsertion(DETAIL)));
        try {
            test.run();
        } finally {
            TooltipLines.markWith(UnaryOperator.identity());
        }
    }

    /** The lines of the short view, or those only the details view adds. */
    private static String view(List<Component> lines, boolean details) {
        List<Component> kept = new ArrayList<>(lines);
        kept.removeIf(line -> DETAIL.equals(line.getStyle().getInsertion()) != details);
        return kept.toString();
    }

    private static void frames(GameTestHelper helper, ItemStack stack, String... expected) {
        List<ResourceLocation> frames = TooltipFrames.of(stack);
        List<ResourceLocation> wanted =
                List.of(expected).stream().map(TooltipViewsGameTest::id).toList();
        helper.assertTrue(frames.equals(wanted), "Wears " + frames + " instead of " + wanted);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }
}
