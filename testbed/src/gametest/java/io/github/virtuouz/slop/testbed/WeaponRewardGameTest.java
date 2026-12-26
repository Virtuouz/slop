package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Mob Affixes only asks the core for a weapon, so only both mods together show one dropping. */
public final class WeaponRewardGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void aNetherStarBossDropsOneStrongWeapon(GameTestHelper helper) {
        Mob boss = EntityType.WITCH.create(helper.getLevel());
        Vec3 pos = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        boss.moveTo(pos.x, pos.y, pos.z, 0, 0);
        boss.setNoAi(true);
        AffixedMobs.assign(boss, Tier.NETHER_STAR, List.of(), false);
        helper.getLevel().addFreshEntity(boss);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        boss.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);

        List<ItemStack> weapons =
                helper
                        .getLevel()
                        .getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(3))
                        .stream()
                        .map(ItemEntity::getItem)
                        .filter(stack -> stack.has(WeaponComponent.TYPE))
                        .toList();
        helper.assertTrue(weapons.size() == 1, "weapons: " + weapons);
        int tier = Tiers.of(Weapons.score(weapons.getFirst(), helper.getLevel().registryAccess()));
        helper.assertTrue(tier >= 4, "tier " + tier);
        helper.succeed();
    }
}
