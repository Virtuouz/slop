package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.core.impl.loot.Bags;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.config.Reward;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** What the bags of the two boss tiers hold, without any mod that has gear. */
public final class BagGameTest implements FabricGameTest {
    private static final int TIMES = 4000;

    @SuppressWarnings("removal") // a player with a connection
    @GameTest(template = EMPTY_STRUCTURE)
    public void aloneAPlayerGetsOnAverageWhatTheyGotBefore(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        check(
                helper,
                player,
                Tier.NETHERITE,
                Map.of("netherite_scrap", 2.1, "enchanted_book", 1.0, "golden_apple", 0.1));
        // A scrap is a quarter of an ingot, so these are one ingot and a little.
        check(
                helper,
                player,
                Tier.NETHER_STAR,
                Map.of(
                        "netherite_scrap",
                        2.0,
                        "netherite_ingot",
                        0.55,
                        "netherite_upgrade_smithing_template",
                        1.0,
                        "enchanted_golden_apple",
                        1.0));
        player.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void check(
            GameTestHelper helper, ServerPlayer player, Tier tier, Map<String, Double> expected) {
        // Always the same luck, so this can't fail by chance.
        RandomSource random = RandomSource.create(355);
        Map<String, Integer> all = new HashMap<>();
        for (int i = 0; i < TIMES; i++) {
            List<ItemStack> bag =
                    Bags.draw(player, SlopMobAffixes.id(tier.getSerializedName()), random)
                            .orElseThrow();
            helper.assertTrue(!bag.isEmpty(), "something in every bag");
            for (ItemStack stack : bag) {
                String name = stack.getItemHolder().unwrapKey().orElseThrow().location().getPath();
                all.merge(name, stack.getCount(), Integer::sum);
            }
            for (Reward reward : AffixConfig.DEFAULT.rewards().get(tier)) {
                if (reward instanceof Reward.Item item) {
                    // A book that is enchanted becomes another item.
                    String name =
                            item.enchantLevel() > 0 ? "enchanted_book" : item.item().getPath();
                    all.merge(name, item.roll(random), Integer::sum);
                }
            }
        }
        helper.assertTrue(all.keySet().equals(expected.keySet()), tier + ": " + all);
        expected.forEach((name, average) -> {
            double is = all.get(name) / (double) TIMES;
            helper.assertTrue(
                    Math.abs(is - average) <= Math.max(0.02, average * 0.05),
                    tier + ": " + is + " " + name + ", not " + average);
        });
    }
}
