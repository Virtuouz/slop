package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.core.api.unique.Unique;
import io.github.virtuouz.slop.core.api.unique.Uniques;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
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
public final class WeaponRewardGameTest implements FabricGameTest, ModInitializer {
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

    /** Stand in for the absent weapon registry. Record the named request but fail to make it. */
    @Override
    public void onInitialize() {
        ResourceKey<Registry<Loaded<Unique>>> registry =
                ResourceKey.createRegistryKey(
                        ResourceLocation.parse("slop_mob_affixes_test:unique"));
        DynamicRegistries.registerSynced(registry, Loaded.codec(Unique.FIELDS.codec()));
        Uniques.register(
                registry,
                recipe -> recipe,
                (id, access, random) -> {
                    var asked = ASKED.get(random);
                    if (asked != null)
                        asked.add(
                                new LootRequest(
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.of(id),
                                        Optional.of(GearSource.BOSS)));
                    return Optional.empty();
                });
    }

    private static List<LootRequest> watch(Mob mob) {
        List<LootRequest> asked = new ArrayList<>();
        ASKED.put(mob.getRandom(), asked);
        return asked;
    }

    /** With the same luck every time the test runs. */
    private static void kill(GameTestHelper helper, Mob mob, long luck) {
        mob.getRandom().setSeed(luck);
        kill(helper, mob);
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

    /** The other weapons are in the bags of those who fought. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void bossesDropOneWeaponInFortyOfAHundred(GameTestHelper helper) {
        for (Tier tier : List.of(Tier.NETHER_STAR, Tier.NETHERITE)) {
            ScoreRange score =
                    tier == Tier.NETHER_STAR ? new ScoreRange(170, 265) : new ScoreRange(145, 210);
            LootRequest wanted =
                    new LootRequest(
                            Optional.of(score),
                            Optional.empty(),
                            Optional.empty(),
                            Optional.empty(),
                            Optional.of(GearSource.BOSS));
            int dropped = 0;
            for (int i = 0; i < 100; i++) {
                Mob boss = spawn(helper, EntityType.WITCH, tier);
                List<LootRequest> asked = watch(boss);
                kill(helper, boss, i * 7919L);
                // More damage, as from a second hit in the same tick, drops nothing again.
                kill(helper, boss);
                int weapons = weapons(helper, boss);
                helper.assertTrue(weapons <= 1, "one weapon at most");
                helper.assertTrue(
                        asked.equals(weapons == 1 ? List.of(wanted) : List.of()),
                        "asked for " + asked);
                dropped += weapons;
                boss.discard();
            }
            helper.assertTrue(dropped > 25 && dropped < 55, dropped + " of 100");
        }
        helper.succeed();
    }

    /** The named weapon is a part of the Grave of Nations' drops, and never more than one. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void zombieBossesMayBeAskedForGravemaker(GameTestHelper helper) {
        int named = 0;
        int dropped = 0;
        for (int i = 0; i < 80; i++) {
            Mob boss = spawn(helper, EntityType.HUSK, Tier.NETHER_STAR, Keywords.GRAVELORD);
            List<LootRequest> asked = watch(boss);
            kill(helper, boss, i * 7919L);
            int weapons = weapons(helper, boss);
            helper.assertTrue(weapons == (asked.isEmpty() ? 0 : 1), "one weapon if any");
            dropped += weapons;
            if (asked.size() == 2) {
                helper.assertTrue(
                        asked.getFirst().named().equals(Optional.of(GRAVEMAKER)),
                        "asked for " + asked);
                named++;
            }
            helper.assertTrue(
                    asked.isEmpty() || asked.getLast().named().isEmpty(), "asked for " + asked);
            boss.discard();
        }
        helper.assertTrue(named > 0 && named < dropped, named + " of " + dropped + " named");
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
