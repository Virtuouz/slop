package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.near;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorBase;
import io.github.virtuouz.slop.armor.impl.ArmorGear;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.armor.impl.ArmorRoller;
import io.github.virtuouz.slop.armor.impl.FoundBase;
import io.github.virtuouz.slop.armor.impl.shell.Fit;
import io.github.virtuouz.slop.armor.impl.shell.Refit;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.core.api.gear.GearDraw;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.MaterialFamily;
import io.github.virtuouz.slop.core.api.gear.score.GearScore;
import io.github.virtuouz.slop.core.api.gear.score.Range;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class FoundBaseGameTest implements FabricGameTest {
    private static ArmorBase base(ItemStack stack) {
        return ArmorRoll.read(stack).orElseThrow().base().orElseThrow();
    }

    private static double gives(ItemStack stack, Holder<Attribute> attribute) {
        double[] sum = {0};
        stack.forEachModifier(
                Armor.slot(stack).orElseThrow(),
                (a, m) -> {
                    if (a.equals(attribute)) {
                        sum[0] += m.amount();
                    }
                });
        return sum[0];
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everySourceRollsOnceWithinItsRange(GameTestHelper helper) {
        TestArmor.with(
                1,
                () -> {
                    for (GearSource source : GearSource.values()) {
                        Range expected =
                                switch (source) {
                                    case CRAFTED -> Range.ONE;
                                    case CHEST, MOB, FISHING, TRADE -> new Range(0.98, 1.04);
                                    case STRONG_MOB -> new Range(1.02, 1.06);
                                    case BOSS -> new Range(1.05, 1.10);
                                };
                        Range found = FoundBase.of(helper.getLevel().registryAccess(), source);
                        helper.assertTrue(found.equals(expected), source + ": " + found);
                        draws(helper, source, found);
                    }
                });
        helper.succeed();
    }

    private static void draws(GameTestHelper helper, GearSource source, Range range) {
        RandomSource random = RandomSource.create(332);
        GearDraw draw = new ArmorGear().draw().orElseThrow();
        var registries = helper.getLevel().registryAccess();
        double low = 2;
        double high = 0;
        for (int i = 0; i < 300; i++) {
            ItemStack piece =
                    new ItemStack(i % 2 == 0 ? Items.DIAMOND_CHESTPLATE : TestArmor.shell);
            int usual = piece.getMaxDamage();
            piece.setDamageValue(usual - 1);
            draw.draw(piece, source, registries, random);
            ArmorRoll roll = ArmorRoll.read(piece).orElseThrow();
            double factor = base(piece).factor();
            low = Math.min(low, factor);
            high = Math.max(high, factor);
            helper.assertTrue(
                    factor >= range.min() && factor <= range.max(), source + ": " + factor);
            helper.assertTrue(piece.getMaxDamage() == Math.round(usual * factor), "Durability");
            helper.assertTrue(piece.getDamageValue() < piece.getMaxDamage(), "Worn out");
            near(
                    helper,
                    gives(piece, Attributes.ARMOR_TOUGHNESS),
                    (i % 2 == 0 ? 2 : 3) * factor,
                    "Toughness");
            if (i % 2 == 0) {
                near(helper, base(piece).score(), 2 * factor, "Diamond");
                if (roll.effects().isEmpty()) {
                    near(
                            helper,
                            gives(piece, Attributes.ARMOR),
                            8 + (factor - 1) * 20 / 3,
                            "Armor");
                }
            }
            draw.draw(piece, GearSource.BOSS, registries, random);
            helper.assertTrue(ArmorRoll.read(piece).orElseThrow().equals(roll), "Drawn twice");
        }
        double edge = (range.max() - range.min()) * 0.05;
        helper.assertTrue(
                low <= range.min() + edge && high >= range.max() - edge,
                source + ": " + low + " to " + high);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wholePiecesFitTheScoreWithoutLeavingTheirSource(GameTestHelper helper) {
        RandomSource random = RandomSource.create(332);
        for (GearSource source : GearSource.values()) {
            Range range = FoundBase.of(helper.getLevel().registryAccess(), source);
            int shells = 0;
            for (int i = 0; i < 150; i++) {
                ItemStack piece = find(helper, random, source, Optional.empty());
                double factor = base(piece).factor();
                helper.assertTrue(range.clamp(factor) == factor, source + ": " + factor);
                double score = Armor.score(piece).orElseThrow();
                helper.assertTrue(GearScore.usual(source).contains(score), source + ": " + score);
                if (piece.getItem() instanceof ShellArmor) {
                    shells++;
                    helper.assertTrue(ShellArmor.fit(piece).lining().isPresent(), "No lining");
                }
            }
            helper.assertTrue(shells > 0, "No shells from " + source);
        }
        for (int i = 0; i < 100; i++) {
            for (ScoreRange wanted :
                    List.of(
                            new ScoreRange(145, 210),
                            new ScoreRange(170, 265),
                            new ScoreRange(198, 198))) {
                ItemStack boss = find(helper, random, GearSource.BOSS, Optional.of(wanted));
                double score = Armor.score(boss).orElseThrow();
                helper.assertTrue(wanted.contains(score), "Asked " + wanted + ", got " + score);
            }
            ItemStack ordinary =
                    find(helper, random, GearSource.MOB, Optional.of(new ScoreRange(205, 265)));
            helper.assertTrue(base(ordinary).factor() == 1.04, "Not the closest ordinary find");
        }
        helper.succeed();
    }

    private static ItemStack find(
            GameTestHelper helper,
            RandomSource random,
            GearSource source,
            Optional<ScoreRange> score) {
        LootRequest request =
                new LootRequest(
                        score,
                        Optional.of(SlopArmor.id("armor")),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.of(source));
        return ArmorRoller.create(request, helper.getLevel().registryAccess(), random)
                .orElseThrow();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBetterMaterialKeepsThePercentage(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack helmet =
                Shells.create(
                        registries,
                        Shells.HELMET,
                        new Fit.Parts(SlopArmor.id("plate"), MaterialFamily.METAL),
                        Optional.empty(),
                        1);
        new ArmorRoll(
                        Optional.empty(),
                        Optional.of(SlopArmor.id("common")),
                        List.of(),
                        List.of(),
                        Optional.of(ArmorBase.of(1, 1.06)))
                .write(helmet);
        helmet.setDamageValue(17);
        ItemStack better =
                ((Refit.Change)
                                Refit.shell(
                                        registries,
                                        helmet,
                                        new ItemStack(Items.PRISMARINE_CRYSTALS, 8),
                                        SlopArmor.id("mail")))
                        .item();
        helper.assertTrue(base(better).equals(ArmorBase.of(2.5, 1.06)), "Lost the find");
        near(helper, gives(better, Attributes.ARMOR), 3.5, "Armor");
        near(helper, gives(better, Attributes.ARMOR_TOUGHNESS), 2.65, "Toughness");
        near(helper, better.getMaxDamage(), Math.round(385 * 1.06), "Durability");
        near(helper, better.getDamageValue(), 17, "Wear");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void refittingKeepsTheFindAndWear(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack helmet =
                Shells.create(
                        registries,
                        Shells.HELMET,
                        new Fit.Parts(SlopArmor.id("plate"), MaterialFamily.METAL),
                        Optional.empty(),
                        3);
        new ArmorRoll(
                        Optional.empty(),
                        Optional.of(SlopArmor.id("common")),
                        List.of(),
                        List.of(),
                        Optional.of(ArmorBase.of(3, 1.1)))
                .write(helmet);
        helmet.setDamageValue(17);
        ItemStack coral =
                ((Refit.Change)
                                Refit.shell(
                                        registries,
                                        helmet,
                                        new ItemStack(Items.BRAIN_CORAL, 8),
                                        SlopArmor.id("mail")))
                        .item();
        near(helper, coral.getMaxDamage(), Math.round(204 * 1.1), "Coral");
        ItemStack back =
                ((Refit.Change)
                                Refit.shell(
                                        registries,
                                        coral,
                                        new ItemStack(Items.IRON_INGOT, 8),
                                        SlopArmor.id("plate")))
                        .item();
        helper.assertTrue(ItemStack.matches(helmet, back), "Lost the original");
        near(helper, gives(back, Attributes.ARMOR), 4, "Protection");
        near(helper, gives(back, Attributes.ARMOR_TOUGHNESS), 3.3, "Toughness");
        helper.succeed();
    }
}
