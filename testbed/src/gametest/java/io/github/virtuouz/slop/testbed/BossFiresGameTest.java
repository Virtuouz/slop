package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.core.api.loot.LootBags;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** Slop Vigils only knows the names of the loot tables, so only both mods together show this. */
public final class BossFiresGameTest implements FabricGameTest {
    /** In the bag of each player, and only without bags among what lies there for all. */
    @SuppressWarnings("removal") // a player with a connection
    @GameTest(template = EMPTY_STRUCTURE)
    public void everyBossLeavesOneCampfire(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        RandomSource random = RandomSource.create(560);
        int withBags = 0;
        int without = 0;
        for (BossKind kind : Bosses.kinds()) {
            var id = ResourceLocation.fromNamespaceAndPath("slop_bosses", kind.name());
            boolean bags = LootBags.exists(id);
            for (int i = 0; i < 50; i++) {
                if (bags) {
                    one(helper, Bags.draw(player, id, random).orElseThrow(), 1, "bag of " + id);
                }
                one(helper, drops(helper, kind, player, random), bags ? 0 : 1, "drops of " + id);
            }
            withBags += bags ? 1 : 0;
            without += bags ? 0 : 1;
        }
        helper.assertTrue(withBags >= 6 && without >= 1, withBags + " with bags, " + without);
        player.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void one(
            GameTestHelper helper, List<ItemStack> loot, int expected, String where) {
        int fires =
                loot.stream()
                        .filter(stack -> stack.is(Vigil.ITEM))
                        .mapToInt(ItemStack::getCount)
                        .sum();
        helper.assertTrue(fires == expected, fires + " campfires in the " + where);
    }

    private static List<ItemStack> drops(
            GameTestHelper helper, BossKind kind, ServerPlayer player, RandomSource random) {
        var type = Bosses.type(kind.name());
        Boss boss = type.create(helper.getLevel());
        List<ItemStack> all =
                player.getServer()
                        .reloadableRegistries()
                        .getLootTable(boss.lootOfAll())
                        .getRandomItems(
                                new LootParams.Builder(helper.getLevel())
                                        .withParameter(LootContextParams.THIS_ENTITY, boss)
                                        .withParameter(LootContextParams.ORIGIN, player.position())
                                        .withParameter(
                                                LootContextParams.DAMAGE_SOURCE,
                                                player.damageSources().playerAttack(player))
                                        .create(LootContextParamSets.ENTITY),
                                random);
        boss.discard();
        return all;
    }
}
