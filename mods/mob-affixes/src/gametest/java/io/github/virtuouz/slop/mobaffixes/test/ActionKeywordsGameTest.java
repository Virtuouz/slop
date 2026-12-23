package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ActionKeywordsGameTest implements FabricGameTest {
    private static final BlockPos BESIDE = new BlockPos(2, 2, 4);

    @GameTest(template = EMPTY_STRUCTURE)
    public void blinkingTeleportsNearbyThenWaits(GameTestHelper helper) {
        floor(helper);
        for (EntityType<? extends Mob> type :
                List.of(EntityType.ZOMBIE, EntityType.SPIDER, EntityType.PILLAGER)) {
            Mob mob = spawn(helper, type, Tier.GOLD, Keywords.BLINKING);
            Vec3 start = mob.position();
            for (int i = 0; i < 60 && mob.position().equals(start); i++) {
                poke(helper, mob);
            }
            Vec3 landed = mob.position();
            double moved = landed.distanceTo(start);
            helper.assertTrue(moved > 0 && moved <= 8, type + " moved " + moved);
            helper.assertFalse(
                    helper.getLevel().containsAnyLiquid(mob.getBoundingBox()), type + " is wet");
            helper.assertTrue(helper.getLevel().noCollision(mob), type + " is stuck");
            for (int i = 0; i < 40; i++) {
                poke(helper, mob);
            }
            same(helper, landed, mob.position(), type + " during the cooldown");
            mob.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void failedBlinkKeepsTheCooldown(GameTestHelper helper) {
        floor(helper);
        Mob zombie = spawn(helper, EntityType.ZOMBIE, Tier.GOLD, Keywords.BLINKING);
        Vec3 ground = zombie.position();
        Vec3 sky = ground.add(0, 60, 0);
        zombie.teleportTo(sky.x, sky.y, sky.z);
        for (int i = 0; i < 40; i++) {
            poke(helper, zombie);
        }
        same(helper, sky, zombie.position(), "nowhere to go");
        helper.assertTrue(Cooldowns.ready(zombie, "blinking"), "a failed blink used the cooldown");
        zombie.teleportTo(ground.x, ground.y, ground.z);
        for (int i = 0; i < 60 && zombie.position().equals(ground); i++) {
            poke(helper, zombie);
        }
        helper.assertFalse(zombie.position().equals(ground), "did not blink");
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void huskCallsLightning(GameTestHelper helper) {
        lightningAfterWarning(helper, EntityType.HUSK);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void pillagerCallsLightning(GameTestHelper helper) {
        lightningAfterWarning(helper, EntityType.PILLAGER);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void spiderCallsLightning(GameTestHelper helper) {
        lightningAfterWarning(helper, EntityType.SPIDER);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void movingAwayAvoidsLightning(GameTestHelper helper) {
        floor(helper);
        Mob husk = spawn(helper, EntityType.HUSK, Tier.GOLD, Keywords.STORM);
        Mob cow = still(helper, EntityType.COW, BESIDE);
        husk.setTarget(cow);
        Cooldowns.start(husk, "storm", 1);
        helper.runAfterDelay(
                10,
                () -> {
                    Vec3 away = cow.position().add(0, 20, 0);
                    cow.teleportTo(away.x, away.y, away.z);
                });
        helper.runAfterDelay(
                50,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "cow that moved");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ravagerBlowsUpAndKeepsItsLoot(GameTestHelper helper) {
        blastAfterDeath(helper, EntityType.RAVAGER, Items.SADDLE);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hoglinBlowsUpAndKeepsItsLoot(GameTestHelper helper) {
        blastAfterDeath(helper, EntityType.HOGLIN, Items.PORKCHOP);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void zoglinBlowsUpAndKeepsItsLoot(GameTestHelper helper) {
        blastAfterDeath(helper, EntityType.ZOGLIN, Items.ROTTEN_FLESH);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fortuneRollsLootTwiceAndDoublesXp(GameTestHelper helper) {
        // A ravager drops exactly 1 saddle, a hoglin 2 to 4 porkchops, a zoglin 1 to 3 flesh.
        for (int i = 0; i < 30; i++) {
            int saddles = lootFrom(helper, EntityType.RAVAGER, Items.SADDLE);
            same(helper, 2, saddles, "saddles");
            int pork = lootFrom(helper, EntityType.HOGLIN, Items.PORKCHOP);
            helper.assertTrue(pork >= 4, "porkchops " + pork);
            int flesh = lootFrom(helper, EntityType.ZOGLIN, Items.ROTTEN_FLESH);
            helper.assertTrue(flesh >= 2, "rotten flesh " + flesh);
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (EntityType<? extends Mob> type :
                List.of(EntityType.RAVAGER, EntityType.HOGLIN, EntityType.ZOGLIN)) {
            Mob plain = spawn(helper, type, Tier.GOLD);
            Mob lucky = spawn(helper, type, Tier.GOLD, Keywords.FORTUNE);
            int xp = plain.getExperienceReward(helper.getLevel(), player);
            helper.assertTrue(xp > 0, type + " gives no XP");
            same(helper, xp * 2, lucky.getExperienceReward(helper.getLevel(), player), "XP");
            plain.discard();
            lucky.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void allFourOnOneMob(GameTestHelper helper) {
        floor(helper);
        Mob ravager =
                spawn(
                        helper,
                        EntityType.RAVAGER,
                        Tier.GOLD,
                        Keywords.BLINKING,
                        Keywords.STORM,
                        Keywords.DETONATION,
                        Keywords.FORTUNE);
        Vec3 home = ravager.position();
        Mob golem = still(helper, EntityType.IRON_GOLEM, BESIDE);
        ravager.setTarget(golem);
        Cooldowns.start(ravager, "storm", 1);
        float[] struck = new float[1];
        helper.runAfterDelay(
                45,
                () -> {
                    struck[0] = golem.getHealth();
                    near(helper, golem.getMaxHealth() - 5, struck[0], "golem after lightning");
                    for (int i = 0; i < 60 && ravager.position().equals(home); i++) {
                        poke(helper, ravager);
                    }
                    helper.assertFalse(ravager.position().equals(home), "did not blink");
                    // Back home, so the blast stays in this test's area.
                    ravager.teleportTo(home.x, home.y, home.z);
                    kill(helper, ravager);
                    same(helper, 2, take(helper, Items.SADDLE), "saddles");
                });
        helper.runAfterDelay(
                90,
                () -> {
                    helper.assertTrue(golem.getHealth() < struck[0], "no blast");
                    helper.succeed();
                });
    }

    private static void lightningAfterWarning(
            GameTestHelper helper, EntityType<? extends Mob> type) {
        floor(helper);
        Mob caller = spawn(helper, type, Tier.GOLD, Keywords.STORM);
        Mob cow = still(helper, EntityType.COW, BESIDE);
        Mob villager = still(helper, EntityType.VILLAGER, BESIDE.north());
        Mob creeper = still(helper, EntityType.CREEPER, BESIDE.south());
        caller.setTarget(cow);
        Cooldowns.start(caller, "storm", 1);
        helper.runAfterDelay(
                20,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "cow during the warning");
                });
        helper.runAfterDelay(
                45,
                () -> {
                    near(helper, cow.getMaxHealth() - 5, cow.getHealth(), "cow");
                    near(helper, caller.getMaxHealth(), caller.getHealth(), "caller");
                    helper.assertFalse(caller.isOnFire(), "caller is on fire");
                    helper.assertTrue(
                            villager.isAlive() && !villager.isRemoved(), "villager changed");
                    helper.assertFalse(((Creeper) creeper).isPowered(), "creeper was charged");
                    helper.assertBlockPresent(Blocks.AIR, BESIDE.east());
                    helper.succeed();
                });
    }

    private static void blastAfterDeath(
            GameTestHelper helper, EntityType<? extends Mob> type, Item loot) {
        floor(helper);
        BlockPos glass = new BlockPos(4, 2, 6);
        helper.setBlock(glass, Blocks.GLASS);
        Mob mob = spawn(helper, type, Tier.GOLD, Keywords.DETONATION);
        Mob golem = still(helper, EntityType.IRON_GOLEM, BESIDE);
        kill(helper, mob);
        int[] dropped = new int[1];
        helper.runAfterDelay(
                20,
                () -> {
                    near(
                            helper,
                            golem.getMaxHealth(),
                            golem.getHealth(),
                            "golem during the warning");
                    dropped[0] = count(helper, loot);
                    helper.assertTrue(dropped[0] > 0 || loot == Items.ROTTEN_FLESH, "no loot");
                });
        helper.runAfterDelay(
                40,
                () -> {
                    helper.assertTrue(golem.getHealth() < golem.getMaxHealth(), "no blast");
                    DamageSource source = golem.getLastDamageSource();
                    helper.assertTrue(
                            source.is(DamageTypes.PLAYER_EXPLOSION) && source.getEntity() == mob,
                            "blast is not the mob's");
                    same(helper, dropped[0], take(helper, loot), "loot after the blast");
                    helper.assertBlockPresent(Blocks.GLASS, glass);
                    helper.succeed();
                });
    }

    private static int lootFrom(GameTestHelper helper, EntityType<? extends Mob> type, Item loot) {
        Mob mob = spawn(helper, type, Tier.GOLD, Keywords.FORTUNE);
        kill(helper, mob);
        mob.discard();
        return take(helper, loot);
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static Mob still(GameTestHelper helper, EntityType<? extends Mob> type, BlockPos pos) {
        Mob mob = helper.spawnWithNoFreeWill(type, pos);
        mob.setNoAi(true);
        return mob;
    }

    private static void poke(GameTestHelper helper, Mob mob) {
        mob.invulnerableTime = 0;
        mob.setHealth(mob.getMaxHealth());
        mob.hurt(helper.getLevel().damageSources().generic(), 1);
    }

    private static void kill(GameTestHelper helper, Mob mob) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        mob.hurt(helper.getLevel().damageSources().playerAttack(player), 10_000);
        helper.assertTrue(mob.isDeadOrDying(), "mob survived");
    }

    private static List<ItemEntity> drops(GameTestHelper helper, Item item) {
        AABB area = new AABB(helper.absolutePos(POS)).inflate(3);
        return helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(item));
    }

    private static int count(GameTestHelper helper, Item item) {
        return drops(helper, item).stream()
                .map(ItemEntity::getItem)
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    private static int take(GameTestHelper helper, Item item) {
        int count = count(helper, item);
        drops(helper, item).forEach(ItemEntity::discard);
        return count;
    }
}
