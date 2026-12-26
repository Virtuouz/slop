package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.WeaponRoller;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** A thousand finds of each source against what a player can craft. The log has the table. */
public final class FindsGameTest implements FabricGameTest {
    private static final int FINDS = 1000;

    private record Asked(String name, GearSource source, Optional<ScoreRange> score) {}

    private static final List<Asked> ASKED =
            List.of(
                    new Asked("chest", GearSource.CHEST, Optional.empty()),
                    new Asked("mob", GearSource.MOB, Optional.empty()),
                    new Asked("Iron mob", GearSource.MOB, Optional.of(new ScoreRange(85, 130))),
                    new Asked("strong mob", GearSource.STRONG_MOB, Optional.empty()),
                    new Asked(
                            "Diamond mob",
                            GearSource.STRONG_MOB,
                            Optional.of(new ScoreRange(115, 165))),
                    new Asked("boss", GearSource.BOSS, Optional.empty()),
                    new Asked(
                            "Netherite boss",
                            GearSource.BOSS,
                            Optional.of(new ScoreRange(145, 210))),
                    new Asked(
                            "Nether Star boss",
                            GearSource.BOSS,
                            Optional.of(new ScoreRange(170, 265))));

    @GameTest(template = EMPTY_STRUCTURE)
    public void findsAreWorthLookingAt(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        ItemStack netherite = crafted(registries, "netherite");
        double best = Weapons.score(netherite, registries).orElseThrow();
        SlopWeapons.LOGGER.info(
                "FINDS source | score of the worst, middle, best | better than the same crafted |"
                        + " harder than the same crafted | better than crafted netherite | materials");
        for (Asked asked : ASKED) {
            RandomSource random = RandomSource.create(330);
            Map<String, Integer> materials = new TreeMap<>();
            double[] scores = new double[FINDS];
            int better = 0;
            int harder = 0;
            int beyond = 0;
            for (int i = 0; i < FINDS; i++) {
                ItemStack find =
                        WeaponRoller.roll(
                                        new LootRequest(
                                                asked.score(),
                                                Optional.empty(),
                                                Optional.empty(),
                                                Optional.empty(),
                                                Optional.of(asked.source())),
                                        registries,
                                        random)
                                .orElseThrow();
                ItemStack same = crafted(registries, find);
                scores[i] = Weapons.score(find, registries).orElseThrow();
                better += scores[i] > Weapons.score(same, registries).orElseThrow() ? 1 : 0;
                harder += perSecond(find) > perSecond(same) ? 1 : 0;
                beyond += scores[i] > best ? 1 : 0;
                materials.merge(
                        Weapons.data(find).material().orElseThrow().getPath(), 1, Integer::sum);
            }
            Arrays.sort(scores);
            SlopWeapons.LOGGER.info(
                    "FINDS {} | {} | {} | {} | {} | {}",
                    asked.name(),
                    String.format(
                            Locale.ROOT,
                            "%.0f, %.0f, %.0f",
                            scores[0],
                            scores[FINDS / 2],
                            scores[FINDS - 1]),
                    better,
                    harder,
                    beyond,
                    materials);
            // Never so bad that nobody looks, and nothing ordinary is sure to be better.
            boolean certain =
                    asked.source() == GearSource.BOSS || asked.source() == GearSource.STRONG_MOB;
            helper.assertTrue(
                    certain ? better == FINDS : better > FINDS / 2 && better < FINDS,
                    asked.name() + ": " + better + " of " + FINDS + " are better than crafted");
            ScoreRange range = asked.score().orElse(null);
            helper.assertTrue(
                    range == null || range.contains(scores[0]) && range.contains(scores[FINDS - 1]),
                    asked.name() + ": " + scores[0] + " to " + scores[FINDS - 1]);
        }
        helper.succeed();
    }

    /** The same parts and materials from a crafting table, without anything rolled. */
    private static ItemStack crafted(HolderLookup.Provider registries, ItemStack find) {
        WeaponData data = Weapons.data(find);
        return made(
                registries,
                find,
                new WeaponData(
                                0,
                                Optional.empty(),
                                data.material(),
                                data.handleMaterial(),
                                data.blade(),
                                data.handle(),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                WeaponData.VERSION)
                        .withBase(Base.CRAFTED));
    }

    private static ItemStack crafted(HolderLookup.Provider registries, String material) {
        return made(
                registries,
                new ItemStack(WeaponItems.SWORD),
                new WeaponData(
                                0,
                                Optional.empty(),
                                Optional.of(
                                        ResourceLocation.fromNamespaceAndPath(
                                                "slop_weapons", material)),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                List.of(),
                                List.of(),
                                Optional.empty(),
                                WeaponData.VERSION)
                        .withBase(Base.CRAFTED));
    }

    private static ItemStack made(
            HolderLookup.Provider registries, ItemStack like, WeaponData data) {
        ItemStack stack = new ItemStack(like.getItem());
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        Weapons.refresh(stack, registries);
        return stack;
    }

    private static double perSecond(ItemStack stack) {
        double[] sum = {1, 4};
        stack.forEachModifier(
                EquipmentSlot.MAINHAND,
                (attribute, modifier) -> {
                    if (attribute.equals(Attributes.ATTACK_DAMAGE)) {
                        sum[0] += modifier.amount();
                    } else if (attribute.equals(Attributes.ATTACK_SPEED)) {
                        sum[1] += modifier.amount();
                    }
                });
        return sum[0] * sum[1];
    }
}
