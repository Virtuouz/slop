package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class CastleGameTest implements FabricGameTest {
    private static final Vec3 POST = new Vec3(2.4, 0, 3.5);
    private static final Vec3 PLAYER = new Vec3(6.3, 0, 3.5);

    private static Piglin place(GameTestHelper helper, String job, Vec3 at) {
        var id = SlopOccupations.id(job);
        var piglin = TestMobs.plain(helper, EntityType.PIGLIN, at);
        piglin.getRandom().setSeed(550);
        helper.assertFalse(
                Chances.suitable(piglin, Set.of()).unwrap().stream()
                        .anyMatch(entry -> entry.data().equals(id)),
                "Random " + job);
        helper.assertTrue(Occupations.give(piglin, id), "Cannot assign " + job);
        return piglin;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void dutyKeepsOnlyTheLivingPiglinAtItsPost(GameTestHelper helper) {
        var mob = EntityType.PIGLIN.create(helper.getLevel());
        mob.moveTo(helper.absoluteVec(POST));
        mob.getRandom().setSeed(550);
        helper.assertTrue(
                Occupations.give(mob, SlopOccupations.id("royal_guard")),
                "Assignment before spawn failed");
        helper.getLevel().addFreshEntity(mob);
        helper.assertFalse(mob.removeWhenFarAway(40000), "Guard could despawn");
        Occupied.take(mob);
        helper.assertTrue(mob.removeWhenFarAway(40000), "Still on duty after take");
        mob.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "castle_butcher", timeoutTicks = 220)
    public void butcherWorksThenPursues(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        helper.setBlock(2, 0, 2, Blocks.CRIMSON_STEM);
        var butcher = place(helper, "butcher", POST);
        helper.assertTrue(butcher.getMainHandItem().is(ItemTags.AXES), "No axe");
        boolean[] chopped = {false};
        helper.onEachTick(() -> chopped[0] |= butcher.swinging && butcher.getTarget() == null);
        helper.runAtTickTime(
                60,
                () -> {
                    helper.assertTrue(chopped[0], "Idle axe");
                    helper.assertBlockPresent(Blocks.CRIMSON_STEM, new BlockPos(2, 0, 2));
                    var party = new Party(helper);
                    var player = party.join(PLAYER);
                    helper.succeedWhen(() -> {
                        helper.assertTrue(
                                player.getLastHurtByMob() == butcher,
                                "Never left the block to strike");
                        butcher.discard();
                        party.close();
                    });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "castle_guard", timeoutTicks = 240)
    public void royalGuardKeepsArmorAndDiesOnce(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        var guard = (Piglin) TestMobs.reload(helper, place(helper, "royal_guard", POST));
        for (var slot :
                new EquipmentSlot[] {
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
                }) helper.assertFalse(guard.getItemBySlot(slot).isEmpty(), "Missing " + slot);
        helper.assertTrue(
                Occupied.of(guard).orElseThrow().equals(SlopOccupations.id("royal_guard")),
                "Lost post");
        var party = new Party(helper);
        var player = party.join(PLAYER);
        helper.runAtTickTime(
                130,
                () -> {
                    helper.assertTrue(player.getLastHurtByMob() == guard, "No guard strike");
                    guard.kill();
                    party.close();
                });
        helper.runAtTickTime(
                190,
                () -> {
                    helper.assertTrue(
                            helper.getLevel()
                                    .getEntitiesOfClass(
                                            Piglin.class, guard.getBoundingBox().inflate(6))
                                    .isEmpty(),
                            "Guard returned");
                    helper.succeed();
                });
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "castle_marksman",
            skyAccess = true,
            timeoutTicks = 250)
    public void marksmanShootsStars(GameTestHelper helper) {
        TestMobs.walls(helper, 15);
        helper.setBlock(1, 10, 3, Blocks.STONE);
        var shooter = place(helper, "castle_marksman", new Vec3(1.5, 11, 3.5));
        var party = new Party(helper);
        party.join(PLAYER);
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    helper
                            .getLevel()
                            .getEntitiesOfClass(
                                    FireworkRocketEntity.class,
                                    shooter.getBoundingBox().inflate(10))
                            .stream()
                            .anyMatch(rocket -> rocket.getOwner() == shooter),
                    "No rocket");
            shooter.discard();
            party.close();
        });
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "castle_flier",
            skyAccess = true,
            timeoutTicks = 250)
    public void flierWarnsThenLands(GameTestHelper helper) {
        TestMobs.walls(helper, 9);
        helper.setBlock(1, 4, 3, Blocks.STONE);
        var flier = place(helper, "castle_flier", new Vec3(1.5, 5, 3.5));
        helper.assertTrue(flier.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA), "No wings");
        helper.assertTrue(
                Occupied.wouldGiveUpWeapon(
                        flier,
                        new ItemStack(Items.GOLDEN_CHESTPLATE),
                        flier.getItemBySlot(EquipmentSlot.CHEST)),
                "Would lose wings for gold");
        var party = new Party(helper);
        var player = party.join(PLAYER);
        boolean[] flew = {false};
        helper.onEachTick(() -> {
            if (flier.isFallFlying()) {
                helper.assertTrue(helper.getTick() >= 40, "Skipped warning");
                flew[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    flew[0] && flier.onGround() && player.getLastHurtByMob() == flier,
                    "No glide into melee");
            flier.discard();
            party.close();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "castle_brewer", timeoutTicks = 220)
    public void brewerTendsAWitch(GameTestHelper helper) {
        TestMobs.walls(helper, 5);
        var witch = TestMobs.plain(helper, EntityType.WITCH, new Vec3(2.5, 0, 6));
        witch.setNoAi(true);
        witch.setHealth(5);
        var brewer = place(helper, "castle_brewer", POST);
        var party = new Party(helper);
        party.join(PLAYER);
        helper.succeedWhen(() -> {
            helper.assertTrue(witch.getHealth() > 5, "No healing splash");
            witch.discard();
            brewer.discard();
            party.close();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "castle_throw", timeoutTicks = 260)
    public void brewerStaysOutOfItsSplash(GameTestHelper helper) {
        TestMobs.walls(helper, 5);
        var brewer = place(helper, "castle_brewer", new Vec3(1.5, 0, 3.5));
        var party = new Party(helper);
        var player = party.join(PLAYER);
        helper.runAtTickTime(
                160,
                () -> {
                    helper.assertTrue(player.getHealth() < 20, "No harmful splash");
                    helper.assertFalse(brewer.closerThan(player, 4), "Walked into splash range");
                    helper.assertTrue(brewer.getHealth() == brewer.getMaxHealth(), "Harmed itself");
                    brewer.discard();
                    party.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "castle_miner", timeoutTicks = 200)
    public void minerNeedsAnEnemyToBreakRock(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        for (int z = 1; z < 7; z++)
            for (int y = 0; y < 3; y++) helper.setBlock(3, y, z, Blocks.NETHERRACK);
        var miner = place(helper, "castle_miner", POST);
        helper.assertTrue(miner.getMainHandItem().is(ItemTags.PICKAXES), "No pick");
        var wall = new BlockPos(3, 1, 3);
        helper.runAtTickTime(
                60,
                () -> {
                    helper.assertBlockPresent(Blocks.NETHERRACK, wall);
                    var party = new Party(helper);
                    var player = party.join(PLAYER);
                    miner.getBrain()
                            .setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, player.getUUID(), 200);
                    helper.succeedWhen(() -> {
                        helper.assertBlockPresent(Blocks.AIR, wall);
                        miner.discard();
                        party.close();
                    });
                });
    }
}
