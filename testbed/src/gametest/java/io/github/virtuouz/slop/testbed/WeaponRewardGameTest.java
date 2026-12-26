package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Mob Affixes only asks the core for a weapon, so only both mods together show one dropping. */
public final class WeaponRewardGameTest implements FabricGameTest {
    /** The boss itself in 40 of 100 kills, always with the same luck in this test. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aNetherStarBossDropsOneStrongWeaponOrNone(GameTestHelper helper) {
        int dropped = 0;
        for (int i = 0; i < 20; i++) {
            List<ItemStack> weapons = kill(helper, i * 7919L);
            helper.assertTrue(weapons.size() <= 1, "weapons: " + weapons);
            weapons.forEach(weapon -> strong(helper, weapon));
            dropped += weapons.size();
        }
        helper.assertTrue(dropped > 0 && dropped < 20, dropped + " of 20");
        helper.succeed();
    }

    /** The core's bag asks for gear, and Slop Weapons answers. */
    @SuppressWarnings("removal") // a player with a connection
    @GameTest(template = EMPTY_STRUCTURE)
    public void theBagsOfBossesHoldStrongWeapons(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (String bag : List.of("slop_mob_affixes:nether_star", "slop_bosses:morwenna")) {
            RandomSource random = RandomSource.create(355);
            int weapons = 0;
            for (int i = 0; i < 200; i++) {
                List<ItemStack> found =
                        Bags.draw(player, ResourceLocation.parse(bag), random)
                                .orElseThrow()
                                .stream()
                                .filter(stack -> stack.has(WeaponComponent.TYPE))
                                .toList();
                helper.assertTrue(found.size() <= 1, "one weapon at most");
                found.forEach(weapon -> strong(helper, weapon));
                weapons += found.size();
            }
            helper.assertTrue(weapons > 90 && weapons < 150, bag + ": " + weapons + " of 200");
        }
        player.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void strong(GameTestHelper helper, ItemStack weapon) {
        int tier = Tiers.of(Weapons.score(weapon, helper.getLevel().registryAccess()));
        helper.assertTrue(tier >= 4, "tier " + tier);
        double damage = Weapons.data(weapon).base().orElseThrow().damage();
        helper.assertTrue(damage >= 1.2 - 1e-6, "not a boss's: " + damage);
    }

    private static List<ItemStack> kill(GameTestHelper helper, long luck) {
        Mob boss = EntityType.WITCH.create(helper.getLevel());
        Vec3 pos = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        boss.moveTo(pos.x, pos.y, pos.z, 0, 0);
        boss.setNoAi(true);
        AffixedMobs.assign(boss, Tier.NETHER_STAR, List.of(), false);
        helper.getLevel().addFreshEntity(boss);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        boss.getRandom().setSeed(luck);
        boss.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);

        List<ItemEntity> drops =
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(3));
        List<ItemStack> weapons =
                drops.stream()
                        .map(ItemEntity::getItem)
                        .filter(stack -> stack.has(WeaponComponent.TYPE))
                        .toList();
        drops.forEach(ItemEntity::discard);
        boss.discard();
        return weapons;
    }
}
