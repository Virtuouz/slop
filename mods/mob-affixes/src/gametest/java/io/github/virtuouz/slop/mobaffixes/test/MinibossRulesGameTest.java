package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.KillLog;
import io.github.virtuouz.slop.mobaffixes.miniboss.Minibosses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

public final class MinibossRulesGameTest implements FabricGameTest {
    private static final Keyword[] BOSS = {Keywords.ANCIENT, Keywords.UNDYING};

    @GameTest(template = EMPTY_STRUCTURE)
    public void minibossesKeepTheirDistance(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos here = helper.absolutePos(POS);
        Mob boss = spawn(helper, EntityType.HUSK, Tier.NETHERITE, BOSS);
        helper.assertFalse(Minibosses.canSpawn(level, here.east(100)), "one is alive nearby");
        helper.assertTrue(Minibosses.canSpawn(level, here.east(100_000)), "far away is fine");
        boss.discard();
        helper.assertFalse(Minibosses.canSpawn(level, here.east(100)), "the area cools down");
        helper.assertFalse(
                Minibosses.canSpawn(level, level.getSharedSpawnPos().north(150)),
                "too close to world spawn");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void calledMobsAreNeverMinibosses(GameTestHelper helper) {
        for (int i = 0; i < 20_000; i++) {
            Mob mob = EntityType.HUSK.create(helper.getLevel());
            AffixedMobs.roll(mob, true);
            helper.assertFalse(AffixedMobs.get(mob).tier().isMiniboss(), "called miniboss");
        }
        helper.succeed();
    }

    /** Their clips strike with the right hand, and the weapon has to be there. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void minibossesAreRightHanded(GameTestHelper helper) {
        Mob diamond = EntityType.HUSK.create(helper.getLevel());
        diamond.setLeftHanded(true);
        AffixedMobs.give(diamond, Tier.DIAMOND, List.of());
        helper.assertTrue(diamond.isLeftHanded(), "Other mobs stay as they are");
        Mob boss = EntityType.HUSK.create(helper.getLevel());
        boss.moveTo(helper.absolutePos(POS), 0, 0);
        boss.setLeftHanded(true);
        AffixedMobs.give(boss, Tier.NETHERITE, List.of(BOSS));
        helper.assertFalse(boss.isLeftHanded(), "Left-handed as it gets its tier");
        // As with a spawn egg, where the game draws the hand after that.
        boss.setLeftHanded(true);
        AffixedMobs.release(helper.getLevel(), boss);
        helper.assertFalse(boss.isLeftHanded(), "Left-handed as it enters the world");
        boss.discard();
        helper.succeed();
    }

    private static int dropped(GameTestHelper helper, Mob near, Item item) {
        return helper
                .getLevel()
                .getEntitiesOfClass(ItemEntity.class, near.getBoundingBox().inflate(3))
                .stream()
                .filter(drop -> drop.getItem().is(item))
                .mapToInt(drop -> drop.getItem().getCount())
                .sum();
    }

    private static void clearDrops(GameTestHelper helper, Mob near) {
        List.copyOf(
                        helper.getLevel()
                                .getEntitiesOfClass(
                                        ItemEntity.class, near.getBoundingBox().inflate(3)))
                .forEach(ItemEntity::discard);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void playersGetRewards(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        // The rest is in the bags of those who fought. The same luck every time the test runs.
        Map<Item, Integer> found = new HashMap<>();
        List<Item> best =
                List.of(
                        Items.NETHERITE_INGOT,
                        Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE,
                        Items.ENCHANTED_GOLDEN_APPLE);
        for (int i = 0; i < 40; i++) {
            Mob star = spawn(helper, EntityType.HUSK, Tier.NETHER_STAR);
            star.getRandom().setSeed(i * 7919L);
            star.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);
            for (Item item : best) {
                int count = dropped(helper, star, item);
                helper.assertTrue(count <= 1, "one " + item + " at most");
                found.merge(item, count, Integer::sum);
            }
            clearDrops(helper, star);

            Mob netherite = spawn(helper, EntityType.HUSK, Tier.NETHERITE);
            netherite.getRandom().setSeed(i * 7919L);
            netherite.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);
            helper.assertTrue(dropped(helper, netherite, Items.NETHERITE_SCRAP) == 1, "scrap");
            int books = dropped(helper, netherite, Items.ENCHANTED_BOOK);
            helper.assertTrue(books <= 1, "one book at most");
            found.merge(Items.ENCHANTED_BOOK, books, Integer::sum);
            clearDrops(helper, netherite);
        }
        found.forEach((item, count) ->
                helper.assertTrue(count > 0 && count < 40, count + " of 40 " + item));

        // Not a husk, which now and then drops an ingot of its own.
        Mob iron = spawn(helper, EntityType.SPIDER, Tier.IRON);
        iron.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);
        helper.assertTrue(dropped(helper, iron, Items.IRON_INGOT) == 1, "one iron ingot");
        clearDrops(helper, iron);

        Mob titled =
                spawn(
                        helper,
                        EntityType.WITCH,
                        Tier.NETHERITE,
                        Keywords.ANCIENT,
                        Keywords.HEXMOTHER);
        titled.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);
        helper.assertTrue(dropped(helper, titled, Items.CAULDRON) == 1, "trophy");
        same(
                helper,
                "Cauldron of the Blight Matron",
                helper
                        .getLevel()
                        .getEntitiesOfClass(ItemEntity.class, titled.getBoundingBox().inflate(3))
                        .stream()
                        .map(drop -> drop.getItem())
                        .filter(stack -> stack.is(Items.CAULDRON))
                        .findFirst()
                        .orElseThrow()
                        .getHoverName()
                        .getString(),
                "trophy name");
        clearDrops(helper, titled);
        KillLog.Kill last = KillLog.all(helper.getLevel().getServer()).getFirst();
        helper.assertTrue(
                last.boss().getString().equals("Ancient Witch, the Blight Matron"),
                "log has " + last.boss().getString());

        // Without a player there is no reward.
        Mob fallen = spawn(helper, EntityType.HUSK, Tier.DIAMOND);
        fallen.hurt(helper.getLevel().damageSources().fall(), 100_000);
        helper.assertTrue(dropped(helper, fallen, Items.DIAMOND) == 0, "no diamonds");
        clearDrops(helper, fallen);
        helper.succeed();
    }
}
