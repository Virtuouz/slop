package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

public final class UtilitiesGameTest implements FabricGameTest {
    private static final Vec3 LEDGE = new Vec3(1.5, 5, 3.5);
    private static final Vec3 PLAYER = new Vec3(6.3, 0, 3.5);
    private static final Vec3 START = new Vec3(2.4, 0, 3.5);

    private static Mob worker(GameTestHelper helper, String name, Vec3 pos) {
        var id = SlopOccupations.id(name);
        helper.assertTrue(
                OccupationFiles.get(id).orElseThrow().weight() == 4,
                name + " has the wrong weight");
        return TestMobs.with(helper, EntityType.PILLAGER, id, pos);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_dig", timeoutTicks = 300)
    public void miningNeedsAnEnemyTimeAndARest(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        BlockPos head = new BlockPos(3, 1, 3);
        for (int z = 1; z < 7; z++) {
            for (int y = 0; y < 3; y++) helper.setBlock(3, y, z, Blocks.COBBLESTONE);
        }
        Party party = new Party(helper);
        ServerPlayer player = party.join(PLAYER);
        Mob miner = worker(helper, "miner", START);
        miner.getRandom().setSeed(548);
        helper.runAtTickTime(
                50,
                () -> {
                    helper.assertTrue(
                            miner.getTarget() == null && !miner.swinging, "It saw through a wall");
                    helper.assertBlockPresent(Blocks.COBBLESTONE, head);
                    miner.setPos(helper.absoluteVec(START));
                    miner.setTarget(player);
                });
        helper.runAtTickTime(
                72,
                () -> {
                    helper.assertBlockPresent(Blocks.COBBLESTONE, head);
                    helper.assertTrue(miner.isAggressive(), "No warning");
                });
        helper.runAtTickTime(
                100,
                () -> {
                    helper.assertBlockPresent(Blocks.AIR, head);
                    helper.assertBlockPresent(Blocks.COBBLESTONE, head.below());
                    helper.assertTrue(!miner.swinging, "No pause");
                    helper.assertTrue(
                            helper
                                    .getLevel()
                                    .getEntitiesOfClass(
                                            ItemEntity.class, miner.getBoundingBox().inflate(4))
                                    .stream()
                                    .anyMatch(item -> item.getItem().is(Items.COBBLESTONE)),
                            "No drop");
                });
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, head.below());
            helper.assertTrue(helper.getTick() >= 137, "Broke the second too soon");
            miner.discard();
            party.close();
        });
    }

    private static OccupationConfig mining(boolean enabled, int limit) {
        var config = OccupationConfig.DEFAULT;
        return new OccupationConfig(
                config.version(),
                config.enabled(),
                config.alonePercent(),
                config.matchTiers(),
                config.placePercent(),
                config.patrolPercent(),
                config.raidPercent(),
                config.sewnFacePercent(),
                config.gear(),
                Spawns.DEFAULT,
                new Mining(
                        enabled, limit, Mining.DEFAULT.breakTicks(), Mining.DEFAULT.pauseTicks()));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_unlimited", timeoutTicks = 480)
    public void unlimitedStillNeedsAnObstructionAndAnEnemy(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        Party party = new Party(helper);
        ServerPlayer player = party.join(PLAYER);
        BlockPos wall = new BlockPos(3, 1, 3);
        helper.setBlock(wall, Blocks.STONE);
        Mob miner = worker(helper, "miner", START);
        miner.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        miner.setTarget(player);
        int[] broken = {0};
        helper.onEachTick(() -> {
            if (helper.getBlockState(wall).isAir()) {
                broken[0]++;
                helper.assertTrue(
                        helper.getTick() >= broken[0] * 36 + (broken[0] - 1) * 16 - 1,
                        "Skipped work or rest");
                helper.setBlock(wall, broken[0] == 6 ? Blocks.STONE_BRICKS : Blocks.STONE);
            }
        });
        helper.runAtTickTime(
                350,
                () -> {
                    helper.assertTrue(broken[0] == 6, "Broke " + broken[0] + " blocks");
                    helper.assertBlockPresent(Blocks.STONE_BRICKS, wall);
                    helper.assertFalse(miner.swinging, "Kept digging into stone bricks");
                    helper.setBlock(wall, Blocks.STONE);
                });
        helper.runAtTickTime(
                370,
                () -> {
                    helper.assertTrue(miner.isAggressive(), "Failed to resume");
                    party.leave(player);
                    miner.setTarget(null);
                });
        helper.runAtTickTime(
                440,
                () -> {
                    helper.assertTrue(broken[0] == 6, "Kept digging without an enemy");
                    helper.assertBlockPresent(Blocks.STONE, wall);
                    helper.assertFalse(miner.swinging, "Still swinging");
                    miner.discard();
                    party.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_budget", timeoutTicks = 450)
    public void losingTheTargetStopsWorkAndReloadDoesNotBuyMoreBlocks(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        Party party = new Party(helper);
        ServerPlayer player = party.join(PLAYER);
        BlockPos wall = new BlockPos(3, 1, 3);
        helper.setBlock(wall, Blocks.STONE);
        Mob miner = worker(helper, "miner", START);
        miner.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        miner.setTarget(player);
        helper.runAtTickTime(
                26,
                () -> {
                    helper.assertTrue(miner.isAggressive(), "Never started work");
                    party.leave(player);
                    miner.setTarget(null);
                });
        var before = SlopOccupations.CONFIG.get();
        SlopOccupations.CONFIG.save(mining(true, 4));
        int[] broken = {0};
        Mob[] active = {miner};
        ServerPlayer[] next = {null};
        helper.runAtTickTime(
                55,
                () -> {
                    helper.assertBlockPresent(Blocks.STONE, wall);
                    next[0] = party.join(PLAYER);
                    miner.setTarget(next[0]);
                });
        helper.onEachTick(() -> {
            if (helper.getTick() > 55 && helper.getBlockState(wall).isAir()) {
                broken[0]++;
                helper.setBlock(wall, Blocks.STONE);
                if (broken[0] == 2) {
                    active[0] = TestMobs.reload(helper, miner);
                    active[0].setTarget(next[0]);
                }
            }
        });
        helper.runAtTickTime(
                390,
                () -> {
                    SlopOccupations.CONFIG.save(before);
                    helper.assertTrue(active[0].getTarget() == next[0], "Fight ended early");
                    helper.assertTrue(broken[0] == 4, "Broke " + broken[0] + " blocks");
                    helper.assertBlockPresent(Blocks.STONE, wall);
                    active[0].discard();
                    party.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_chest", timeoutTicks = 150)
    public void aChestReplacesTheBlockUnderThePick(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        Party party = new Party(helper);
        ServerPlayer player = party.join(PLAYER);
        BlockPos wall = new BlockPos(3, 1, 3);
        helper.setBlock(wall, Blocks.STONE);
        Mob miner = worker(helper, "miner", START);
        miner.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        miner.setTarget(player);
        helper.runAtTickTime(
                32,
                () -> {
                    helper.assertTrue(miner.isAggressive(), "Never started work");
                    helper.setBlock(wall, Blocks.CHEST);
                    ChestBlockEntity chest =
                            (ChestBlockEntity)
                                    helper.getLevel().getBlockEntity(helper.absolutePos(wall));
                    chest.setItem(0, new ItemStack(Items.DIAMOND, 7));
                });
        helper.runAtTickTime(
                115,
                () -> {
                    helper.assertBlockPresent(Blocks.CHEST, wall);
                    ChestBlockEntity chest =
                            (ChestBlockEntity)
                                    helper.getLevel().getBlockEntity(helper.absolutePos(wall));
                    helper.assertTrue(
                            chest.getItem(0).is(Items.DIAMOND) && chest.getItem(0).getCount() == 7,
                            "Chest contents changed");
                    miner.discard();
                    party.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_protected")
    public void aPackCannotGiveTheMinerEverything(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(PLAYER);
            Mob miner = worker(helper, "miner", START);
            miner.setTarget(player);
            BlockPos pos = helper.absolutePos(new BlockPos(3, 1, 3));
            // Even these are in the tag in the test pack.
            for (Block block :
                    List.of(
                            Blocks.CHEST,
                            Blocks.TRAPPED_CHEST,
                            Blocks.BARREL,
                            Blocks.SHULKER_BOX,
                            Blocks.HOPPER,
                            Blocks.FURNACE,
                            Blocks.ENDER_CHEST,
                            Blocks.CHISELED_BOOKSHELF,
                            Blocks.RED_BED,
                            Blocks.OAK_DOOR,
                            Blocks.IRON_DOOR,
                            Blocks.OBSIDIAN,
                            Blocks.CRYING_OBSIDIAN,
                            Blocks.SPAWNER,
                            Blocks.TRIAL_SPAWNER,
                            Blocks.NETHER_PORTAL,
                            Blocks.END_PORTAL,
                            Blocks.END_PORTAL_FRAME,
                            Blocks.END_GATEWAY,
                            Blocks.BEDROCK,
                            Blocks.STONE_BRICKS)) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
                helper.assertTrue(
                        level.getBlockState(pos).is(block), "Missing test block " + block);
                helper.assertFalse(
                        MiningSite.allowed(level, miner, player, pos), "Miner can break " + block);
            }
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            helper.assertTrue(
                    MiningSite.allowed(level, miner, player, pos), "Even plain stone is forbidden");
            helper.assertTrue(
                    MiningSite.protectedSpawn(level, level.getSharedSpawnPos()), "Spawn is open");
            var grief = level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
            boolean before = grief.get();
            try {
                grief.set(false, level.getServer());
                helper.assertFalse(
                        MiningSite.allowed(level, miner, player, pos), "Ignored mobGriefing");
            } finally {
                grief.set(before, level.getServer());
            }
            OccupationsGameTest.settings(
                    mining(false, 0),
                    () ->
                            helper.assertFalse(
                                    MiningSite.allowed(level, miner, player, pos),
                                    "Ignored the off switch"));
            miner.discard();
        }
        helper.succeed();
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "occupation_glide",
            skyAccess = true,
            timeoutTicks = 240)
    public void glidesOnceThenStrikesOnFoot(GameTestHelper helper) {
        TestMobs.walls(helper, 9);
        helper.setBlock(1, 4, 3, Blocks.STONE);
        Party party = new Party(helper);
        ServerPlayer player = party.join(PLAYER);
        Mob flier = worker(helper, "flier", LEDGE);
        flier.setTarget(player);
        helper.assertTrue(flier.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA), "No elytra");
        boolean[] flew = {false};
        helper.onEachTick(() -> {
            if (flier.isFallFlying()) {
                helper.assertTrue(helper.getTick() >= 20, "No time for the horn");
                flew[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(flew[0], "Never glided");
            helper.assertTrue(
                    flier.onGround() && !flier.isFallFlying() && flier.closerThan(player, 3),
                    "Never landed near the player");
            helper.assertTrue(flier.getHealth() == flier.getMaxHealth(), "Hurt on landing");
            helper.assertTrue(player.getLastHurtByMob() == flier, "No sword blow");
            flier.discard();
            party.close();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_brew", timeoutTicks = 350)
    public void twoHealsThenHarm(GameTestHelper helper) {
        TestMobs.walls(helper, 5);
        Party party = new Party(helper);
        ServerPlayer player = party.join(new Vec3(6, 0, 1.5));
        Mob ally = TestMobs.plain(helper, EntityType.PILLAGER, new Vec3(1.5, 0, 6));
        ally.setNoAi(true);
        ally.setHealth(2);
        Mob brewer = worker(helper, "brewer", new Vec3(1.5, 0, 1.5));
        brewer.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        brewer.setTarget(player);
        int[] heals = {0};
        boolean[] harm = {false};
        helper.onEachTick(() -> {
            for (ThrownPotion potion :
                    helper.getLevel()
                            .getEntitiesOfClass(
                                    ThrownPotion.class, brewer.getBoundingBox().inflate(10))) {
                if (potion.getOwner() != brewer || potion.tickCount != 1) continue;
                helper.assertTrue(helper.getTick() >= 18, "No warning");
                PotionContents contents =
                        potion.getItem()
                                .getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
                if (contents.is(Potions.HEALING)) heals[0]++;
                if (contents.is(Potions.HARMING)) harm[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    heals[0] == 2 && ally.getHealth() > 2 && ally.getHealth() < ally.getMaxHealth(),
                    "Heals " + heals[0] + ", health " + ally.getHealth());
            helper.assertTrue(harm[0] && player.getHealth() < 20, "Player unharmed");
            helper.assertTrue(player.getLastHurtByMob() == brewer, "Unattributed splash");
            brewer.discard();
            ally.discard();
            party.close();
        });
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "occupation_rocket",
            skyAccess = true,
            timeoutTicks = 300)
    public void rocketFromATower(GameTestHelper helper) {
        TestMobs.walls(helper, 14);
        helper.setBlock(1, 10, 3, Blocks.STONE);
        Party party = new Party(helper);
        ServerPlayer player = party.join(PLAYER);
        Mob shooter = worker(helper, "fireworker", LEDGE.add(0, 6, 0));
        // Like /data merge on a mob already in the world.
        shooter.load(shooter.saveWithoutId(new CompoundTag()));
        shooter.setTarget(player);
        int[] flight = {0};
        helper.onEachTick(() -> {
            for (FireworkRocketEntity rocket :
                    helper.getLevel()
                            .getEntitiesOfClass(
                                    FireworkRocketEntity.class,
                                    shooter.getBoundingBox().inflate(18))) {
                if (rocket.getOwner() == shooter) {
                    helper.assertFalse(
                            rocket.mayBreak(helper.getLevel()), "A direct hit could break a pot");
                    flight[0] = Math.max(rocket.tickCount, flight[0]);
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(flight[0] >= 10, "Too fast or no rocket");
            helper.assertTrue(
                    player.getHealth() < 20
                            && player.getLastDamageSource() != null
                            && player.getLastDamageSource().is(DamageTypes.FIREWORKS)
                            && player.getLastDamageSource().getEntity() == shooter,
                    "No attributed hit");
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(7, 0, 3));
            shooter.discard();
            party.close();
        });
    }
}
