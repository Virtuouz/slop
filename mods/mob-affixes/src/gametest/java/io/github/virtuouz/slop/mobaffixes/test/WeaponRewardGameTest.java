package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** Weapon rewards, with a made-up mod in the place of the one that makes weapons. */
public final class WeaponRewardGameTest implements FabricGameTest {
    private static final ResourceLocation GRAVEMAKER =
            ResourceLocation.fromNamespaceAndPath("slop_weapons", "gravemaker");

    /**
     * What was asked for on behalf of each watched mob, by its random source, which is what tells
     * the provider whose death it is. Other tests' mobs get no answer, as without any provider.
     */
    private static final Map<RandomSource, List<LootRequest>> ASKED = new IdentityHashMap<>();

    static {
        LootRequests.register(
                ResourceLocation.fromNamespaceAndPath("slop_mob_affixes_test", "weapons"),
                (request, level, player, random) -> {
                    List<LootRequest> asked = ASKED.get(random);
                    if (asked == null) {
                        return List.of();
                    }
                    asked.add(request);
                    // Like the weapon mod today, it knows no named weapon.
                    return request.named().isPresent()
                            ? List.of()
                            : List.of(new ItemStack(Items.TRIDENT));
                });
    }

    private static List<LootRequest> watch(Mob mob) {
        List<LootRequest> asked = new ArrayList<>();
        ASKED.put(mob.getRandom(), asked);
        return asked;
    }

    private static void kill(GameTestHelper helper, Mob mob) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        mob.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);
    }

    /** Takes the drops lying around the mob, and counts the made-up weapons among them. */
    private static int weapons(GameTestHelper helper, Mob near) {
        List<ItemEntity> drops =
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, near.getBoundingBox().inflate(3));
        int count = (int) drops.stream().filter(drop -> drop.getItem().is(Items.TRIDENT)).count();
        drops.forEach(ItemEntity::discard);
        return count;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void netherStarBossesDropOneWeapon(GameTestHelper helper) {
        Mob boss = spawn(helper, EntityType.WITCH, Tier.NETHER_STAR);
        List<LootRequest> asked = watch(boss);
        kill(helper, boss);
        // More damage, as from a second hit in the same tick, drops nothing again.
        kill(helper, boss);
        helper.assertTrue(weapons(helper, boss) == 1, "one weapon");
        helper.assertTrue(
                asked.equals(
                        List.of(
                                new LootRequest(
                                        4,
                                        5,
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.of(GearSource.BOSS)))),
                "asked for " + asked);

        Mob netherite = spawn(helper, EntityType.WITCH, Tier.NETHERITE);
        asked = watch(netherite);
        kill(helper, netherite);
        helper.assertTrue(weapons(helper, netherite) == 1, "one weapon");
        helper.assertTrue(
                asked.getFirst().minTier() == 3 && asked.getFirst().maxTier() == 4,
                "asked for " + asked);
        helper.succeed();
    }

    /** The named weapon is a quarter of the Grave of Nations' drops, and never more than one. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void zombieBossesMayBeAskedForGravemaker(GameTestHelper helper) {
        int named = 0;
        for (int i = 0; i < 80; i++) {
            Mob boss = spawn(helper, EntityType.HUSK, Tier.NETHER_STAR, Keywords.GRAVELORD);
            List<LootRequest> asked = watch(boss);
            kill(helper, boss);
            helper.assertTrue(weapons(helper, boss) == 1, "one weapon");
            if (asked.size() == 2) {
                helper.assertTrue(
                        asked.getFirst().named().equals(Optional.of(GRAVEMAKER)),
                        "asked for " + asked);
                named++;
            }
            helper.assertTrue(asked.getLast().named().isEmpty(), "asked for " + asked);
            boss.discard();
        }
        helper.assertTrue(named > 0 && named < 60, named + " of 80 named");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void calledMobsAndOtherDeathsDropNoWeapon(GameTestHelper helper) {
        Mob called = spawn(helper, EntityType.HUSK, Tier.NETHER_STAR);
        AffixedMobs.assign(called, Tier.NETHER_STAR, List.of(), true);
        List<LootRequest> asked = watch(called);
        kill(helper, called);
        helper.assertTrue(weapons(helper, called) == 0 && asked.isEmpty(), "called");

        Mob fallen = spawn(helper, EntityType.HUSK, Tier.NETHER_STAR);
        asked = watch(fallen);
        fallen.hurt(helper.getLevel().damageSources().fall(), 100_000);
        helper.assertTrue(weapons(helper, fallen) == 0 && asked.isEmpty(), "no player");

        Mob leather = spawn(helper, EntityType.HUSK, Tier.LEATHER);
        asked = watch(leather);
        kill(helper, leather);
        helper.assertTrue(weapons(helper, leather) == 0 && asked.isEmpty(), "low tier");
        helper.succeed();
    }
}
