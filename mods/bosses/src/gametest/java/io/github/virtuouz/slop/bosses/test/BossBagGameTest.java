package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** What the bosses' own bags hold, without any mod that has gear. */
public final class BossBagGameTest implements FabricGameTest {
    private static final int TIMES = 4000;

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void alonePlayersGetOnAverageWhatTheyGotBefore(GameTestHelper helper) {
        Scene scene = new Scene(helper, 43);
        ServerPlayer player = scene.player(0, 14);
        for (BossKind kind : Bosses.kinds()) {
            // Neither has a bag: one is for tests, the other is only summoned by command as yet.
            if (Set.of("placeholder", "morwenna_beast").contains(kind.name())) {
                continue;
            }
            // Always the same luck, so this can't fail by chance.
            RandomSource random = RandomSource.create(355);
            Boss boss = scene.still(kind.name(), 0, 0);
            Map<Item, Integer> all = new HashMap<>();
            int poorest = Integer.MAX_VALUE;
            int golden = 0;
            for (int i = 0; i < TIMES; i++) {
                List<ItemStack> bag = Bags.draw(player, id(kind.name()), random).orElseThrow();
                poorest = Math.min(poorest, bag.size());
                golden +=
                        (int)
                                bag.stream()
                                        .filter(stack -> stack.is(Items.ENCHANTED_GOLDEN_APPLE))
                                        .count();
                bag.forEach(stack -> all.merge(stack.getItem(), stack.getCount(), Integer::sum));
                drops(boss, player, random)
                        .forEach(stack ->
                                all.merge(stack.getItem(), stack.getCount(), Integer::sum));
            }
            boss.discard();
            String of = " of " + kind.name();
            scene.check(poorest >= 1, "Something in every bag" + of);
            scene.check(golden < TIMES * 0.25, "An enchanted apple is rare" + of);
            boolean frater = kind.name().equals("frater");
            average(scene, all, Items.DIAMOND, frater ? 3 : 6, of);
            average(scene, all, Items.NETHERITE_SCRAP, frater ? 0.05 : 3, of);
            average(scene, all, Items.GOLDEN_APPLE, frater ? 1 : 0, of);
            average(scene, all, Items.ENCHANTED_GOLDEN_APPLE, frater ? 0 : 1, of);
            average(scene, all, Items.NETHERITE_INGOT, frater ? 0 : 0.05, of);
            boolean bula = kind.name().equals("bula");
            average(scene, all, Items.EXPERIENCE_BOTTLE, bula ? 12 : 0, of);
            average(scene, all, Items.ENCHANTED_BOOK, bula ? 1 : 0, of);
        }
        // The weapon: from the boss in 40 of 100, and in 60 of 100 bags.
        scene.near(BossConfig.get().weaponDropPercent(), 40, 0, "The weapon it drops");
        scene.end();
    }

    private static List<ItemStack> drops(Boss boss, ServerPlayer player, RandomSource random) {
        return player.getServer()
                .reloadableRegistries()
                .getLootTable(boss.getLootTable())
                .getRandomItems(
                        new LootParams.Builder(player.serverLevel())
                                .withParameter(LootContextParams.THIS_ENTITY, boss)
                                .withParameter(LootContextParams.ORIGIN, boss.position())
                                .withParameter(
                                        LootContextParams.DAMAGE_SOURCE,
                                        player.damageSources().playerAttack(player))
                                .create(LootContextParamSets.ENTITY),
                        random);
    }

    private static void average(
            Scene scene, Map<Item, Integer> all, Item item, double expected, String of) {
        scene.near(
                all.getOrDefault(item, 0) / (double) TIMES,
                expected,
                expected < 0.1 ? 0.02 : expected * 0.05,
                item + of);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_bosses", path);
    }
}
