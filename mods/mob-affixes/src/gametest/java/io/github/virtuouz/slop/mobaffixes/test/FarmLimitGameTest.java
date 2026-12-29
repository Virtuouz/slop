package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Mob farms run dry: the iron ingot of an Iron mob shows whether a kill earned. */
public final class FarmLimitGameTest implements FabricGameTest {
    private static void hit(GameTestHelper helper, Player player, Mob mob) {
        mob.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);
    }

    /** Takes what lies around the mob, and counts the items of this kind. */
    private static int drops(GameTestHelper helper, Mob near, Item item) {
        List<ItemEntity> drops =
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, near.getBoundingBox().inflate(3));
        int count =
                drops.stream()
                        .filter(drop -> drop.getItem().is(item))
                        .mapToInt(drop -> drop.getItem().getCount())
                        .sum();
        drops.forEach(ItemEntity::discard);
        return count;
    }

    /**
     * Kills Iron skeletons at one spot and counts the ingots. A skeleton drops none of its own, so
     * every ingot is a reward.
     */
    private static int ingots(GameTestHelper helper, Player player, int kills) {
        int ingots = 0;
        for (int i = 0; i < kills; i++) {
            Mob skeleton = spawn(helper, EntityType.SKELETON, Tier.IRON);
            hit(helper, player, skeleton);
            ingots += drops(helper, skeleton, Items.IRON_INGOT);
            skeleton.discard();
        }
        return ingots;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void manyKillsAtOneSpotStopEarning(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        int first = ingots(helper, player, 40);
        helper.assertTrue(first == 40, "The first forty: " + first);
        int fading = ingots(helper, player, 40);
        helper.assertTrue(fading > 0 && fading < 40, "The next forty: " + fading);
        int dry = ingots(helper, player, 20);
        helper.assertTrue(dry == 0, "After eighty: " + dry);

        // Elsewhere it starts anew.
        Mob away = spawn(helper, EntityType.SKELETON, Tier.IRON);
        Vec3 far = away.position().add(0, 100, 0);
        away.moveTo(far.x, far.y, far.z);
        hit(helper, player, away);
        helper.assertTrue(drops(helper, away, Items.IRON_INGOT) == 1, "Far away");

        // Somebody else at the same spot hasn't farmed.
        Player other = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(ingots(helper, other, 1) == 1, "Another player");

        // A boss always drops.
        Mob boss = spawn(helper, EntityType.WITCH, Tier.NETHERITE);
        hit(helper, player, boss);
        helper.assertTrue(drops(helper, boss, Items.NETHERITE_SCRAP) == 1, "A boss");
        boss.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mobsOfPlacesAndSwarmsAlwaysEarn(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ingots(helper, player, 90);
        for (MobSpawnType reason : List.of(MobSpawnType.STRUCTURE, MobSpawnType.TRIGGERED)) {
            TestMobs.loadAround(helper);
            Mob skeleton = EntityType.SKELETON.create(helper.getLevel());
            Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(TestMobs.POS));
            skeleton.moveTo(pos.x, pos.y, pos.z, 0, 0);
            skeleton.setNoAi(true);
            Mobs.spawnedBy(skeleton, reason);
            helper.getLevel().addFreshEntity(skeleton);
            AffixedMobs.assign(skeleton, Tier.IRON, List.of(), false);
            hit(helper, player, skeleton);
            helper.assertTrue(drops(helper, skeleton, Items.IRON_INGOT) == 1, "Came by " + reason);
            skeleton.discard();
        }
        helper.assertTrue(ingots(helper, player, 1) == 0, "An ordinary mob still earns nothing");
        helper.succeed();
    }

    /** Slop Occupations asks about the gear of a mob, and we about its rewards. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void askingTwiceCountsAKillOnce(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 40; i++) {
            Mob skeleton = spawn(helper, EntityType.SKELETON, Tier.IRON);
            hit(helper, player, skeleton);
            helper.assertTrue(drops(helper, skeleton, Items.IRON_INGOT) == 1, "Kill " + i);
            helper.assertTrue(Mobs.earnsLoot(player, skeleton), "Another answer at kill " + i);
            skeleton.discard();
        }
        helper.succeed();
    }
}
